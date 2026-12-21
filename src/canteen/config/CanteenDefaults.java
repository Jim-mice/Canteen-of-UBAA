package canteen.config;

import canteen.domain.Dish;
import canteen.domain.QueueWindow;
import canteen.domain.TicketWindow;
import canteen.domain.Window;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

/** Synthetic teaching configuration; values are illustrative, not measured cafeteria data. */
public final class CanteenDefaults {
    private CanteenDefaults() { }

    private static Dish dish(String id, String name, String price, int seconds, int stock) {
        return new Dish(id, name, new BigDecimal(price), Duration.ofSeconds(seconds), stock);
    }

    public static List<Window> windows() {
        return List.of(
                new QueueWindow("W1", "掉渣饼", List.of(dish("flatbread", "掉渣饼", "8.00", 45, 100)), 1),
                new QueueWindow("W2", "自选菜", List.of(dish("rice", "自选菜", "16.00", 60, 120)), 2),
                new QueueWindow("W3", "米饭套餐", List.of(dish("set-meal", "米饭套餐", "14.00", 50, 100)), 1),
                new QueueWindow("W4", "四季小吃", List.of(dish("snack", "四季小吃", "10.00", 40, 80)), 1),
                new TicketWindow("W5", "牛肉面", List.of(dish("beef-noodles", "牛肉面", "14.00", 60, 80)), 2),
                new TicketWindow("W6", "馄饨", List.of(dish("wonton", "馄饨", "10.00", 45, 60)), 1),
                new TicketWindow("W7", "黄焖鸡", List.of(dish("yellow-chicken", "黄焖鸡", "16.00", 90, 50)), 1),
                new TicketWindow("W8", "砂锅", List.of(dish("claypot", "砂锅", "18.00", 100, 60)), 2));
    }
}
