package scheduling;

import menu.DishDefinition;
import menu.DishType;
import order.Order;
import order.OrderRepository;
import order.OrderStatus;
import resource.ResourceAllocation;
import resource.ResourceAllocator;
import resource.ResourceManager;
import user.WindowAccessPolicy;

import java.util.LinkedHashMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

public final class DefaultSchedulerService implements SchedulerService {
    private final SchedulingStrategy strategy;
    private final OrderRepository orderRepository;
    private final ResourceAllocator resourceAllocator;
    private final ResourceManager resourceManager;
    private final WindowAccessPolicy accessPolicy;
    private final Map<DishType, DishDefinition> dishes;
    private final BiConsumer<Order, ResourceAllocation> onAllocated;
    private final Map<String, Order> waiting = new LinkedHashMap<>();
    private PendingHandoff pendingHandoff;

    /**
     * The allocator must return an already reserved allocation using the same resource manager.
     * The callback receives that original allocation. If startup fails, the scheduler releases it,
     * marks the persisted order CANCELLED when possible, and propagates the failure.
     */
    public DefaultSchedulerService(
            SchedulingStrategy strategy,
            OrderRepository orderRepository,
            ResourceAllocator resourceAllocator,
            ResourceManager resourceManager,
            WindowAccessPolicy accessPolicy,
            List<DishDefinition> dishes,
            BiConsumer<Order, ResourceAllocation> onAllocated) {
        this.strategy = Objects.requireNonNull(strategy);
        this.orderRepository = Objects.requireNonNull(orderRepository);
        this.resourceAllocator = Objects.requireNonNull(resourceAllocator);
        this.resourceManager = Objects.requireNonNull(resourceManager);
        this.accessPolicy = Objects.requireNonNull(accessPolicy);
        this.dishes = dishes.stream().collect(Collectors.toUnmodifiableMap(DishDefinition::type, dish -> dish));
        this.onAllocated = Objects.requireNonNull(onAllocated);
    }

    @Override
    public synchronized void enqueue(Order order) {
        Objects.requireNonNull(order);
        Order current;
        try {
            current = orderRepository.findById(order.id()).orElse(order);
            if (current.status() == OrderStatus.CREATED) {
                current = orderRepository.save(current.transitionTo(OrderStatus.WAITING));
            }
        } catch (RuntimeException persistenceFailure) {
            cancelPersistedOrder(order.id(), persistenceFailure, OrderStatus.CREATED, OrderStatus.WAITING);
            throw persistenceFailure;
        }
        if (current.status() == OrderStatus.WAITING) {
            waiting.putIfAbsent(current.id(), current);
            scheduleAvailableOrders();
        }
    }

    @Override
    public synchronized List<Order> waitingOrders() {
        return List.copyOf(waiting.values());
    }

    @Override
    public synchronized void scheduleAvailableOrders() {
        handOffAllocation();
        var blockedDishes = EnumSet.noneOf(DishType.class);
        for (Order queued : strategy.orderWaitingOrders(waitingOrders())) {
            Order current = orderRepository.findById(queued.id()).orElse(queued);
            if (current.status() != OrderStatus.WAITING) {
                waiting.remove(queued.id());
                continue;
            }

            DishDefinition dish = dishes.get(current.dishType());
            if (dish == null || !accessPolicy.canAccess(current.submitter(), dish)) {
                orderRepository.save(current.transitionTo(OrderStatus.REJECTED));
                waiting.remove(current.id());
                continue;
            }

            if (blockedDishes.contains(current.dishType())) continue;
            var candidates = resourceManager.availableWindows().stream()
                    .filter(window -> window.dishType() == current.dishType())
                    .toList();
            var allocation = resourceAllocator.tryAllocate(current, candidates);
            if (allocation.isEmpty()) {
                if (!strategy.independentDishes()) return;
                blockedDishes.add(current.dishType());
                continue;
            }

            ResourceAllocation reserved = allocation.get();
            Order allocated = saveAllocatedOrder(current, reserved);
            waiting.remove(current.id());
            pendingHandoff = new PendingHandoff(allocated, reserved);
            handOffAllocation();
        }
    }

    private Order saveAllocatedOrder(Order order, ResourceAllocation reserved) {
        try {
            return orderRepository.save(order.transitionTo(OrderStatus.ALLOCATED));
        } catch (RuntimeException saveFailure) {
            try {
                resourceManager.release(reserved);
            } catch (RuntimeException releaseFailure) {
                saveFailure.addSuppressed(releaseFailure);
            }
            cancelPersistedOrder(order.id(), saveFailure, OrderStatus.ALLOCATED);
            throw saveFailure;
        }
    }

    private void cancelPersistedOrder(String orderId, RuntimeException failure, OrderStatus... cancellable) {
        try {
            orderRepository.findById(orderId).ifPresent(current -> {
                for (OrderStatus status : cancellable) {
                    if (current.status() == status) {
                        orderRepository.save(current.transitionTo(OrderStatus.CANCELLED));
                        waiting.remove(orderId);
                        return;
                    }
                }
                if (current.status() != OrderStatus.WAITING) waiting.remove(orderId);
            });
        } catch (RuntimeException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }

    private void handOffAllocation() {
        if (pendingHandoff != null) {
            PendingHandoff handoff = pendingHandoff;
            try {
                onAllocated.accept(handoff.order(), handoff.allocation());
            } catch (RuntimeException startupFailure) {
                pendingHandoff = null;
                try {
                    resourceManager.release(handoff.allocation());
                } catch (RuntimeException releaseFailure) {
                    startupFailure.addSuppressed(releaseFailure);
                }
                try {
                    orderRepository.findById(handoff.order().id()).ifPresent(current -> {
                        if (current.status() == OrderStatus.ALLOCATED || current.status() == OrderStatus.IN_PROGRESS) {
                            orderRepository.save(current.transitionTo(OrderStatus.CANCELLED));
                        }
                    });
                } catch (RuntimeException persistenceFailure) {
                    startupFailure.addSuppressed(persistenceFailure);
                }
                throw startupFailure;
            }
            pendingHandoff = null;
        }
    }

    private record PendingHandoff(Order order, ResourceAllocation allocation) { }
}
