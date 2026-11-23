import config.CanteenConfiguration;
import menu.DishDefinition;
import menu.DishType;
import order.DefaultOrderService;
import order.DefaultWorkloadCalculator;
import order.InMemoryOrderRepository;
import order.Order;
import order.OrderRejectedException;
import order.OrderRepository;
import order.OrderStatus;
import order.ResourceRequirement;
import order.WorkloadCalculator;
import resource.ChefStatus;
import resource.DefaultResourceAllocator;
import resource.InMemoryResourceManager;
import resource.InMemoryWindowRepository;
import resource.ResourceAllocation;
import resource.ResourceManager;
import scheduling.DefaultSchedulerService;
import scheduling.FifoSchedulingStrategy;
import scheduling.SchedulerService;
import simulation.ManualSimulationClock;
import simulation.SimulationRunner;
import user.DefaultWindowAccessPolicy;
import user.GroupUser;
import user.InMemoryUserRepository;
import user.RegularUser;
import user.User;
import user.UserGroup;
import user.WindowAccessPolicy;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** End-to-end tests using the real A, B and C implementations and shared instances. */
public final class SystemIntegrationTest {
    private SystemIntegrationTest() { }

    public static void run() {
        regularUserOrderRunsToCompletion();
        restrictedDishUsesGroupMembership();
        sameWindowAndCrossWindowCapacityRules();
        fullWindowQueueResumesAfterRelease();
        differentDishesRunInParallel();
        invalidOrdersDoNotOccupyResources();
        allResourcesReturnToIdle();
        startupFailureCancelsAndReleasesAllocation();
        enqueuePersistenceFailureDoesNotLeaveCreatedOrder();
        completionPersistenceFailureReleasesResources();
    }

    private static void regularUserOrderRunsToCompletion() {
        Fixture f = new Fixture();
        Order order = f.orders.submit(f.regular, DishType.BEEF_NOODLES, money("20"), new ResourceRequirement(2, true));
        equal(OrderStatus.IN_PROGRESS, order.status(), "正常订单提交后开始制作");
        ResourceAllocation allocation = f.allocations.get(order.id());
        check(allocation != null, "调度器交给仿真器真实分配对象");
        equal(2, allocation.chefs().size(), "实际分配厨师数量");
        equal(1, allocation.windows().size(), "同窗订单只分配一个窗口");
        f.runner.advance(Duration.ofMinutes(10), f.scheduler);
        equal(OrderStatus.COMPLETED, f.ordersRepository.findById(order.id()).orElseThrow().status(), "订单完成");
        f.assertAllOpenChefsIdle();
    }

    private static void restrictedDishUsesGroupMembership() {
        Fixture f = new Fixture();
        expect(OrderRejectedException.class, () -> f.orders.submit(f.regular, DishType.HUNAN_SPECIALTY,
                money("25"), new ResourceRequirement(5, true)), "普通用户不能访问湖南专属菜品");
        equal(0, f.ordersRepository.findByStatus(OrderStatus.CREATED).size(), "拒绝订单未保存");
        equal(0, f.scheduler.waitingOrders().size(), "拒绝订单未入队");
        Order hunanOrder = f.orders.submit(f.hunan, DishType.HUNAN_SPECIALTY, money("25"),
                new ResourceRequirement(5, true));
        equal(OrderStatus.IN_PROGRESS, hunanOrder.status(), "湖南组成员可下单");
        equal(DishType.HUNAN_SPECIALTY, f.allocations.get(hunanOrder.id()).windows().get(0).dishType(),
                "专属订单使用对应菜品窗口");
        f.runner.advance(Duration.ofMinutes(5), f.scheduler);
        equal(OrderStatus.COMPLETED, f.latest(hunanOrder).status(), "湖南组订单完成");
    }

    private static void sameWindowAndCrossWindowCapacityRules() {
        Fixture same = new Fixture();
        Order three = same.orders.submit(same.regular, DishType.BEEF_NOODLES, money("30"),
                new ResourceRequirement(3, true));
        equal(1, same.allocations.get(three.id()).windows().size(), "3 人同窗成功");

        Fixture tooLargeSame = new Fixture();
        expect(OrderRejectedException.class, () -> tooLargeSame.orders.submit(tooLargeSame.regular,
                DishType.BEEF_NOODLES, money("40"), new ResourceRequirement(4, true)), "4 人同窗超出最大窗口容量");
        equal(0L, tooLargeSame.workingChefCount(), "静态拒绝不占用厨师");

        Fixture cross = new Fixture();
        Order four = cross.orders.submit(cross.regular, DishType.BEEF_NOODLES, money("40"),
                new ResourceRequirement(4, false));
        ResourceAllocation allocation = cross.allocations.get(four.id());
        equal(4, allocation.chefs().size(), "跨窗订单分配完整厨师数");
        check(allocation.windows().size() >= 2, "牛肉面 4 人跨窗分配组合多个窗口");
    }

    private static void fullWindowQueueResumesAfterRelease() {
        Fixture f = new Fixture();
        Order first = f.orders.submit(f.regular, DishType.YELLOW_BRAISED_CHICKEN, money("100"),
                new ResourceRequirement(10, true));
        Order second = f.orders.submit(f.regular, DishType.YELLOW_BRAISED_CHICKEN, money("100"),
                new ResourceRequirement(10, true));
        equal(OrderStatus.IN_PROGRESS, first.status(), "第一单占满窗口并制作");
        equal(OrderStatus.WAITING, second.status(), "第二单因暂时无资源等待");
        equal(10L, f.workingChefCount(), "失败的资源申请没有部分占用");
        equal(List.of(second.id()), f.scheduler.waitingOrders().stream().map(Order::id).toList(), "等待队列内容");

        f.runner.advance(Duration.ofMinutes(10), f.scheduler);
        equal(OrderStatus.COMPLETED, f.latest(first).status(), "第一单完成");
        equal(OrderStatus.IN_PROGRESS, f.latest(second).status(), "释放资源后第二单自动开始");
        equal(10L, f.workingChefCount(), "第二单完整取得资源");
        f.runner.advance(Duration.ofMinutes(10), f.scheduler);
        equal(OrderStatus.COMPLETED, f.latest(second).status(), "第二单最终完成");
        f.assertAllOpenChefsIdle();
    }

    private static void differentDishesRunInParallel() {
        Fixture f = new Fixture();
        Order noodles = f.orders.submit(f.regular, DishType.BEEF_NOODLES, money("20"),
                new ResourceRequirement(2, false));
        Order chicken = f.orders.submit(f.regular, DishType.YELLOW_BRAISED_CHICKEN, money("20"),
                new ResourceRequirement(2, false));
        equal(OrderStatus.IN_PROGRESS, noodles.status(), "牛肉面立即制作");
        equal(OrderStatus.IN_PROGRESS, chicken.status(), "黄焖鸡并行制作");
        var noodleWindowIds = f.allocations.get(noodles.id()).windows().stream().map(w -> w.id()).toList();
        var chickenWindowIds = f.allocations.get(chicken.id()).windows().stream().map(w -> w.id()).toList();
        check(noodleWindowIds.stream().noneMatch(chickenWindowIds::contains), "不同菜品使用不同资源池");
        f.runner.advance(Duration.ofMinutes(10), f.scheduler);
        equal(OrderStatus.COMPLETED, f.latest(noodles).status(), "并行牛肉面完成");
        equal(OrderStatus.COMPLETED, f.latest(chicken).status(), "并行黄焖鸡完成");
        f.assertAllOpenChefsIdle();
    }

    private static void invalidOrdersDoNotOccupyResources() {
        Fixture f = new Fixture();
        User unregistered = new RegularUser("UNKNOWN", "未登记用户");
        expect(OrderRejectedException.class, () -> f.orders.submit(unregistered, DishType.BEEF_NOODLES,
                money("10"), new ResourceRequirement(1, false)), "未登记用户拒绝");
        expect(IllegalArgumentException.class, () -> f.orders.submit(f.regular, DishType.BEEF_NOODLES,
                BigDecimal.ZERO, new ResourceRequirement(1, false)), "非正金额拒绝");
        expect(OrderRejectedException.class, () -> f.orders.submit(f.regular, DishType.BEEF_NOODLES,
                money("10"), new ResourceRequirement(11, false)), "超过菜品总容量拒绝");
        expect(OrderRejectedException.class, () -> f.orders.submit(f.regular, DishType.BEEF_NOODLES,
                money("10"), new ResourceRequirement(4, true)), "超过最大单窗容量拒绝");

        var onlyNoodles = new DishDefinition(DishType.BEEF_NOODLES, "测试牛肉面", 4, 10,
                Optional.empty(), new int[]{3, 3, 2, 2});
        Fixture restrictedConfiguration = new Fixture(CanteenConfiguration.fromDishes(List.of(onlyNoodles)),
                new DefaultWorkloadCalculator());
        expect(OrderRejectedException.class, () -> restrictedConfiguration.orders.submit(
                restrictedConfiguration.regular, DishType.WONTON, money("10"), new ResourceRequirement(1, false)),
                "未配置菜品拒绝");
        equal(0L, f.workingChefCount(), "所有非法订单都没有分配厨师");
        equal(0L, restrictedConfiguration.workingChefCount(), "未配置菜品没有占用资源");
    }

    private static void allResourcesReturnToIdle() {
        Fixture f = new Fixture();
        Order a = f.orders.submit(f.regular, DishType.BEEF_NOODLES, money("6"), new ResourceRequirement(2, true));
        Order b = f.orders.submit(f.hunan, DishType.HUNAN_SPECIALTY, money("10"), new ResourceRequirement(5, true));
        Order c = f.orders.submit(f.regular, DishType.YELLOW_BRAISED_CHICKEN, money("8"), new ResourceRequirement(4, false));
        f.runner.advance(Duration.ofMinutes(10), f.scheduler);
        for (Order order : List.of(a, b, c)) {
            equal(OrderStatus.COMPLETED, f.latest(order).status(), "完成状态存入共享 Repository");
        }
        equal(0, f.ordersRepository.findByStatus(OrderStatus.IN_PROGRESS).size(), "Repository 无遗留制作订单");
        equal(3, f.ordersRepository.findByStatus(OrderStatus.COMPLETED).size(), "Repository 查询到全部完成订单");
        equal(0, f.scheduler.waitingOrders().size(), "调度队列无残留订单");
        f.assertAllOpenChefsIdle();

        Order completed = f.latest(a);
        ResourceAllocation staleRestart = f.resources.reserve(completed.id(), f.resources.availableWindows().stream()
                .filter(window -> window.dishType() == completed.dishType()).toList(), 1, false).orElseThrow();
        Order duplicateStart = new Order(completed.id(), completed.submitter(), completed.dishType(), completed.amount(),
                completed.requirement(), completed.createdAt(), OrderStatus.ALLOCATED);
        f.runner.start(duplicateStart, staleRestart);
        equal(OrderStatus.COMPLETED, f.latest(completed).status(), "已完成订单不能重新启动");
        f.assertAllOpenChefsIdle();
    }

    private static void startupFailureCancelsAndReleasesAllocation() {
        WorkloadCalculator failingWorkload = (amount, chefs) -> {
            throw new IllegalStateException("simulated startup failure");
        };
        Fixture f = new Fixture(CanteenConfiguration.defaults(), failingWorkload);
        expect(IllegalStateException.class, () -> f.orders.submit(f.regular, DishType.BEEF_NOODLES,
                money("20"), new ResourceRequirement(2, true)), "仿真启动异常向调用者传播");
        equal(0L, f.workingChefCount(), "启动失败释放原始资源分配");
        equal(1, f.ordersRepository.findByStatus(OrderStatus.CANCELLED).size(), "失败订单终止为 CANCELLED");
        equal(0, f.scheduler.waitingOrders().size(), "失败启动订单不残留在等待队列");
        f.assertAllOpenChefsIdle();
    }

    private static void enqueuePersistenceFailureDoesNotLeaveCreatedOrder() {
        FailingOrderRepository failingRepository = new FailingOrderRepository();
        failingRepository.failOnStatus = OrderStatus.WAITING;
        Fixture f = new Fixture(CanteenConfiguration.defaults(), new DefaultWorkloadCalculator(), failingRepository);
        expect(IllegalStateException.class, () -> f.orders.submit(f.regular, DishType.BEEF_NOODLES,
                money("10"), new ResourceRequirement(1, false)), "enqueue 状态保存异常向上抛出");
        Order persisted = failingRepository.createdOrder;
        check(persisted != null, "故障前已创建的订单可追踪");
        equal(OrderStatus.CANCELLED, f.ordersRepository.findById(persisted.id()).orElseThrow().status(),
                "enqueue 失败的 CREATED 订单转为 CANCELLED");
        equal(0L, f.workingChefCount(), "enqueue 异常未占用资源");
        equal(0, f.scheduler.waitingOrders().size(), "enqueue 异常未留下等待队列项");
    }

    private static void completionPersistenceFailureReleasesResources() {
        FailingOrderRepository failingRepository = new FailingOrderRepository();
        Fixture f = new Fixture(CanteenConfiguration.defaults(), new DefaultWorkloadCalculator(), failingRepository);
        Order order = f.orders.submit(f.regular, DishType.BEEF_NOODLES, money("10"),
                new ResourceRequirement(1, true));
        failingRepository.failOnStatus = OrderStatus.COMPLETED;
        expect(IllegalStateException.class, () -> f.runner.advance(Duration.ofMinutes(10), f.scheduler),
                "完成状态保存异常向上抛出");
        equal(OrderStatus.CANCELLED, f.latest(order).status(), "完成持久化失败后订单尽力取消");
        equal(0L, f.workingChefCount(), "完成异常仍释放厨师");
        f.runner.advance(Duration.ZERO, f.scheduler);
        f.assertAllOpenChefsIdle();
    }

    private static BigDecimal money(String value) { return new BigDecimal(value); }

    private static final class Fixture {
        private final CanteenConfiguration configuration;
        private final InMemoryUserRepository users = new InMemoryUserRepository();
        private final OrderRepository ordersRepository;
        @SuppressWarnings("unused")
        private final InMemoryWindowRepository windowRepository;
        private final InMemoryResourceManager resources;
        private final Map<String, ResourceAllocation> allocations = new HashMap<>();
        private final ManualSimulationClock clock = new ManualSimulationClock(Instant.EPOCH);
        private final SimulationRunner runner;
        private final SchedulerService scheduler;
        private final DefaultOrderService orders;
        private final User regular;
        private final User hunan;

        private Fixture() { this(CanteenConfiguration.defaults(), new DefaultWorkloadCalculator()); }

        private Fixture(CanteenConfiguration configuration, WorkloadCalculator workload) {
            this(configuration, workload, new InMemoryOrderRepository());
        }

        private Fixture(CanteenConfiguration configuration, WorkloadCalculator workload, OrderRepository orderRepository) {
            this.configuration = configuration;
            ordersRepository = orderRepository;
            windowRepository = new InMemoryWindowRepository(configuration.windows());
            resources = new InMemoryResourceManager(windowRepository);
            var allocator = new DefaultResourceAllocator(resources);
            WindowAccessPolicy policy = new DefaultWindowAccessPolicy();
            runner = new SimulationRunner(clock, ordersRepository, workload, resources);
            scheduler = new DefaultSchedulerService(new FifoSchedulingStrategy(), ordersRepository, allocator,
                    resources, policy, configuration.dishes(), (order, allocation) -> {
                        allocations.put(order.id(), allocation);
                        runner.start(order, allocation);
                    });
            orders = new DefaultOrderService(users, ordersRepository, policy, scheduler, clock, configuration.dishes());
            regular = users.save(new RegularUser("U-REG", "普通用户"));
            hunan = users.save(new GroupUser("U-HUN", "湖南用户", Set.of(UserGroup.HUNAN)));
        }

        private Order latest(Order order) { return ordersRepository.findById(order.id()).orElseThrow(); }

        private long workingChefCount() {
            return configuration.windows().stream().flatMap(window -> window.chefs().stream())
                    .filter(chef -> resources.chefStatus(chef.id()) == ChefStatus.WORKING).count();
        }

        private void assertAllOpenChefsIdle() {
            for (var window : configuration.windows()) {
                if (resources.windowStatus(window.id()) != resource.WindowStatus.OPEN) continue;
                for (var chef : window.chefs()) {
                    if (resources.chefStatus(chef.id()) != ChefStatus.IDLE) {
                        throw new AssertionError("厨师未恢复空闲: " + chef.id());
                    }
                }
            }
        }
    }

    private static final class FailingOrderRepository implements OrderRepository {
        private final InMemoryOrderRepository delegate = new InMemoryOrderRepository();
        private OrderStatus failOnStatus;
        private boolean failureUsed;
        private Order createdOrder;

        @Override public Optional<Order> findById(String id) { return delegate.findById(id); }

        @Override public Order save(Order order) {
            if (order.status() == OrderStatus.CREATED) createdOrder = order;
            if (!failureUsed && order.status() == failOnStatus) {
                failureUsed = true;
                throw new IllegalStateException("simulated repository failure: " + failOnStatus);
            }
            return delegate.save(order);
        }

        @Override public List<Order> findByStatus(OrderStatus status) { return delegate.findByStatus(status); }
    }

    private static void equal(Object expected, Object actual, String label) {
        if (!expected.equals(actual)) throw new AssertionError(label + "：期望 " + expected + "，实际 " + actual);
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    private static void expect(Class<? extends Throwable> expected, Runnable action, String label) {
        try {
            action.run();
        } catch (Throwable actual) {
            if (expected.isInstance(actual)) return;
            throw new AssertionError(label + "：抛出了意外异常 " + actual, actual);
        }
        throw new AssertionError(label + "：未抛出预期异常 " + expected.getSimpleName());
    }
}
