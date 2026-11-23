package resource;

import menu.DishType;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Immutable configuration lookup, preserving the configured window order. */
public final class InMemoryWindowRepository implements WindowRepository {
    private final Map<String, Window> byId = new LinkedHashMap<>();
    private final List<Window> windows;

    public InMemoryWindowRepository(List<Window> windows) {
        this.windows = List.copyOf(windows);
        var chefIds = new java.util.HashSet<String>();
        for (Window window : this.windows) {
            if (window.id().isBlank() || byId.putIfAbsent(window.id(), window) != null)
                throw new IllegalArgumentException("Blank or duplicate window id: " + window.id());
            for (Chef chef : window.chefs()) {
                if (chef.id().isBlank() || !chefIds.add(chef.id()))
                    throw new IllegalArgumentException("Blank or duplicate chef id: " + chef.id());
            }
        }
    }

    @Override public Optional<Window> findById(String id) {
        return Optional.ofNullable(byId.get(Objects.requireNonNull(id)));
    }

    @Override public List<Window> findByDishType(DishType dishType) {
        Objects.requireNonNull(dishType);
        return windows.stream().filter(window -> window.dishType() == dishType).toList();
    }

    @Override public List<Window> findAll() { return windows; }
}
