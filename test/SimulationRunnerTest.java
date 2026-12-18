import config.CanteenConfiguration;
import menu.DishType;
import order.Order;
import order.OrderRepository;
import order.OrderStatus;
import order.ResourceRequirement;
import resource.ChefStatus;
import resource.ResourceAllocation;
import resource.ResourceManager;
import resource.Window;
import resource.WindowStatus;
import scheduling.DefaultSchedulerService;
import scheduling.FifoSchedulingStrategy;
import simulation.ManualSimulationClock;
import simulation.SimulationRunner;
import user.RegularUser;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class SimulationRunnerTest {
    private SimulationRunnerTest() { }

    public static void run() {
        largeAdvanceStartsWaitingOrderAtReleaseTime();
        subNanosecondDurationRoundsUp();
        retriesReleaseAndSchedulingAfterFailures();
    }

    private static void largeAdvanceStartsWaitingOrderAtReleaseTime() {
        var simulation = new Fixture();
        simulation.enqueue("first", "20");
        simulation.enqueue("second", "20");

        assertEquals(OrderStatus.IN_PROGRESS, simulation.status("first"), "First order starts immediately");
        assertEquals(OrderStatus.WAITING, simulation.status("second"), "Second order waits for chefs");
        simulation.advance(Duration.ofMinutes(4));

        assertEquals(Instant.EPOCH.plusSeconds(240), simulation.clock.now(), "Requested simulation time");
        assertEquals(OrderStatus.COMPLETED, simulation.status("first"), "First order completes");
        assertEquals(OrderStatus.COMPLETED, simulation.status("second"), "Second order starts at minute two and finishes at minute four");
        assertEquals(2, simulation.resources.releaseCount, "Both allocations are released");
    }

    private static void subNanosecondDurationRoundsUp() {
        var simulation = new Fixture();
        simulation.enqueue("fractional", "0.000000000001");

        assertThrows(IllegalArgumentException.class, () -> simulation.advance(Duration.ofNanos(-1)));
        assertEquals(Instant.EPOCH, simulation.clock.now(), "Negative advance leaves the clock unchanged");
        simulation.advance(Duration.ZERO);
        assertEquals(OrderStatus.IN_PROGRESS, simulation.status("fractional"), "Positive duration must take at least one nanosecond");
        simulation.advance(Duration.ofNanos(1));
        assertEquals(OrderStatus.COMPLETED, simulation.status("fractional"), "Order completes at its rounded deadline");
    }

    private static void retriesReleaseAndSchedulingAfterFailures() {
        var simulation = new Fixture();
        simulation.enqueue("first", "20");
        simulation.enqueue("second", "20");
        simulation.resources.failNextRelease = true;

        assertThrows(IllegalStateException.class, () -> simulation.advance(Duration.ofMinutes(2)));
        assertEquals(OrderStatus.COMPLETED, simulation.status("first"), "Completion survives a release error");
        assertEquals(OrderStatus.WAITING, simulation.status("second"), "Second order waits until release succeeds");

        simulation.resources.failNextReserve = true;
        assertThrows(IllegalStateException.class, () -> simulation.advance(Duration.ZERO));
        assertEquals(1, simulation.resources.releaseCount, "Retry releases the allocation once");
        assertEquals(OrderStatus.WAITING, simulation.status("second"), "Second order stays queued on a scheduling error");

        simulation.advance(Duration.ZERO);
        assertEquals(1, simulation.resources.releaseCount, "Scheduling retry does not repeat release");
        assertEquals(OrderStatus.IN_PROGRESS, simulation.status("second"), "Scheduling retry starts the waiting order");
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!expected.equals(actual)) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static void assertThrows(Class<? extends RuntimeException> expected, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException error) {
            if (expected.isInstance(error)) {
                return;
            }
            throw new AssertionError("Unexpected exception", error);
        }
        throw new AssertionError("Expected " + expected.getSimpleName());
    }

    private static final class Fixture {
        final ManualSimulationClock clock = new ManualSimulationClock(Instant.EPOCH);
        final InMemoryOrders orders = new InMemoryOrders();
        final TestResources resources = new TestResources();
        final SimulationRunner simulation = new SimulationRunner(clock, orders,
                (amount, chefs) -> amount.divide(BigDecimal.valueOf(chefs), MathContext.DECIMAL128), resources);
        final DefaultSchedulerService scheduler = new DefaultSchedulerService(new FifoSchedulingStrategy(), orders,
                (order, windows) -> resources.reserve(order.id(), windows, order.requirement().chefCount(),
                        order.requirement().sameWindowRequired()),
                resources, (user, dish) -> true, resources.configuration.dishes(), simulation::start);

        void enqueue(String id, String amount) {
            var order = new Order(id, new RegularUser("U-1", "Test user"), DishType.YELLOW_BRAISED_CHICKEN,
                    new BigDecimal(amount), new ResourceRequirement(10, true), clock.now(), OrderStatus.CREATED);
            scheduler.enqueue(orders.save(order));
        }

        void advance(Duration duration) {
            simulation.advance(duration, scheduler);
        }

        OrderStatus status(String id) {
            return orders.findById(id).orElseThrow().status();
        }
    }

    private static final class InMemoryOrders implements OrderRepository {
        private final Map<String, Order> orders = new HashMap<>();

        @Override
        public Optional<Order> findById(String id) {
            return Optional.ofNullable(orders.get(id));
        }

        @Override
        public Order save(Order order) {
            orders.put(order.id(), order);
            return order;
        }

        @Override
        public List<Order> findByStatus(OrderStatus status) {
            return orders.values().stream().filter(order -> order.status() == status).toList();
        }
    }

    /** Test double for a single production slot at the chicken window. */
    private static final class TestResources implements ResourceManager {
        final CanteenConfiguration configuration = CanteenConfiguration.defaults();
        private ResourceAllocation held;
        boolean failNextRelease;
        boolean failNextReserve;
        int releaseCount;

        @Override
        public List<Window> availableWindows() {
            return configuration.windows();
        }

        @Override
        public Optional<ResourceAllocation> reserve(String id, List<Window> windows, int chefCount, boolean sameWindow) {
            if (failNextReserve) {
                failNextReserve = false;
                throw new IllegalStateException("Temporary reservation error");
            }
            if (held != null || windows.isEmpty()) {
                return Optional.empty();
            }
            Window window = windows.get(0);
            held = new ResourceAllocation(id, List.of(window), window.chefs().subList(0, chefCount));
            return Optional.of(held);
        }

        @Override
        public void release(ResourceAllocation allocation) {
            if (failNextRelease) {
                failNextRelease = false;
                throw new IllegalStateException("Temporary release error");
            }
            assertEquals(held, allocation, "Allocation being released");
            held = null;
            releaseCount++;
        }

        @Override
        public ChefStatus chefStatus(String id) {
            return held != null && held.chefs().stream().anyMatch(chef -> chef.id().equals(id))
                    ? ChefStatus.WORKING : ChefStatus.IDLE;
        }

        @Override
        public WindowStatus windowStatus(String id) {
            return WindowStatus.OPEN;
        }
    }
}
