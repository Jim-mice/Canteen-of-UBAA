import config.CanteenConfiguration;
import menu.DishDefinition;
import menu.DishType;
import order.Order;
import order.OrderStatus;
import order.ResourceRequirement;
import resource.*;
import user.RegularUser;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class ResourceModuleTest {
    private ResourceModuleTest() { }

    public static void main(String[] args) {
        run();
        System.out.println("PASS ResourceModuleTest");
    }

    public static void run() {
        customConfigurationAndValidation();
        repositoryLookupAndCopies();
        sameWindowAndCrossWindowAllocation();
        failedReservationIsAtomic();
        closedWindowsAndOfflineChefs();
        releaseOwnershipAndStaleAllocations();
        candidatesAndInvalidRequests();
        concurrentReservationsDoNotOverbook();
    }

    private static void customConfigurationAndValidation() {
        int[] capacities = {2, 1};
        var dish = new DishDefinition(DishType.BEEF_NOODLES, "自定义面", 2, 3,
                Optional.empty(), capacities);
        capacities[0] = 99;
        dish.chefsPerWindow()[0] = 99;
        var configuration = CanteenConfiguration.fromDishes(List.of(dish));
        equal(3, configuration.totalChefCount(), "自定义容量及防御性复制");
        equal(2, configuration.windows().get(0).chefs().size(), "每窗容量");
        expect(IllegalArgumentException.class,
                () -> CanteenConfiguration.fromDishes(List.of(dish, dish)));
        expect(IllegalArgumentException.class,
                () -> new CanteenConfiguration(List.of(dish), List.of(configuration.windows().get(0))));
        expect(IllegalArgumentException.class,
                () -> new CanteenConfiguration(List.of(), configuration.windows()));
        expect(IllegalArgumentException.class,
                () -> new DishDefinition(DishType.BEEF_NOODLES, "溢出", 3, 1, Optional.empty(),
                        new int[]{Integer.MAX_VALUE, Integer.MAX_VALUE, 3}));
    }

    private static void repositoryLookupAndCopies() {
        var source = new ArrayList<>(CanteenConfiguration.defaults().windows());
        var repository = new InMemoryWindowRepository(source);
        source.clear();
        equal(8, repository.findAll().size(), "Repository 复制输入");
        equal(4, repository.findByDishType(DishType.BEEF_NOODLES).size(), "按菜品查询");
        equal(Optional.empty(), repository.findById("missing"), "未知窗口查询");
        expect(UnsupportedOperationException.class, () -> repository.findAll().clear());
        var first = repository.findAll().get(0);
        expect(IllegalArgumentException.class, () -> new InMemoryWindowRepository(List.of(first, first)));
        var duplicateChef = new Chef(first.chefs().get(0).id(), "other");
        expect(IllegalArgumentException.class, () -> new InMemoryWindowRepository(List.of(first,
                new Window("other", first.dishType(), List.of(duplicateChef)))));
    }

    private static void sameWindowAndCrossWindowAllocation() {
        var manager = defaults();
        var allocator = new DefaultResourceAllocator(manager);
        var same = allocator.tryAllocate(order("same", 3, true), manager.availableWindows()).orElseThrow();
        equal(1, same.windows().size(), "同窗订单仅使用一窗");
        equal(3, same.chefs().size(), "精确申请人数");
        equal(DishType.BEEF_NOODLES, same.windows().get(0).dishType(), "不使用其他菜品窗口");
        var cross = allocator.tryAllocate(order("cross", 7, false), manager.availableWindows()).orElseThrow();
        equal(3, cross.windows().size(), "跨窗组合剩余 3/2/2 人");
        equal(7, cross.chefs().size(), "跨窗人数");
        equal(10L, busy(manager), "两笔订单没有重复分配");
        manager.release(same);
        manager.release(cross);
        equal(0L, busy(manager), "释放全部资源");
        equal(ChefStatus.IDLE, CanteenConfiguration.defaults().windows().get(0).chefs().get(0).status(),
                "配置对象保持不可变");
        check(allocator.tryAllocate(order("impossible-same", 4, true), manager.availableWindows()).isEmpty(),
                "单窗不足时不组合窗口");
        var all = allocator.tryAllocate(order("all", 10, false), manager.availableWindows()).orElseThrow();
        equal(4, all.windows().size(), "允许组合四个同菜品窗口");
    }

    private static void failedReservationIsAtomic() {
        var manager = defaults();
        var allocator = new DefaultResourceAllocator(manager);
        var stale = manager.availableWindows();
        var held = allocator.tryAllocate(order("held", 8, false), stale).orElseThrow();
        check(allocator.tryAllocate(order("wait", 3, false), stale).isEmpty(), "使用旧快照仍检查实时余量");
        equal(8L, busy(manager), "失败不占用剩余两人");
        manager.release(held);
        check(allocator.tryAllocate(order("wait", 3, false), stale).isPresent(), "释放后等待订单可重试");
        var fresh = defaults();
        check(new DefaultResourceAllocator(fresh).tryAllocate(order("too-large", 11, false),
                fresh.availableWindows()).isEmpty(), "超过菜品容量返回 empty，由订单模块决定拒绝");
        equal(0L, busy(fresh), "超容量失败无部分占用");
    }

    private static void closedWindowsAndOfflineChefs() {
        var manager = defaults();
        var stale = manager.availableWindows();
        var first = stale.get(0);
        manager.setWindowStatus(first.id(), WindowStatus.CLOSED);
        equal(7, manager.availableWindows().size(), "关闭窗口从可用列表移除");
        check(manager.reserve("closed", List.of(first), 1, false).isEmpty(), "旧快照无法预约已关闭窗口");
        manager.setWindowStatus(first.id(), WindowStatus.OPEN);
        String chefId = first.chefs().get(0).id();
        manager.setChefStatus(chefId, ChefStatus.OFFLINE);
        check(manager.reserve("offline", List.of(first), 3, true).isEmpty(), "离线厨师不参与分配");
        equal(ChefStatus.OFFLINE, manager.availableWindows().get(0).chefs().get(0).status(), "实时状态快照");
        manager.setChefStatus(chefId, ChefStatus.IDLE);
        var allocation = manager.reserve("active", List.of(first), 3, true).orElseThrow();
        expect(IllegalStateException.class, () -> manager.setChefStatus(chefId, ChefStatus.OFFLINE));
        expect(IllegalStateException.class, () -> manager.setChefStatus(chefId, ChefStatus.IDLE));
        manager.setWindowStatus(first.id(), WindowStatus.CLOSED);
        manager.release(allocation);
        equal(ChefStatus.IDLE, manager.chefStatus(chefId), "关闭窗口仍可释放在制订单");
        equal(WindowStatus.CLOSED, manager.windowStatus(first.id()), "释放不擅自开放窗口");
        var offline = new Window("initial", DishType.BEEF_NOODLES,
                List.of(new Chef("offline", "initial", ChefStatus.OFFLINE)), WindowStatus.CLOSED);
        var initialized = new InMemoryResourceManager(List.of(offline));
        equal(ChefStatus.OFFLINE, initialized.chefStatus("offline"), "保留初始离线状态");
        equal(List.of(), initialized.availableWindows(), "保留初始关闭状态");
        expect(IllegalArgumentException.class, () -> new InMemoryResourceManager(List.of(
                new Window("busy", DishType.BEEF_NOODLES,
                        List.of(new Chef("busy-chef", "busy", ChefStatus.WORKING))))));
    }

    private static void releaseOwnershipAndStaleAllocations() {
        var manager = defaults();
        var allocation = manager.reserve("reuse", manager.availableWindows().subList(0, 1), 1, true).orElseThrow();
        expect(IllegalStateException.class,
                () -> manager.reserve("reuse", manager.availableWindows().subList(0, 1), 1, true));
        var copy = new ResourceAllocation(allocation.orderId(), allocation.windows(), allocation.chefs());
        manager.release(copy);
        equal(1L, busy(manager), "复制的分配对象不能释放实际占用");
        defaults().release(allocation);
        equal(1L, busy(manager), "其他管理器无法释放占用");
        manager.release(allocation);
        manager.release(allocation);
        equal(0L, busy(manager), "重复释放幂等");
        var next = manager.reserve("reuse", manager.availableWindows().subList(0, 1), 1, true).orElseThrow();
        manager.release(allocation);
        equal(1L, busy(manager), "旧分配不能释放同 ID 新预约");
        manager.release(next);
    }

    private static void candidatesAndInvalidRequests() {
        var manager = defaults();
        var first = manager.availableWindows().get(0);
        check(manager.reserve("duplicate", List.of(first, first), 4, false).isEmpty(), "重复窗口不重复计数");
        equal(0L, busy(manager), "重复窗口失败无占用");
        expect(IllegalArgumentException.class, () -> manager.chefStatus("missing"));
        expect(IllegalArgumentException.class, () -> manager.windowStatus("missing"));
        expect(IllegalArgumentException.class, () -> manager.setWindowStatus("missing", WindowStatus.OPEN));
        expect(IllegalArgumentException.class, () -> manager.reserve("bad", List.of(first), 0, false));
        expect(IllegalArgumentException.class, () -> manager.reserve(" ", List.of(first), 1, false));
        expect(IllegalArgumentException.class, () -> manager.reserve("mixed", manager.availableWindows(), 1, false));
        var unknown = new Window("missing", first.dishType(), List.of(new Chef("fake", "missing")));
        expect(IllegalArgumentException.class, () -> manager.reserve("bad-window", List.of(unknown), 1, false));
        var spoofed = new Window(first.id(), DishType.WONTON, first.chefs());
        expect(IllegalArgumentException.class, () -> manager.reserve("spoof", List.of(spoofed), 1, false));
        equal(0L, busy(manager), "非法调用不改变资源");
        var restricted = manager.availableWindows().subList(0, 1);
        var allocated = new DefaultResourceAllocator(manager).tryAllocate(order("restricted", 3, true), restricted)
                .orElseThrow();
        equal(first.id(), allocated.windows().get(0).id(), "不越过调用方给定候选窗口");
    }

    private static void concurrentReservationsDoNotOverbook() {
        var window = new Window("single", DishType.BEEF_NOODLES, List.of(new Chef("only", "single")));
        var manager = new InMemoryResourceManager(List.of(window));
        var executor = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        try {
            var one = executor.submit(() -> { start.await(); return manager.reserve("one", List.of(window), 1, true); });
            var two = executor.submit(() -> { start.await(); return manager.reserve("two", List.of(window), 1, true); });
            start.countDown();
            var first = one.get(5, TimeUnit.SECONDS);
            var second = two.get(5, TimeUnit.SECONDS);
            equal(1, (first.isPresent() ? 1 : 0) + (second.isPresent() ? 1 : 0), "并发仅一笔预约成功");
            first.ifPresent(manager::release);
            second.ifPresent(manager::release);
            equal(ChefStatus.IDLE, manager.chefStatus("only"), "并发预约释放后恢复");
        } catch (Exception exception) {
            throw new AssertionError("并发测试失败", exception);
        } finally {
            executor.shutdownNow();
        }
    }

    private static InMemoryResourceManager defaults() {
        return new InMemoryResourceManager(CanteenConfiguration.defaults().windows());
    }

    private static Order order(String id, int count, boolean sameWindow) {
        return new Order(id, new RegularUser("U", "测试用户"), DishType.BEEF_NOODLES, BigDecimal.TEN,
                new ResourceRequirement(count, sameWindow), Instant.EPOCH, OrderStatus.WAITING);
    }

    private static long busy(InMemoryResourceManager manager) {
        return CanteenConfiguration.defaults().windows().stream().flatMap(window -> window.chefs().stream())
                .filter(chef -> manager.chefStatus(chef.id()) == ChefStatus.WORKING).count();
    }

    private static void equal(Object expected, Object actual, String label) {
        if (!expected.equals(actual)) throw new AssertionError(label + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    private static void expect(Class<? extends Throwable> type, Runnable action) {
        try {
            action.run();
        } catch (Throwable actual) {
            if (type.isInstance(actual)) return;
            throw new AssertionError("Expected " + type.getSimpleName(), actual);
        }
        throw new AssertionError("Expected " + type.getSimpleName());
    }
}
