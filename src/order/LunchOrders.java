package order;

import java.util.*;

/** Production completion and collection are separate events. */
public final class LunchOrders implements OrderRepository {
    private final Map<String,Order> data = new LinkedHashMap<>();
    private final Set<String> collected = new HashSet<>();
    public Order save(Order order) { data.put(order.id(),order); return order; }
    public Optional<Order> findById(String id) { return Optional.ofNullable(data.get(id)); }
    public List<Order> findByStatus(OrderStatus status) {
        return data.values().stream().filter(o -> o.status()==status).toList();
    }
    public List<Order> all() { return List.copyOf(data.values()); }
    public boolean picked(String id) { return collected.contains(id); }
    public boolean collect(String id) {
        return findById(id).filter(o -> o.status()==OrderStatus.COMPLETED).isPresent() && collected.add(id);
    }
}
