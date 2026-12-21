package resource;

import java.util.*;

/** One serving station per counter. Access from the simulation thread only. */
public final class LunchCounters implements ResourceManager {
    private final List<Window> windows;
    private final Map<String,ResourceAllocation> busy = new HashMap<>();
    private final Set<String> paused = new HashSet<>();

    public LunchCounters(List<Window> windows) {
        this.windows = List.copyOf(windows);
    }

    public void pause(Window w, boolean value) {
        if (value) paused.add(w.id());
        else paused.remove(w.id());
    }

    public List<Window> availableWindows() {
        return windows.stream().filter(w -> w.status()==WindowStatus.OPEN && !paused.contains(w.id())).toList();
    }

    public Optional<ResourceAllocation> reserve(String id,List<Window> candidates,int count,boolean same) {
        if (count!=1 || busy.values().stream().anyMatch(a -> a.orderId().equals(id))) return Optional.empty();
        for (Window w : availableWindows()) {
            if (!candidates.contains(w) || busy.containsKey(w.id())) continue;
            for (Chef c : w.chefs()) {
                if (c.status()!=ChefStatus.IDLE) continue;
                var a = new ResourceAllocation(id,List.of(w),List.of(c));
                busy.put(w.id(),a);
                return Optional.of(a);
            }
        }
        return Optional.empty();
    }

    public String serving(Window w) {
        var a = busy.get(w.id());
        return a==null ? null : a.orderId();
    }

    // A repeated release cannot free a subsequent order.
    public void release(ResourceAllocation a) {
        busy.remove(a.windows().get(0).id(),a);
    }

    public ChefStatus chefStatus(String id) {
        var chef = windows.stream().flatMap(w -> w.chefs().stream())
                .filter(c -> c.id().equals(id)).findFirst().orElseThrow();
        var allocation = busy.get(chef.windowId());
        return allocation!=null && allocation.chefs().contains(chef) ? ChefStatus.WORKING : chef.status();
    }

    public WindowStatus windowStatus(String id) {
        return paused.contains(id) ? WindowStatus.CLOSED :
                windows.stream().filter(w -> w.id().equals(id)).findFirst().orElseThrow().status();
    }
}
