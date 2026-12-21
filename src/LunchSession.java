import canteen.api.SimulationSnapshot;
import canteen.application.CanteenService;
import canteen.domain.CustomerStrategy;
import canteen.domain.OrderRequest;
import canteen.simulation.SimulationEngine;

import java.time.Duration;
import java.util.List;

/** Thin compatibility adapter for LunchDesk; all business state belongs to one SimulationEngine. */
public final class LunchSession {
    private final SimulationEngine engine;
    private final CanteenService service;

    public LunchSession() {
        engine = new SimulationEngine(canteen.config.CanteenDefaults.windows(), 2026L);
        service = engine;
    }

    public SimulationEngine engine() { return engine; }
    public CanteenService service() { return service; }
    public SimulationSnapshot snapshot() { return engine.snapshot(); }
    public String createCustomer(String name) { return service.createCustomer(name); }
    public String submitTicketOrder(String customerId,String windowId,String dishId,int quantity) {
        return service.submitTicketOrder(customerId,windowId,List.of(new OrderRequest(dishId,quantity)));
    }
    public void joinQueue(String customerId,String windowId) { service.joinQueue(customerId,windowId); }
    public void leaveQueue(String customerId) { service.leaveQueue(customerId); }
    public String buyAtQueueWindow(String customerId,String dishId,int quantity) {
        return service.buyAtQueueWindow(customerId,dishId,quantity);
    }
    public void cancel(String customerId,String orderId) { service.cancel(customerId,orderId); }
    public void collect(String customerId,String orderId) { service.collect(customerId,orderId); }
    public void toggleWindow(String windowId) {
        SimulationSnapshot.WindowView window=snapshot().windows().stream().filter(w->w.id().equals(windowId)).findFirst().orElseThrow();
        service.setWindowStatus(windowId,window.status()==canteen.domain.Window.Status.OPEN
                ?canteen.domain.Window.Status.PAUSED:canteen.domain.Window.Status.OPEN);
    }
    public void advance(int seconds) {
        if(seconds<0)throw new IllegalArgumentException("Cannot reverse simulation time");
        engine.advance(Duration.ofSeconds(seconds));
    }
    public void reset(long seed) { engine.reset(seed); }

    /** Schedules a synthetic after-class rush into the shared engine as deterministic arrivals. */
    public void scheduleRush() {
        long first=snapshot().time().getEpochSecond()+1;
        String[][] tickets={
                {"W5","beef-noodles"},{"W5","beef-noodles"},{"W5","beef-noodles"},{"W5","beef-noodles"},
                {"W5","beef-noodles"},{"W5","beef-noodles"},{"W5","beef-noodles"},{"W5","beef-noodles"},{"W5","beef-noodles"},
                {"W6","wonton"},{"W6","wonton"},{"W6","wonton"},{"W6","wonton"},
                {"W7","yellow-chicken"},{"W7","yellow-chicken"},{"W7","yellow-chicken"},
                {"W8","claypot"},{"W8","claypot"}};
        for(int i=0;i<tickets.length;i++) {
            String[] ticket=tickets[i];
            engine.scheduleArrival(new CustomerStrategy.Arrival(first+i,"午峰顾客-"+(i+1),ticket[0],ticket[1],1,true,
                    "W1","flatbread",1));
        }
    }
}
