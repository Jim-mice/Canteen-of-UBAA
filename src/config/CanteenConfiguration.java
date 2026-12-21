package config;

import menu.DishDefinition;
import menu.DishType;
import resource.Chef;
import resource.Window;
import resource.InMemoryWindowRepository;
import user.UserGroup;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Central source for the default menu, window count, and chef capacity configuration. */
public record CanteenConfiguration(List<DishDefinition> dishes, List<Window> windows) {
    public CanteenConfiguration {
        dishes = List.copyOf(dishes);
        windows = List.copyOf(windows);
        var repository = new InMemoryWindowRepository(windows);
        var types = new java.util.HashSet<DishType>();
        for (var dish : dishes) {
            if (!types.add(dish.type()))
                throw new IllegalArgumentException("Duplicate dish: " + dish.type());
            var actual = repository.findByDishType(dish.type());
            int[] capacities = actual.stream().mapToInt(window -> window.chefs().size()).sorted().toArray();
            int[] expected = dish.chefsPerWindow();
            java.util.Arrays.sort(expected);
            if (!java.util.Arrays.equals(expected, capacities))
                throw new IllegalArgumentException("Window capacity does not match dish: " + dish.type());
        }
        if (windows.stream().anyMatch(window -> !types.contains(window.dishType())))
            throw new IllegalArgumentException("Window references an unconfigured dish");
    }
    public int totalChefCount() { return windows.stream().mapToInt(w -> w.chefs().size()).sum(); }

    public static CanteenConfiguration defaults() {
        var definitions = List.of(
                new DishDefinition(DishType.BEEF_NOODLES, "牛肉面", 4, 10, Optional.empty(), new int[]{3,3,2,2}),
                new DishDefinition(DishType.WONTON, "抄手 / 馄饨", 2, 20, Optional.empty(), new int[]{10,10}),
                new DishDefinition(DishType.YELLOW_BRAISED_CHICKEN, "黄焖鸡", 1, 10, Optional.empty(), new int[]{10}),
                new DishDefinition(DishType.HUNAN_SPECIALTY, "湘里湘外（湖南特色菜）", 1, 5, Optional.of(UserGroup.HUNAN), new int[]{5}));
        return fromDishes(definitions);
    }

    /** Builds deterministic window/chef IDs from custom menu definitions, without file dependencies. */
    public static CanteenConfiguration fromDishes(List<DishDefinition> definitions) {
        definitions = List.copyOf(definitions);
        var windows = new ArrayList<Window>();
        for (var definition : definitions) {
            int[] capacities = definition.chefsPerWindow();
            for (int i = 0; i < capacities.length; i++) {
                String windowId = definition.type().name() + "-W" + (i + 1);
                var chefs = new ArrayList<Chef>();
                for (int j = 0; j < capacities[i]; j++) chefs.add(new Chef(windowId + "-C" + (j + 1), windowId));
                windows.add(new Window(windowId, definition.type(), chefs));
            }
        }
        return new CanteenConfiguration(definitions, windows);
    }
}
