import config.CanteenConfiguration;
import menu.*;
import order.*;
import resource.*;
import scheduling.*;
import simulation.*;
import user.RegularUser;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** One in-memory lunch session. All commands run on the same thread as the clock. */
public final class LunchSession {
    private final CanteenConfiguration config = CanteenConfiguration.defaults();
    final List<Window> windows = config.windows();
    final LunchCounters counters = new LunchCounters(windows);
    final LunchOrders orders = new LunchOrders();
    private final ManualSimulationClock clock = new ManualSimulationClock(Instant.EPOCH);
    private final SimulationRunner runner = new SimulationRunner(clock, orders, counters,
            (o,a) -> Duration.ofSeconds(LunchMenu.of(o.dishType()).seconds()));
    private final Map<DishType,Integer> stock = new EnumMap<>(DishType.class);
    private final Map<Window,Long> reopen = new HashMap<>();
    private final Map<String,Window> assigned = new HashMap<>();
    private final Map<String,Long> due = new HashMap<>();
    private final DefaultSchedulerService scheduler;
    private int serial;

    public LunchSession() {
        for (var d : DishType.values()) stock.put(d,LunchMenu.of(d).portions());
        // The lunch floor is public. Group restrictions from the legacy demo do not apply.
        scheduler = new DefaultSchedulerService(new DishQueueStrategy(), orders,
                (o,ws) -> counters.reserve(o.id(),ws,1,true), counters,
                (u,d) -> true, config.dishes(), (o,a) -> {
                    runner.start(o,a);
                    assigned.put(o.id(),a.windows().get(0));
                    due.put(o.id(),now()+LunchMenu.of(o.dishType()).seconds());
                });
    }

    long now() { return clock.now().getEpochSecond(); }
    int left(DishType d) { return stock.get(d); }
    long pauseLeft(Window w) { return reopen.getOrDefault(w,now())-now(); }
    long remaining(String id) { return Math.max(0,due.getOrDefault(id,now())-now()); }
    String window(String id) { return assigned.containsKey(id) ? (windows.indexOf(assigned.get(id))+1)+" 号窗" : "待分配"; }

    String take(DishType d) {
        if (left(d)==0) return null;
        String id = String.format("%03d",++serial);
        Order order = new Order(id,new RegularUser(id,"堂食 "+id),d,
                BigDecimal.valueOf(LunchMenu.of(d).price()),new ResourceRequirement(1,true),
                clock.now(),OrderStatus.CREATED);
        stock.put(d,left(d)-1);
        scheduler.enqueue(orders.save(order));
        return id;
    }

    boolean cancel(String id) {
        var order = orders.findById(id).orElse(null);
        if (order==null || order.status()!=OrderStatus.WAITING) return false;
        orders.save(order.transitionTo(OrderStatus.CANCELLED));
        stock.merge(order.dishType(),1,Integer::sum);
        scheduler.scheduleAvailableOrders();
        return true;
    }

    void toggle(Window w) {
        if (reopen.remove(w)==null) reopen.put(w,now()+120);
        counters.pause(w,reopen.containsKey(w));
        scheduler.scheduleAvailableOrders();
    }

    void advance(int seconds) {
        if (seconds<0) throw new IllegalArgumentException();
        long target = now()+seconds;
        while (now()<target) {
            long next = Math.min(target,Collections.min(reopen.isEmpty()?List.of(target):reopen.values()));
            runner.advance(Duration.ofSeconds(next-now()),scheduler);
            for (Window w : windows) if (reopen.getOrDefault(w,Long.MAX_VALUE)<=now()) toggle(w);
        }
    }

    List<Order> waiting(DishType d) {
        return scheduler.waitingOrders().stream().filter(o -> o.dishType()==d).toList();
    }

    // Reconstruct free times from visible work and planned re-openings only.
    long estimate(DishType d,int ahead) {
        var free = new PriorityQueue<Long>();
        for (Window w:windows) if (w.dishType()==d) {
            String id = counters.serving(w);
            free.add(Math.max(pauseLeft(w),id==null?0:remaining(id)));
        }
        long seconds = LunchMenu.of(d).seconds();
        for (int i=0;i<ahead;i++) free.add(free.remove()+seconds);
        return free.remove()+seconds;
    }

    String status(Order o) {
        return switch(o.status()) {
            case WAITING -> {
                int ahead = waiting(o.dishType()).indexOf(o);
                yield "前方 "+ahead+" 单  ·  约 "+estimate(o.dishType(),ahead)+" 秒出餐";
            }
            case IN_PROGRESS -> "制作中  ·  还需 "+remaining(o.id())+" 秒";
            case COMPLETED -> orders.picked(o.id())?"已取餐":"请到窗口取餐";
            case CANCELLED -> "已取消 · 份数已退回";
            default -> o.status().name();
        };
    }
}
