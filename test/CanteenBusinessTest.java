import canteen.api.CanteenRuleException;
import canteen.api.SimulationEventType;
import canteen.application.CanteenService;
import canteen.domain.*;
import canteen.simulation.SimulationEngine;

import java.time.Duration;
import java.util.*;

public final class CanteenBusinessTest {
    private CanteenBusinessTest() { }
    public static void run() {
        multipleTicketOrdersAndQueueIndependence();
        queueExclusivityAndTailRejoin();
        fifoStationsAndPauseResume();
        stockCancellationAndPickupRules();
        snapshotsEventsAndReproducibleArrivals();
        endToEndLunchJourney();
        seededAutomaticArrivalsRepeat();
        automaticCustomersCompleteTheirVisit();
        failedAutomaticArrivalDoesNotDropBatch();
        automaticQueueFailuresEmitQueueLeft();
        walkUpSupportsMultipleDishesAndStationEventsUseStationIds();
    }
    private static void multipleTicketOrdersAndQueueIndependence() {
        var e=new SimulationEngine(canteen.config.CanteenDefaults.windows(), 1); String c=e.createCustomer("A");
        e.joinQueue(c,"W1"); String order=e.submitTicketOrder(c,"W5",List.of(new OrderRequest("beef-noodles",1)));
        String second=e.submitTicketOrder(c,"W5",List.of(new OrderRequest("beef-noodles",1)));
        check(!order.equals(second),"Customer can hold multiple simultaneous orders");
        e.advance(Duration.ofSeconds(60)); eq("READY",findOrder(e,order).status(),"First ticket cooks during physical queue");eq("READY",findOrder(e,second).status(),"Second ticket cooks concurrently");
        throwsRule(()->e.collect(c,order),"queued customer must leave before collection"); e.leaveQueue(c);e.collect(c,order);e.collect(c,second);
    }
    private static void queueExclusivityAndTailRejoin() {
        var e=new SimulationEngine(canteen.config.CanteenDefaults.windows(), 2);String a=e.createCustomer("A"),b=e.createCustomer("B"),c=e.createCustomer("C");
        e.joinQueue(a,"W1");throwsRule(()->e.joinQueue(a,"W2"),"one queue per customer");e.joinQueue(b,"W1");e.leaveQueue(a);e.joinQueue(a,"W1");
        eq(List.of(b,a),queue(e,"W1"),"Same customer rejoining appends at tail");throwsRule(()->e.leaveCanteen(b),"cannot leave while queued");
        String bought=e.buyAtQueueWindow(b,"flatbread",1);check(bought!=null,"FIFO head starts service");eq(Customer.Status.IN_SERVICE,e.snapshot().customers().stream().filter(v->v.id().equals(b)).findFirst().orElseThrow().status(),"Head receives service");
    }
    private static void fifoStationsAndPauseResume() {
        var e=new SimulationEngine(canteen.config.CanteenDefaults.windows(), 3);String a=e.createCustomer("A"),b=e.createCustomer("B");
        String x=e.submitTicketOrder(a,"W5",List.of(new OrderRequest("beef-noodles",1)));
        String y=e.submitTicketOrder(b,"W5",List.of(new OrderRequest("beef-noodles",1)));
        eq(2,busy(e,"W5"),"Two stations work in parallel");e.advance(Duration.ofSeconds(60));eq("READY",findOrder(e,x).status(),"First finishes");eq("READY",findOrder(e,y).status(),"Second finishes concurrently");eq(0,busy(e,"W5"),"Stations released");
        var q=e.createCustomer("Q");e.joinQueue(q,"W1");e.setWindowStatus("W1",Window.Status.PAUSED);throwsRule(()->e.joinQueue(e.createCustomer("X"),"W1"),"paused window rejects arrivals");e.setWindowStatus("W1",Window.Status.OPEN);
        e.buyAtQueueWindow(q,"flatbread",1);
        check(!e.snapshot().windows().get(0).stations().get(0).idle(),"queue purchase starts at queue head");
    }
    private static void stockCancellationAndPickupRules() {
        var e=new SimulationEngine(List.of(new TicketWindow("T","面",List.of(new Dish("d","面",new java.math.BigDecimal("12.50"),Duration.ofSeconds(3),3)),1)),5);
        String a=e.createCustomer("A"),b=e.createCustomer("B");String first=e.submitTicketOrder(a,"T",List.of(new OrderRequest("d",1)));
        int stock=e.snapshot().windows().get(0).menu().get(0).stock();eq(2,stock,"Stock reserved atomically");String cancelled=e.submitTicketOrder(b,"T",List.of(new OrderRequest("d",1)));eq("WAITING",findOrder(e,cancelled).status(),"Second ticket waits");e.cancel(b,cancelled);eq(2,e.snapshot().windows().get(0).menu().get(0).stock(),"Cancellation restores stock");
        throwsRule(()->e.submitTicketOrder(b,"T",List.of(new OrderRequest("d",4))),"Out of stock rejected");
        throwsRule(()->e.collect(a,first),"Unfinished order cannot be collected");
        e.advance(Duration.ofSeconds(3));throwsRule(()->e.collect(b,first),"Other customer cannot collect");e.collect(a,first);throwsRule(()->e.collect(a,first),"No repeat pickup");
    }
    private static void snapshotsEventsAndReproducibleArrivals() {
        var e=new SimulationEngine(canteen.config.CanteenDefaults.windows(), 42);List<SimulationEventType> events=new ArrayList<>();e.addListener(ev->events.add(ev.type()));
        e.scheduleArrival(new CustomerStrategy.Arrival(1,"Seeded","W5","beef-noodles",1,true));e.advance(Duration.ofSeconds(30));
        eq(1,e.snapshot().orders().size(),"Scheduled arrival creates ticket");check(events.contains(SimulationEventType.ORDER_SUBMITTED)&&events.contains(SimulationEventType.SERVICE_STARTED),"Events emitted");
        throwsUnsupported(()->e.snapshot().windows().clear(),"Snapshot list is immutable");
    }
    private static void endToEndLunchJourney() {
        var e=new SimulationEngine(canteen.config.CanteenDefaults.windows(), 9);String c=e.createCustomer("答辩顾客");String noodles=e.submitTicketOrder(c,"W5",List.of(new OrderRequest("beef-noodles",1)));
        e.joinQueue(c,"W1");e.advance(Duration.ofSeconds(60));eq("READY",findOrder(e,noodles).status(),"Ticket prepares while customer queues");
        throwsRule(()->e.collect(c,noodles),"Must leave queue before pickup");String flatbread=e.buyAtQueueWindow(c,"flatbread",1);throwsRule(()->e.joinQueue(c,"W2"),"Cannot queue while in service");
        e.advance(Duration.ofSeconds(45));eq("COMPLETED",findOrder(e,flatbread).status(),"Walk-up purchase completes");e.collect(c,noodles);e.leaveCanteen(c);
    }
    private static void seededAutomaticArrivalsRepeat(){var a=SimulationEngine.createDefault(77);var b=SimulationEngine.createDefault(77);a.advance(Duration.ofMinutes(5));b.advance(Duration.ofMinutes(5));eq(a.snapshot(),b.snapshot(),"Same seed and elapsed time reproduce the same state");}
    private static void automaticCustomersCompleteTheirVisit(){
        var e=SimulationEngine.createDefault(1);
        e.setCustomerStrategy((from,to,random)->from==1?List.of(new CustomerStrategy.Arrival(1,"Auto","W5","beef-noodles",1,true,"W1","flatbread",1)):List.of());
        List<canteen.api.SimulationEvent> events=new ArrayList<>();e.addListener(events::add);
        e.advance(Duration.ofSeconds(120));
        eq(1,e.snapshot().customers().size(),"One automatic customer created");
        eq(Customer.Status.LEFT,e.snapshot().customers().get(0).status(),"Automatic customer completes both visits and leaves");
        check(e.snapshot().orders().stream().allMatch(o->o.status().equals("COMPLETED")),"Ticket and walk-up orders complete");
        eq(1L,events.stream().filter(v->v.type()==SimulationEventType.CUSTOMER_LEFT).count(),"Customer leaves exactly once");
        check(events.stream().anyMatch(v->v.type()==SimulationEventType.PICKUP_COMPLETED),"Automatic customer collects ticket meal");
        check(e.automaticFailures().isEmpty(),"No automatic visit failures");
        throwsRule(()->e.leaveCanteen(e.snapshot().customers().get(0).id()),"Repeated leave rejected");
        eq(1L,events.stream().filter(v->v.type()==SimulationEventType.CUSTOMER_LEFT).count(),"Rejected repeated leave emits no duplicate event");
    }
    private static void failedAutomaticArrivalDoesNotDropBatch(){
        var e=new SimulationEngine(List.of(
                new TicketWindow("W5","Paused",List.of(new Dish("d5","Dish 5",new java.math.BigDecimal("1"),Duration.ofSeconds(1),2)),1),
                new TicketWindow("W6","Sold out",List.of(new Dish("d6","Dish 6",new java.math.BigDecimal("1"),Duration.ofSeconds(1),0)),1),
                new TicketWindow("W8","Available",List.of(new Dish("d8","Dish 8",new java.math.BigDecimal("1"),Duration.ofSeconds(1),2)),1)),8);
        e.setWindowStatus("W5",Window.Status.PAUSED);
        e.scheduleArrival(new CustomerStrategy.Arrival(1,"Paused","W5","d5",1,true));
        e.scheduleArrival(new CustomerStrategy.Arrival(1,"SoldOut","W6","d6",1,true));
        e.scheduleArrival(new CustomerStrategy.Arrival(1,"Valid","W8","d8",1,true));
        e.advance(Duration.ofSeconds(3));
        eq(3,e.snapshot().customers().size(),"All arrivals in the due batch are processed");
        eq(1,e.snapshot().orders().size(),"Orders following paused and sold-out failures are retained");
        eq("COMPLETED",e.snapshot().orders().get(0).status(),"Later valid arrival still executes");
        eq(2,e.automaticFailures().size(),"Both failed requests are diagnosable");
    }
    private static void automaticQueueFailuresEmitQueueLeft(){
        var emptyQueue=new QueueWindow("Q","Sold out",List.of(new Dish("d","Dish",new java.math.BigDecimal("1"),Duration.ofSeconds(2),0)),1);
        var soldOutEngine=new SimulationEngine(List.of(emptyQueue),11);List<canteen.api.SimulationEvent> soldOutEvents=new ArrayList<>();soldOutEngine.addListener(soldOutEvents::add);
        soldOutEngine.scheduleArrival(new CustomerStrategy.Arrival(1,"Sold out customer","Q","d",1,false));soldOutEngine.advance(Duration.ofSeconds(1));
        String soldOutCustomer=soldOutEngine.snapshot().customers().get(0).id();
        check(soldOutEvents.stream().anyMatch(event->event.type()==SimulationEventType.QUEUE_LEFT&&Objects.equals(event.customerId(),soldOutCustomer)),"Sold-out automatic customer emits QUEUE_LEFT");

        var queue=new QueueWindow("Q","Closing",List.of(new Dish("d","Dish",new java.math.BigDecimal("1"),Duration.ofSeconds(10),5)),1);
        var closedEngine=new SimulationEngine(List.of(queue),12);List<canteen.api.SimulationEvent> closedEvents=new ArrayList<>();closedEngine.addListener(closedEvents::add);
        String blockingCustomer=closedEngine.createCustomer("Blocking");closedEngine.joinQueue(blockingCustomer,"Q");closedEngine.buyAtQueueWindow(blockingCustomer,"d",1);
        closedEngine.scheduleArrival(new CustomerStrategy.Arrival(1,"Waiting customer","Q","d",1,false));closedEngine.advance(Duration.ofSeconds(1));
        String waitingCustomer=closedEngine.snapshot().customers().stream().filter(customer->customer.name().equals("Waiting customer")).findFirst().orElseThrow().id();
        closedEngine.setWindowStatus("Q",Window.Status.CLOSED);closedEngine.advance(Duration.ofSeconds(1));
        check(closedEvents.stream().anyMatch(event->event.type()==SimulationEventType.QUEUE_LEFT&&Objects.equals(event.customerId(),waitingCustomer)),"Customer removed by a closed window emits QUEUE_LEFT");
        eq(canteen.domain.Customer.Status.LEFT,closedEngine.snapshot().customers().stream().filter(customer->customer.id().equals(waitingCustomer)).findFirst().orElseThrow().status(),"Closed-window customer can finish the visit cleanly");
    }
    private static void walkUpSupportsMultipleDishesAndStationEventsUseStationIds(){
        var q=new QueueWindow("Q","Queue",List.of(new Dish("a","A",new java.math.BigDecimal("2.00"),Duration.ofSeconds(2),5),new Dish("b","B",new java.math.BigDecimal("3.00"),Duration.ofSeconds(3),5)),1);
        var t=new TicketWindow("T","Ticket",List.of(new Dish("x","X",new java.math.BigDecimal("1.00"),Duration.ofSeconds(4),5)),1);
        var e=new SimulationEngine(List.of(q,t),10);List<canteen.api.SimulationEvent> events=new ArrayList<>();e.addListener(events::add);
        String c=e.createCustomer("Multi");e.joinQueue(c,"Q");String order=e.buyAtQueueWindow(c,List.of(new OrderRequest("a",1),new OrderRequest("b",2)));
        String ticketCustomer=e.createCustomer("Ticket");String ticketOrder=e.submitTicketOrder(ticketCustomer,"T",List.of(new OrderRequest("x",1)));
        eq(7,e.snapshot().windows().get(0).menu().stream().mapToInt(canteen.api.SimulationSnapshot.DishView::stock).sum(),"All multi-item stock reserved");
        String station=events.stream().filter(x->x.type()==SimulationEventType.SERVICE_STARTED).findFirst().orElseThrow().stationId();
        e.advance(Duration.ofSeconds(8));
        var completed=events.stream().filter(x->x.type()==SimulationEventType.PREPARATION_COMPLETED&&Objects.equals(x.orderId(),order)).findFirst().orElseThrow();
        eq(station,completed.stationId(),"Preparation completion reports actual station ID");
        String ticketStation=events.stream().filter(x->x.type()==SimulationEventType.SERVICE_STARTED&&Objects.equals(x.orderId(),ticketOrder)).findFirst().orElseThrow().stationId();
        var ticketCompleted=events.stream().filter(x->x.type()==SimulationEventType.PREPARATION_COMPLETED&&Objects.equals(x.orderId(),ticketOrder)).findFirst().orElseThrow();
        eq(ticketStation,ticketCompleted.stationId(),"Ticket completion reports actual station ID");
    }
    private static Order findOrder(SimulationEngine e,String id){var v=e.snapshot().orders().stream().filter(o->o.id().equals(id)).findFirst().orElseThrow();return nullSafe(v);}
    private static Order nullSafe(canteen.api.SimulationSnapshot.OrderView v){return new Order(v.status());}
    private record Order(String status){}
    private static List<String> queue(SimulationEngine e,String id){return e.snapshot().windows().stream().filter(w->w.id().equals(id)).findFirst().orElseThrow().customerQueue();}
    private static int busy(SimulationEngine e,String id){return (int)e.snapshot().windows().stream().filter(w->w.id().equals(id)).findFirst().orElseThrow().stations().stream().filter(s->!s.idle()).count();}
    private static void check(boolean c,String m){if(!c)throw new AssertionError(m);}private static void eq(Object a,Object b,String m){if(!Objects.equals(a,b))throw new AssertionError(m+": expected "+a+", got "+b);}
    private static void throwsRule(Runnable r,String m){try{r.run();}catch(CanteenRuleException|IllegalStateException ok){return;}throw new AssertionError(m);}
    private static void throwsUnsupported(Runnable r,String m){try{r.run();}catch(UnsupportedOperationException ok){return;}throw new AssertionError(m);}
}
