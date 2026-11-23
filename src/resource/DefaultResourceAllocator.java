package resource;

import order.Order;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Selects only the ordered dish; ResourceManager performs the atomic reservation. */
public final class DefaultResourceAllocator implements ResourceAllocator {
    private final ResourceManager resourceManager;

    public DefaultResourceAllocator(ResourceManager resourceManager) {
        this.resourceManager = Objects.requireNonNull(resourceManager);
    }

    @Override public Optional<ResourceAllocation> tryAllocate(Order order, List<Window> candidateWindows) {
        Objects.requireNonNull(order);
        Objects.requireNonNull(candidateWindows);
        var matching = candidateWindows.stream()
                .filter(window -> window.dishType() == order.dishType()).toList();
        return resourceManager.reserve(order.id(), matching, order.requirement().chefCount(),
                order.requirement().sameWindowRequired());
    }
}
