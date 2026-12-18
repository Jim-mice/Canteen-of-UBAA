import menu.DishType;
import order.Order;
import order.OrderRepository;
import order.ResourceRequirement;
import resource.Chef;
import resource.ChefStatus;
import resource.ResourceManager;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/** Command-line business demonstration backed by the same runtime factory as the Swing workbench. */
public final class CanteenApplication {
    private CanteenApplication() { }

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        CanteenRuntime runtime = CanteenRuntime.createDefault();
        System.out.printf("智能食堂启动：%d 个窗口，%d 名厨师，仿真时间 %s%n",
                runtime.configuration().windows().size(), runtime.configuration().totalChefCount(),
                runtime.simulationClock().now());

        Order noodles = runtime.orderService().submit(runtime.regularUser(), DishType.BEEF_NOODLES,
                new BigDecimal("30.00"), new ResourceRequirement(6, false));
        Order queuedNoodles = runtime.orderService().submit(runtime.regularUser(), DishType.BEEF_NOODLES,
                new BigDecimal("15.00"), new ResourceRequirement(3, true));
        Order specialty = runtime.orderService().submit(runtime.hunanUser(), DishType.HUNAN_SPECIALTY,
                new BigDecimal("25.00"), new ResourceRequirement(5, true));
        Order chicken = runtime.orderService().submit(runtime.regularUser(), DishType.YELLOW_BRAISED_CHICKEN,
                new BigDecimal("25.00"), new ResourceRequirement(5, false));

        for (String id : List.of(noodles.id(), queuedNoodles.id(), specialty.id(), chicken.id())) {
            printOrder(runtime.orderRepository(), id);
        }
        printResourceState(runtime);

        runtime.simulationRunner().advance(Duration.ofMinutes(10), runtime.schedulerService());
        System.out.printf("仿真推进后时间：%s%n", runtime.simulationClock().now());
        for (String id : List.of(noodles.id(), queuedNoodles.id(), specialty.id(), chicken.id())) {
            printOrder(runtime.orderRepository(), id);
        }
        printResourceState(runtime);
    }

    private static void printOrder(OrderRepository orders, String id) {
        Order order = orders.findById(id).orElseThrow();
        System.out.printf("订单 %s | 用户 %s | 菜品 %s | 金额 %s 元 | 厨师 %d | 同窗口 %s | 状态 %s%n",
                order.id(), order.submitter().displayName(), order.dishType(), order.amount(),
                order.requirement().chefCount(), order.requirement().sameWindowRequired(), order.status());
    }

    private static void printResourceState(CanteenRuntime runtime) {
        ResourceManager resources = runtime.resourceManager();
        System.out.println("资源分配：");
        for (var window : runtime.windowRepository().findAll()) {
            List<String> working = window.chefs().stream()
                    .filter(chef -> resources.chefStatus(chef.id()) == ChefStatus.WORKING)
                    .map(Chef::id).toList();
            if (!working.isEmpty()) {
                System.out.printf("  %s (%s): %s%n", window.id(), window.dishType(), String.join(", ", working));
            }
        }
        long working = runtime.configuration().windows().stream().flatMap(window -> window.chefs().stream())
                .filter(chef -> resources.chefStatus(chef.id()) == ChefStatus.WORKING).count();
        long idle = runtime.configuration().windows().stream().flatMap(window -> window.chefs().stream())
                .filter(chef -> resources.chefStatus(chef.id()) == ChefStatus.IDLE).count();
        System.out.printf("厨师状态：工作中 %d，空闲 %d，总计 %d%n", working, idle, working + idle);
    }
}
