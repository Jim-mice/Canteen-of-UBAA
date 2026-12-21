package resource;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Owns live status separately from immutable configuration. All operations use one lock.
 * Unknown IDs throw IllegalArgumentException. Release accepts only the exact allocation
 * returned by this manager; foreign, copied, stale and already released allocations are no-ops.
 */
public final class InMemoryResourceManager implements ResourceManager {
    private final WindowRepository repository;
    private final Map<String, ChefStatus> chefStatuses = new LinkedHashMap<>();
    private final Map<String, WindowStatus> windowStatuses = new LinkedHashMap<>();
    private final Map<String, ResourceAllocation> allocations = new LinkedHashMap<>();

    public InMemoryResourceManager(List<Window> windows) {
        this(new InMemoryWindowRepository(windows));
    }

    /** Uses a shared immutable configuration repository, for application-wide object assembly. */
    public InMemoryResourceManager(InMemoryWindowRepository repository) {
        this.repository = Objects.requireNonNull(repository);
        for (Window window : repository.findAll()) {
            windowStatuses.put(window.id(), window.status());
            for (Chef chef : window.chefs()) {
                if (chef.status() == ChefStatus.WORKING)
                    throw new IllegalArgumentException("Initial working chef has no allocation: " + chef.id());
                chefStatuses.put(chef.id(), chef.status());
            }
        }
    }

    @Override public synchronized List<Window> availableWindows() {
        return repository.findAll().stream()
                .filter(window -> windowStatuses.get(window.id()) == WindowStatus.OPEN)
                .map(this::snapshot).toList();
    }

    @Override public synchronized Optional<ResourceAllocation> reserve(
            String orderId, List<Window> windows, int chefCount, boolean sameWindowRequired) {
        Objects.requireNonNull(orderId);
        Objects.requireNonNull(windows);
        if (orderId.isBlank() || chefCount <= 0)
            throw new IllegalArgumentException("Order id and positive chef count are required");
        if (allocations.containsKey(orderId))
            throw new IllegalStateException("Order already holds resources: " + orderId);

        // Resolve candidates by ID; never trust the caller's chef list or status snapshot.
        Map<String, Window> candidates = new LinkedHashMap<>();
        for (Window candidate : windows) {
            Window actual = requireWindow(Objects.requireNonNull(candidate).id());
            if (candidate.dishType() != actual.dishType())
                throw new IllegalArgumentException("Candidate dish does not match window: " + actual.id());
            candidates.putIfAbsent(actual.id(), actual);
        }
        if (candidates.values().stream().map(Window::dishType).distinct().count() > 1)
            throw new IllegalArgumentException("An allocation may only use windows serving one dish");

        List<Chef> selected = new ArrayList<>();
        List<Window> selectedWindows = new ArrayList<>();
        for (Window window : candidates.values()) {
            if (windowStatuses.get(window.id()) != WindowStatus.OPEN) continue;
            List<Chef> idle = window.chefs().stream()
                    .filter(chef -> chefStatuses.get(chef.id()) == ChefStatus.IDLE).toList();
            if (sameWindowRequired && idle.size() < chefCount) continue;
            int take = Math.min(chefCount - selected.size(), idle.size());
            if (take > 0) {
                selectedWindows.add(window);
                selected.addAll(idle.subList(0, take));
            }
            if (selected.size() == chefCount) break;
        }
        if (selected.size() != chefCount) return Optional.empty();

        for (Chef chef : selected) chefStatuses.put(chef.id(), ChefStatus.WORKING);
        var allocation = new ResourceAllocation(orderId,
                selectedWindows.stream().map(this::snapshot).toList(),
                selected.stream().map(chef -> new Chef(chef.id(), chef.windowId(), ChefStatus.WORKING)).toList());
        allocations.put(orderId, allocation);
        return Optional.of(allocation);
    }

    @Override public synchronized void release(ResourceAllocation allocation) {
        Objects.requireNonNull(allocation);
        // Identity is an ownership token: an old allocation cannot release a newer reservation.
        if (allocations.get(allocation.orderId()) != allocation) return;
        for (Chef chef : allocation.chefs()) chefStatuses.put(chef.id(), ChefStatus.IDLE);
        allocations.remove(allocation.orderId());
    }

    @Override public synchronized ChefStatus chefStatus(String chefId) {
        ChefStatus status = chefStatuses.get(Objects.requireNonNull(chefId));
        if (status == null) throw new IllegalArgumentException("Unknown chef: " + chefId);
        return status;
    }

    @Override public synchronized WindowStatus windowStatus(String windowId) {
        requireWindow(windowId);
        return windowStatuses.get(windowId);
    }

    /** Closing a window prevents new work; existing allocations may finish normally. */
    public synchronized void setWindowStatus(String windowId, WindowStatus status) {
        requireWindow(windowId);
        windowStatuses.put(windowId, Objects.requireNonNull(status));
    }

    /** Working chefs must be released before going offline; only reserve may mark them working. */
    public synchronized void setChefStatus(String chefId, ChefStatus status) {
        ChefStatus current = chefStatus(chefId);
        Objects.requireNonNull(status);
        if (current == ChefStatus.WORKING || status == ChefStatus.WORKING)
            throw new IllegalStateException("Working status is controlled by reserve/release");
        chefStatuses.put(chefId, status);
    }

    private Window requireWindow(String id) {
        return repository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new IllegalArgumentException("Unknown window: " + id));
    }

    private Window snapshot(Window window) {
        return new Window(window.id(), window.dishType(), window.chefs().stream()
                .map(chef -> new Chef(chef.id(), chef.windowId(), chefStatuses.get(chef.id()))).toList(),
                windowStatuses.get(window.id()));
    }
}
