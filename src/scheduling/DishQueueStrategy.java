package scheduling;

import java.util.List;
import order.Order;

/** Preserve arrival order inside each dish queue, even if its first order cannot start. */
public final class DishQueueStrategy implements SchedulingStrategy {
    public List<Order> orderWaitingOrders(List<Order> orders) {
        return List.copyOf(orders);
    }
    public boolean independentDishes() { return true; }
}
