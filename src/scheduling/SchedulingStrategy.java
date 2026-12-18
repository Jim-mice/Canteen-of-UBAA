package scheduling;

import order.Order;
import java.util.List;

/** Chooses which waiting order to consider next; users do not select the strategy. */
public interface SchedulingStrategy {
    List<Order> orderWaitingOrders(List<Order> waitingOrders);

    /** Whether a resource-blocked dish may be skipped while preserving its own FIFO order. */
    default boolean independentDishes() { return false; }
}
