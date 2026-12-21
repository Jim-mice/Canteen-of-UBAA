import canteen.api.SimulationEvent;
import canteen.api.SimulationEventType;
import canteen.api.SimulationSnapshot;
import canteen.application.CanteenService;
import canteen.domain.Customer;
import canteen.domain.OrderRequest;
import canteen.simulation.SimulationEngine;

import javax.swing.*;
import java.awt.*;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Checks the LunchDesk adapter against the new business engine and its GUI refresh data. */
public final class LunchTest {
    private LunchTest() { }
    public static void run() {
        singleEngineWalkUpAndTicketJourney();
        batchTrafficUsesCoreEngine();
        swingAdapterSmokeTest();
    }

    private static void singleEngineWalkUpAndTicketJourney() {
        LunchSession session=new LunchSession();SimulationEngine engine=session.engine();CanteenService service=session.service();
        check(engine==service,"Session service and clock are the same SimulationEngine object");
        List<SimulationEvent> events=new ArrayList<>();service.addListener(events::add);
        String customer=session.createCustomer("Lunch integration");
        String ticket=session.submitTicketOrder(customer,"W5","beef-noodles",1);
        session.joinQueue(customer,"W1");
        String walkUp=session.buyAtQueueWindow(customer,"flatbread",1);
        var before=session.snapshot();
        check(window(before,"W1").stations().stream().anyMatch(station->Objects.equals(station.orderId(),walkUp)),"Queue station works in parallel");
        check(window(before,"W5").stations().stream().anyMatch(station->Objects.equals(station.orderId(),ticket)),"Ticket station works in parallel");
        session.advance(60);
        check(order(session.snapshot(),ticket).status().equals("READY"),"Noodle preparation becomes ready independently");
        check(order(session.snapshot(),walkUp).status().equals("COMPLETED"),"Walk-up purchase completes");
        session.collect(customer,ticket);session.engine().leaveCanteen(customer);
        check(order(session.snapshot(),ticket).status().equals("COMPLETED"),"Ticket pickup completes the order");
        check(customer(session.snapshot(),customer).status()==Customer.Status.LEFT,"Customer leaves after both services");
        check(events.stream().anyMatch(event->event.type()==SimulationEventType.PICKUP_COMPLETED),"UI adapter event source observes pickup");
        check(events.stream().filter(event->event.type()==SimulationEventType.SERVICE_STARTED).allMatch(event->event.stationId()!=null),"Service events identify actual stations");
        check(engine.snapshot().equals(session.snapshot()),"Session view is the engine snapshot, not a copied business store");
    }

    private static void batchTrafficUsesCoreEngine() {
        LunchSession session=new LunchSession();SimulationEngine engine=session.engine();List<SimulationEvent> events=new ArrayList<>();session.service().addListener(events::add);
        session.scheduleRush();session.advance(1000);var state=session.snapshot();
        check(state.customers().size()==18,"Batch traffic creates 18 real customers");
        check(state.orders().size()==36,"Each batch customer has one ticket and one walk-up order");
        check(state.orders().stream().allMatch(order->order.status().equals("COMPLETED")),"Batch traffic clears all orders");
        check(state.customers().stream().allMatch(c->c.status()==Customer.Status.LEFT),"Batch traffic leaves the canteen clear");
        check(state.windows().stream().flatMap(w->w.stations().stream()).allMatch(SimulationSnapshot.StationView::idle),"Batch traffic releases every station");
        check(events.stream().anyMatch(event->event.type()==SimulationEventType.CUSTOMER_ENTERED)&&events.stream().anyMatch(event->event.type()==SimulationEventType.CUSTOMER_LEFT),"Batch customer flow is visible through core events");
        check(engine.snapshot().equals(state),"Batch display data comes from the same engine snapshot");
    }

    private static void swingAdapterSmokeTest() {
        try { SwingUtilities.invokeAndWait(()->{
            LunchDesk desk=new LunchDesk();desk.setSize(1180,850);desk.rush();desk.advance(1000);layout(desk);
            JTable table=find(desk,JTable.class);check(table!=null&&table.getRowCount()==36,"Swing order table renders core snapshot orders");
            JTextArea log=find(desk,JTextArea.class);check(log!=null&&log.getText().contains("CUSTOMER_ENTERED")&&log.getText().contains("PICKUP_COMPLETED"),"Swing event log renders core events");
            var image=new java.awt.image.BufferedImage(1180,850,java.awt.image.BufferedImage.TYPE_INT_ARGB);desk.printAll(image.createGraphics());
        }); } catch(Exception failure){throw new AssertionError("Swing adapter smoke test failed",failure);}
    }
    private static void layout(Component component){if(component instanceof Container container){container.doLayout();for(Component child:container.getComponents())layout(child);}}
    private static <T> T find(Container parent,Class<T> type){for(Component component:parent.getComponents()){if(type.isInstance(component))return type.cast(component);if(component instanceof Container child){T value=find(child,type);if(value!=null)return value;}}return null;}
    private static canteen.api.SimulationSnapshot.WindowView window(canteen.api.SimulationSnapshot snapshot,String id){return snapshot.windows().stream().filter(w->w.id().equals(id)).findFirst().orElseThrow();}
    private static canteen.api.SimulationSnapshot.OrderView order(canteen.api.SimulationSnapshot snapshot,String id){return snapshot.orders().stream().filter(o->o.id().equals(id)).findFirst().orElseThrow();}
    private static canteen.api.SimulationSnapshot.CustomerView customer(canteen.api.SimulationSnapshot snapshot,String id){return snapshot.customers().stream().filter(c->c.id().equals(id)).findFirst().orElseThrow();}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
