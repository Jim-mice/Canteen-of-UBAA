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
    }
    private static void multipleTicketOrdersAndQueueIndependence() {
        var e=new SimulationEngine(canteen.config.CanteenDefaults.windows(), 1); String c=e.createCustomer("A");
        e.joinQueue(c,"W1"); String order=e.submitTicketOrder(c,"W5",List.of(new OrderRequest("beef-noodles",1)));
        e.advance(Duration.ofSeconds(60)); eq("READY",findOrder(e,order).status(),"Ticket order cooks during physical queue");
        throwsRule(()->e.collect(c,order),"queued customer must leave before collection"); e.leaveQueue(c);e.collect(c,order);
        String second=e.submitTicketOrder(c,"W5",List.of(new OrderRequest("beef-noodles",1)));
        check(!order.equals(second),"Customer can hold multiple orders");
    }
    private static void queueExclusivityAndTailRejoin() {
        var e=new SimulationEngine(canteen.config.CanteenDefaults.windows(), 2);String a=e.createCustomer("A"),b=e.createCustomer("B"),c=e.createCustomer("C");
        e.joinQueue(a,"W1");throwsRule(()->e.joinQueue(a,"W2"),"one queue per customer");e.joinQueue(b,"W1");e.leaveQueue(a);e.joinQueue(c,"W1");
        eq(List.of(b,c),queue(e,"W1"),"Rejoining appends at tail");throwsRule(()->e.leaveCanteen(b),"cannot leave while queued");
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
    private static Order findOrder(SimulationEngine e,String id){var v=e.snapshot().orders().stream().filter(o->o.id().equals(id)).findFirst().orElseThrow();return nullSafe(v);}
    private static Order nullSafe(canteen.api.SimulationSnapshot.OrderView v){return new Order(v.status());}
    private record Order(String status){}
    private static List<String> queue(SimulationEngine e,String id){return e.snapshot().windows().stream().filter(w->w.id().equals(id)).findFirst().orElseThrow().customerQueue();}
    private static int busy(SimulationEngine e,String id){return (int)e.snapshot().windows().stream().filter(w->w.id().equals(id)).findFirst().orElseThrow().stations().stream().filter(s->!s.idle()).count();}
    private static void check(boolean c,String m){if(!c)throw new AssertionError(m);}private static void eq(Object a,Object b,String m){if(!Objects.equals(a,b))throw new AssertionError(m+": expected "+a+", got "+b);}
    private static void throwsRule(Runnable r,String m){try{r.run();}catch(CanteenRuleException|IllegalStateException ok){return;}throw new AssertionError(m);}
    private static void throwsUnsupported(Runnable r,String m){try{r.run();}catch(UnsupportedOperationException ok){return;}throw new AssertionError(m);}
}
