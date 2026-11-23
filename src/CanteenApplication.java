import config.CanteenConfiguration;
import menu.DishType;
import order.DefaultOrderService;
import order.DefaultWorkloadCalculator;
import order.InMemoryOrderRepository;
import order.Order;
import order.OrderRepository;
import order.ResourceRequirement;
import resource.Chef;
import resource.ChefStatus;
import resource.DefaultResourceAllocator;
import resource.InMemoryResourceManager;
import resource.InMemoryWindowRepository;
import resource.ResourceAllocator;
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
import user.UserRepository;
import user.WindowAccessPolicy;

import java.math.BigDecimal;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Assembles the production modules and demonstrates real order submission and fulfillment. */
public final class CanteenApplication {
    private CanteenApplication() { }

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        CanteenConfiguration configuration = CanteenConfiguration.defaults();
        UserRepository users = new InMemoryUserRepository();
        OrderRepository orders = new InMemoryOrderRepository();
        var windows = new InMemoryWindowRepository(configuration.windows());
        ResourceManager resources = new InMemoryResourceManager(windows);
        ResourceAllocator allocator = new DefaultResourceAllocator(resources);
        WindowAccessPolicy accessPolicy = new DefaultWindowAccessPolicy();
        var workload = new DefaultWorkloadCalculator();
        var clock = new ManualSimulationClock(Instant.parse("2026-01-01T08:00:00Z"));
        var runner = new SimulationRunner(clock, orders, workload, resources);
        SchedulerService scheduler = new DefaultSchedulerService(
                new FifoSchedulingStrategy(), orders, allocator, resources,
                accessPolicy, configuration.dishes(), runner::start);
        var orderService = new DefaultOrderService(
                users, orders, accessPolicy, scheduler, clock, configuration.dishes());

        User regular = users.save(new RegularUser("U-REG-1", "普通用户小明"));
        User hunan = users.save(new GroupUser("U-HUN-1", "湖南用户小湘", Set.of(UserGroup.HUNAN)));

        System.out.printf("智能食堂启动：%d 个窗口，%d 名厨师，仿真时间 %s%n",
                configuration.windows().size(), configuration.totalChefCount(), clock.now());
        Order noodles = orderService.submit(regular, DishType.BEEF_NOODLES,
                new BigDecimal("30.00"), new ResourceRequirement(6, false));
        Order queuedNoodles = orderService.submit(regular, DishType.BEEF_NOODLES,
                new BigDecimal("15.00"), new ResourceRequirement(3, true));
        Order specialty = orderService.submit(hunan, DishType.HUNAN_SPECIALTY,
                new BigDecimal("25.00"), new ResourceRequirement(5, true));
        Order chicken = orderService.submit(regular, DishType.YELLOW_BRAISED_CHICKEN,
                new BigDecimal("25.00"), new ResourceRequirement(5, false));

        printOrder(orders, noodles.id());
        printOrder(orders, queuedNoodles.id());
        printOrder(orders, specialty.id());
        printOrder(orders, chicken.id());
        printResourceState(resources, windows, configuration);

        runner.advance(Duration.ofMinutes(10), scheduler);

        System.out.printf("仿真推进后时间：%s%n", clock.now());
        for (String id : List.of(noodles.id(), queuedNoodles.id(), specialty.id(), chicken.id())) {
            printOrder(orders, id);
        }
        printResourceState(resources, windows, configuration);
    }

    private static void printOrder(OrderRepository orders, String id) {
        Order order = orders.findById(id).orElseThrow();
        System.out.printf("订单 %s | 用户 %s | 菜品 %s | 金额 %s 元 | 厨师 %d | 同窗口 %s | 状态 %s%n",
                order.id(), order.submitter().displayName(), order.dishType(), order.amount(),
                order.requirement().chefCount(), order.requirement().sameWindowRequired(), order.status());
    }

    private static void printResourceState(ResourceManager resources, InMemoryWindowRepository windows,
                                           CanteenConfiguration configuration) {
        System.out.println("资源分配：");
        for (var window : windows.findAll()) {
            List<String> working = window.chefs().stream()
                    .filter(chef -> resources.chefStatus(chef.id()) == ChefStatus.WORKING)
                    .map(Chef::id).toList();
            if (!working.isEmpty()) {
                System.out.printf("  %s (%s): %s%n", window.id(), window.dishType(), String.join(", ", working));
            }
        }
        long working = configuration.windows().stream().flatMap(window -> window.chefs().stream())
                .filter(chef -> resources.chefStatus(chef.id()) == ChefStatus.WORKING).count();
        long idle = configuration.windows().stream().flatMap(window -> window.chefs().stream())
                .filter(chef -> resources.chefStatus(chef.id()) == ChefStatus.IDLE).count();
        System.out.printf("厨师状态：工作中 %d，空闲 %d，总计 %d%n", working, idle, working + idle);
    }
}
