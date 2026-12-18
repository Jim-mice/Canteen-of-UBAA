package canteen.simulation;

import canteen.api.*;
import canteen.application.CanteenService;
import canteen.config.CanteenDefaults;
import canteen.domain.*;
import simulation.ManualSimulationClock;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** Single-thread deterministic business engine shared by command-line, UI, and tests. */
public final class SimulationEngine implements CanteenService {
    private final Map<String, Customer> customers = new LinkedHashMap<>();
    private final Map<String, Window> windows = new LinkedHashMap<>();
    private final Map<String, Order> orders = new LinkedHashMap<>();
    private final List<SimulationListener> listeners = new ArrayList<>();
    private final List<String> listenerFailures = new ArrayList<>();
    private final List<String> automaticFailures = new ArrayList<>();
    private final Map<String, AutoCustomer> automaticCustomers = new LinkedHashMap<>();
    private final NavigableMap<Long, List<CustomerStrategy.Arrival>> arrivals = new TreeMap<>();
    private ManualSimulationClock clock;
    private long seed, customerSerial, orderSerial;
    private CustomerStrategy strategy;
    private Random random;

    private static final class AutoCustomer {
        private final CustomerStrategy.Arrival plan;
        private final String queueWindowId, queueDishId;
        private final int queueQuantity;
        private String ticketOrderId;
        private String queueOrderId;
        private boolean queueDone;
        private AutoCustomer(CustomerStrategy.Arrival plan) {
            this.plan=plan;
            this.queueWindowId=plan.hasQueueVisit()?plan.queueWindowId():(!plan.ticketOrder()?plan.windowId():null);
            this.queueDishId=plan.hasQueueVisit()?plan.queueDishId():(!plan.ticketOrder()?plan.dishId():null);
            this.queueQuantity=plan.hasQueueVisit()?plan.queueQuantity():(!plan.ticketOrder()?plan.quantity():0);
            this.queueDone=queueWindowId==null;
        }
    }

    public SimulationEngine(List<Window> configuration, long seed) {
        this.seed = seed;
        this.random = new Random(seed);
        this.clock = new ManualSimulationClock(Instant.EPOCH);
        for (Window window : List.copyOf(configuration)) {
            if (windows.putIfAbsent(window.id(), window) != null) throw new IllegalArgumentException("Duplicate window: " + window.id());
        }
    }

    public static SimulationEngine createDefault(long seed) { SimulationEngine engine=new SimulationEngine(CanteenDefaults.windows(), seed);engine.setCustomerStrategy(new DefaultCustomerStrategy());return engine; }
    public void setCustomerStrategy(CustomerStrategy strategy) { this.strategy = strategy; }

    @Override public String createCustomer(String name) {
        if(name==null||name.isBlank())throw new IllegalArgumentException("Customer name is required");
        String id = "C-%05d".formatted(++customerSerial);
        customers.put(id, new Customer(id, name));
        emit(SimulationEventType.CUSTOMER_ENTERED, id, null, null, null, "Customer entered");
        return id;
    }

    @Override public void leaveCanteen(String customerId) {
        Customer customer = customer(customerId);
        if (customer.status() == Customer.Status.LEFT) throw new CanteenRuleException("Customer has already left");
        boolean outstanding = customer.orderIds().stream().map(orders::get).filter(Objects::nonNull)
                .anyMatch(o -> o.status() == Order.Status.WAITING || o.status() == Order.Status.IN_PROGRESS || o.status() == Order.Status.READY);
        if (customer.status() == Customer.Status.IN_QUEUE || customer.status() == Customer.Status.IN_SERVICE || outstanding)
            throw new CanteenRuleException("Customer has an active queue, service, or uncollected order");
        customer.leave(); emit(SimulationEventType.CUSTOMER_LEFT, customerId, null, null, null, "Customer left");
    }

    @Override public String submitTicketOrder(String customerId, String windowId, List<OrderRequest> requests) {
        Customer customer = customer(customerId);
        if (customer.status() == Customer.Status.LEFT || customer.status() == Customer.Status.IN_SERVICE)
            throw new CanteenRuleException("Customer cannot order from current location");
        Window found = window(windowId);
        if (!(found instanceof TicketWindow ticket) || ticket.status() != Window.Status.OPEN)
            throw new CanteenRuleException("Ticket window is unavailable");
        List<OrderItem> items = validateItems(ticket, requests);
        reserve(ticket, items);
        String id = nextOrderId(), pickup = ticket.nextPickup();
        Order order = new Order(id, customerId, windowId, pickup, items, clock.now(), Order.Status.WAITING);
        orders.put(id, order); customer.addOrder(id); ticket.enqueue(id);
        emit(SimulationEventType.ORDER_SUBMITTED, customerId, windowId, id, null, "Ticket " + pickup + " submitted");
        startAvailable(ticket);
        return id;
    }

    @Override public void joinQueue(String customerId, String windowId) {
        Customer customer = customer(customerId);
        if (customer.status() != Customer.Status.INSIDE) throw new CanteenRuleException("Customer must be inside and not already queued or in service");
        Window found = window(windowId);
        if (!(found instanceof QueueWindow queue) || queue.status() != Window.Status.OPEN) throw new CanteenRuleException("Queue window unavailable");
        queue.join(customerId); customer.queueAt(windowId);
        emit(SimulationEventType.QUEUE_JOINED, customerId, windowId, null, null, "Joined queue tail");
    }

    @Override public void leaveQueue(String customerId) {
        Customer customer = customer(customerId); String windowId = customer.queueWindowId();
        if (windowId == null) throw new CanteenRuleException("Customer is not queued");
        ((QueueWindow) window(windowId)).leave(customerId); customer.exitQueue();
        emit(SimulationEventType.QUEUE_LEFT, customerId, windowId, null, null, "Left queue; position discarded");
    }

    @Override public String buyAtQueueWindow(String customerId, String dishId, int quantity) {
        return buyAtQueueWindow(customerId, List.of(new OrderRequest(dishId, quantity)));
    }

    @Override public String buyAtQueueWindow(String customerId, List<OrderRequest> requests) {
        Customer customer = customer(customerId); String windowId = customer.queueWindowId();
        if (windowId == null) throw new CanteenRuleException("Customer must join a queue first");
        QueueWindow queue = (QueueWindow) window(windowId);
        if (queue.status() != Window.Status.OPEN || !Objects.equals(queue.first(), customerId)
                || queue.stations().stream().noneMatch(ServiceStation::idle))
            throw new CanteenRuleException("Only the queue head can start service at an open, available station");
        List<OrderItem> items = validateItems(queue, requests);
        reserve(queue, items); queue.removeFirst(); customer.startService(windowId);
        String id = nextOrderId(); Order order = new Order(id, customerId, windowId, "", items, clock.now(), Order.Status.PLACED);
        orders.put(id, order); customer.addOrder(id); order.transition(Order.Status.IN_SERVICE);
        ServiceStation station = queue.stations().stream().filter(ServiceStation::idle).findFirst().orElseThrow();
        station.start(id, customerId, id, duration(items));
        emit(SimulationEventType.ORDER_SUBMITTED, customerId, windowId, id, null, "Walk-up purchase submitted");
        emit(SimulationEventType.SERVICE_STARTED, customerId, windowId, id, station.id(), "Queue service started");
        return id;
    }

    @Override public void collect(String customerId, String orderId) {
        Customer customer = customer(customerId); Order order = order(orderId);
        if (customer.status() == Customer.Status.IN_QUEUE || customer.status() == Customer.Status.IN_SERVICE) throw new CanteenRuleException("Leave the current queue or service before collecting");
        if (!order.customerId().equals(customerId) || order.status() != Order.Status.READY)
            throw new CanteenRuleException("Only the owner can collect a ready order");
        order.transition(Order.Status.COMPLETED); ((TicketWindow) window(order.windowId())).collect(orderId);
        emit(SimulationEventType.PICKUP_COMPLETED, customerId, order.windowId(), orderId, null, "Pickup completed");
    }

    @Override public void cancel(String customerId, String orderId) {
        Order order = order(orderId);
        if (!order.customerId().equals(customerId) || order.status() != Order.Status.WAITING)
            throw new CanteenRuleException("Only your waiting ticket order can be cancelled");
        order.transition(Order.Status.CANCELLED); TicketWindow ticket = (TicketWindow) window(order.windowId());
        ticket.cancelWaiting(orderId); restore(ticket, order.items());
        emit(SimulationEventType.ORDER_CANCELLED, customerId, order.windowId(), orderId, null, "Cancelled; stock restored");
        startAvailable(ticket);
    }

    @Override public void setWindowStatus(String windowId, Window.Status status) {
        Window window = window(windowId); Window.Status previous = window.status(); window.setStatus(status);
        if (status == Window.Status.PAUSED) emit(SimulationEventType.WINDOW_PAUSED, null, windowId, null, null, "Paused accepting and starting work");
        if (previous == Window.Status.PAUSED && status == Window.Status.OPEN) {
            emit(SimulationEventType.WINDOW_RESUMED, null, windowId, null, null, "Window resumed"); startAvailable(window);
        }
    }

    @Override public void advance(Duration duration) {
        Objects.requireNonNull(duration);
        if (duration.isNegative()) throw new IllegalArgumentException("Simulation time cannot reverse");
        long seconds = duration.getSeconds() + (duration.getNano() == 0 ? 0 : 1);
        for (long i = 0; i < seconds; i++) {
            clock.advance(Duration.ofSeconds(1));
            for (Window window : windows.values()) for (ServiceStation station : window.stations()) {
                ServiceStation.Task completed = station.task();
                if (station.tick()) complete(window, station, completed);
            }
            if (strategy != null) try {
                for (CustomerStrategy.Arrival arrival : strategy.arrivals(clock.now().getEpochSecond(), clock.now().getEpochSecond(), random))
                    arrivals.computeIfAbsent(arrival.second(), k -> new ArrayList<>()).add(arrival);
            } catch (RuntimeException failure) { automaticFailures.add("strategy at " + clock.now() + ": " + failure); }
            processArrivals();
            for (Window window : windows.values()) startAvailable(window);
            progressAutomaticCustomers();
        }
    }

    private void processArrivals() {
        List<CustomerStrategy.Arrival> due = arrivals.remove(clock.now().getEpochSecond()); if (due == null) return;
        for (CustomerStrategy.Arrival a : due) {
            String id;
            try { id = createCustomer(a.name()); }
            catch (RuntimeException failure) { automaticFailures.add("arrival " + a.name() + " at " + clock.now() + ": " + failure); continue; }
            AutoCustomer state = new AutoCustomer(a); automaticCustomers.put(id, state);
            if (a.ticketOrder()) try { state.ticketOrderId=submitTicketOrder(id,a.windowId(),List.of(new OrderRequest(a.dishId(),a.quantity()))); }
            catch (RuntimeException failure) { automaticFailures.add("ticket " + id + " at " + clock.now() + ": " + failure); }
            if (!a.ticketOrder()) try { joinQueue(id,a.windowId()); }
            catch (RuntimeException failure) { automaticFailures.add("queue " + id + " at " + clock.now() + ": " + failure); state.queueDone=true; }
        }
    }

    private void progressAutomaticCustomers() {
        for (var entry : List.copyOf(automaticCustomers.entrySet())) {
            String customerId=entry.getKey(); AutoCustomer state=entry.getValue();
            try {
                Customer customer=customer(customerId);
                if (!state.queueDone && state.queueOrderId==null && (customer.status()==Customer.Status.INSIDE || customer.status()==Customer.Status.IN_QUEUE)) {
                    Window target=windows.get(state.queueWindowId);
                    if (target==null || target.status()==Window.Status.CLOSED) {
                        if (customer.status()==Customer.Status.IN_QUEUE) { ((QueueWindow)window(customer.queueWindowId())).leave(customerId); customer.exitQueue(); }
                        automaticFailures.add("queue " + customerId + ": window unavailable"); state.queueDone=true;
                    } else if (target instanceof QueueWindow queue && queue.status()==Window.Status.OPEN) {
                        if (customer.status()==Customer.Status.INSIDE && !queue.queue().contains(customerId)) { queue.join(customerId); customer.queueAt(queue.id()); emit(SimulationEventType.QUEUE_JOINED,customerId,queue.id(),null,null,"Automatic customer joined queue"); }
                        if (Objects.equals(queue.first(),customerId) && queue.stations().stream().anyMatch(ServiceStation::idle)) {
                            try { state.queueOrderId=buyAtQueueWindow(customerId,state.queueDishId,state.queueQuantity); }
                            catch (RuntimeException failure) { automaticFailures.add("walk-up " + customerId + ": " + failure); queue.leave(customerId); customer.exitQueue(); state.queueDone=true; }
                        }
                    }
                }
                if (customer.status()==Customer.Status.IN_SERVICE && state.queueOrderId==null)
                    state.queueOrderId=customer.orderIds().stream().filter(id->orders.get(id).status()==Order.Status.IN_SERVICE).findFirst().orElse(null);
                if (customer.status()==Customer.Status.INSIDE && state.queueOrderId!=null && orders.get(state.queueOrderId).status()==Order.Status.COMPLETED) state.queueDone=true;
                if (customer.status()==Customer.Status.INSIDE && state.ticketOrderId!=null) {
                    Order ticket=orders.get(state.ticketOrderId);
                    if (ticket!=null && ticket.status()==Order.Status.READY) collect(customerId,ticket.id());
                }
                boolean ticketActive=state.ticketOrderId!=null && orders.get(state.ticketOrderId)!=null && orders.get(state.ticketOrderId).status()!=Order.Status.COMPLETED && orders.get(state.ticketOrderId).status()!=Order.Status.CANCELLED;
                boolean queueActive=state.queueOrderId!=null && orders.get(state.queueOrderId)!=null && orders.get(state.queueOrderId).status()!=Order.Status.COMPLETED;
                if (state.queueDone && !ticketActive && !queueActive && customer.status()==Customer.Status.INSIDE) { leaveCanteen(customerId); automaticCustomers.remove(customerId); }
            } catch (RuntimeException failure) { automaticFailures.add("automatic customer " + customerId + " at " + clock.now() + ": " + failure); }
        }
    }

    private void complete(Window window, ServiceStation station, ServiceStation.Task task) {
        if (task == null) return; Order order = orders.get(task.orderId());
        if (window instanceof TicketWindow ticket) { order.transition(Order.Status.READY); ticket.markReady(order.id(), order.pickupNumber()); emit(SimulationEventType.PREPARATION_COMPLETED, order.customerId(), window.id(), order.id(), station.id(), "Ready for pickup"); }
        else { order.transition(Order.Status.COMPLETED); customer(order.customerId()).finishService(); emit(SimulationEventType.PREPARATION_COMPLETED, order.customerId(), window.id(), order.id(), station.id(), "Queue purchase completed"); }
    }

    private void startAvailable(Window window) {
        if (window.status() != Window.Status.OPEN) return;
        for (ServiceStation station : window.stations()) if (station.idle() && window instanceof TicketWindow ticket && ticket.first() != null) {
            Order order = orders.get(ticket.removeFirst()); order.transition(Order.Status.IN_PROGRESS);
            station.start(order.id(), order.customerId(), order.id(), duration(order.items()));
            emit(SimulationEventType.SERVICE_STARTED, order.customerId(), window.id(), order.id(), station.id(), "Ticket preparation started");
        }
    }

    private List<OrderItem> validateItems(Window window, List<OrderRequest> requests) {
        if (requests == null || requests.isEmpty()) throw new IllegalArgumentException("Order requires at least one item");
        Set<String> seen = new HashSet<>(); List<OrderItem> result = new ArrayList<>();
        for (OrderRequest request : requests) { if(request==null)throw new IllegalArgumentException("Order item cannot be null"); Dish dish = window.dish(request.dishId()); if (dish == null || !seen.add(dish.id())) throw new CanteenRuleException("Dish is not on this menu or is duplicated"); if (window.stock(dish.id()) < request.quantity()) throw new CanteenRuleException("Insufficient stock: " + dish.name()); result.add(new OrderItem(dish, request.quantity())); }
        return List.copyOf(result);
    }
    private static long duration(List<OrderItem> items) { return items.stream().mapToLong(i -> Math.multiplyExact(i.dish().preparationTime().toSeconds(), i.quantity())).sum(); }
    private static void reserve(Window w,List<OrderItem> items){for(OrderItem i:items)w.takeStock(i.dish().id(),i.quantity());}
    private static void restore(Window w,List<OrderItem> items){for(OrderItem i:items)w.returnStock(i.dish().id(),i.quantity());}
    private String nextOrderId(){return "O-%06d".formatted(++orderSerial);}

    @Override public SimulationSnapshot snapshot() {
        var cs=customers.values().stream().map(c->new SimulationSnapshot.CustomerView(c.id(),c.name(),c.status(),c.queueWindowId(),c.serviceWindowId(),List.copyOf(c.orderIds()))).toList();
        var os=orders.values().stream().map(o->new SimulationSnapshot.OrderView(o.id(),o.customerId(),o.windowId(),o.pickupNumber(),o.status().name(),o.total().toPlainString(),o.items().stream().map(i->i.dish().name()+" ×"+i.quantity()).toList())).toList();
        var ws=windows.values().stream().map(w->new SimulationSnapshot.WindowView(w.id(),w.name(),w instanceof QueueWindow?"QUEUE":"TICKET",w.status(),w instanceof QueueWindow q?q.queue():List.of(),w instanceof TicketWindow t?t.waiting():List.of(),w instanceof TicketWindow t?List.copyOf(t.ready()):List.of(),w.stations().stream().map(s->{var t=s.task();return new SimulationSnapshot.StationView(s.id(),s.idle(),t==null?null:t.taskId(),t==null?null:t.orderId(),t==null?null:t.customerId(),t==null?0:t.progressPercent(),t==null?0:t.remainingSeconds());}).toList(),w.menu().stream().map(d->new SimulationSnapshot.DishView(d.id(),d.name(),d.unitPrice().toPlainString(),w.stock(d.id()),d.preparationTime().toSeconds())).toList())).toList();
        return new SimulationSnapshot(clock.now(),cs,ws,os);
    }
    @Override public void addListener(SimulationListener listener){listeners.add(Objects.requireNonNull(listener));}
    public List<String> listenerFailures(){return List.copyOf(listenerFailures);}
    public List<String> automaticFailures(){return List.copyOf(automaticFailures);}
    private void emit(SimulationEventType type,String customer,String window,String order,String station,String description){SimulationEvent event=new SimulationEvent(clock.now(),type,customer,window,order,station,description);for(var listener:List.copyOf(listeners))try{listener.onEvent(event);}catch(RuntimeException failure){listenerFailures.add(failure.getClass().getSimpleName()+": "+failure.getMessage());}}
    @Override public void scheduleArrival(CustomerStrategy.Arrival arrival){Objects.requireNonNull(arrival);if(arrival.second()<=clock.now().getEpochSecond())throw new IllegalArgumentException("Arrival must be scheduled in the future");Window target=window(arrival.windowId());if(arrival.ticketOrder()&&(!(target instanceof TicketWindow)||target.dish(arrival.dishId())==null)||!arrival.ticketOrder()&&!(target instanceof QueueWindow))throw new IllegalArgumentException("Arrival does not match the target window");if(arrival.hasQueueVisit()&&(!(window(arrival.queueWindowId()) instanceof QueueWindow)||window(arrival.queueWindowId()).dish(arrival.queueDishId())==null))throw new IllegalArgumentException("Arrival queue plan does not match a queue window menu");arrivals.computeIfAbsent(arrival.second(),k->new ArrayList<>()).add(arrival);}
    @Override public void reset(long seed){List<Window> config=windows.values().stream().map(w->{List<Dish> dishes=w.menu().stream().map(d->new Dish(d.id(),d.name(),d.unitPrice(),d.preparationTime(),d.initialStock())).toList();return w instanceof QueueWindow?new QueueWindow(w.id(),w.name(),dishes,w.stations().size()):new TicketWindow(w.id(),w.name(),dishes,w.stations().size());}).toList();customers.clear();orders.clear();arrivals.clear();automaticCustomers.clear();automaticFailures.clear();listenerFailures.clear();customerSerial=0;orderSerial=0;clock=new ManualSimulationClock(Instant.EPOCH);this.seed=seed;random=new Random(seed);windows.clear();for(Window w:config)windows.put(w.id(),w);}
    private Customer customer(String id){Customer c=customers.get(id);if(c==null)throw new CanteenRuleException("Unknown customer: "+id);return c;}
    private Window window(String id){Window w=windows.get(id);if(w==null)throw new CanteenRuleException("Unknown window: "+id);return w;}
    private Order order(String id){Order o=orders.get(id);if(o==null)throw new CanteenRuleException("Unknown order: "+id);return o;}
}
