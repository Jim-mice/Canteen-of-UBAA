package canteen.domain;

public record OrderRequest(String dishId, int quantity) {
    public OrderRequest { if (dishId == null || dishId.isBlank() || quantity <= 0) throw new IllegalArgumentException("Dish and positive quantity required"); }
}
