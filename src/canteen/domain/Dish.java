package canteen.domain;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Objects;

/** A menu offering owned by one window. Stock is held by the window, not here. */
public record Dish(String id, String name, BigDecimal unitPrice, Duration preparationTime, int initialStock) {
    public Dish {
        if (id == null || id.isBlank() || name == null || name.isBlank()) throw new IllegalArgumentException("Dish identity is required");
        Objects.requireNonNull(unitPrice); Objects.requireNonNull(preparationTime);
        if (unitPrice.signum() <= 0 || preparationTime.isNegative() || preparationTime.isZero() || initialStock < 0)
            throw new IllegalArgumentException("Invalid dish price, time or stock");
    }
}
