package canteen.domain;

/** Immutable quantity of one window-menu dish in an order. */
public record OrderItem(Dish dish,int quantity) {
    public OrderItem { if(dish==null||quantity<=0)throw new IllegalArgumentException("Order item requires a dish and positive quantity"); }
}
