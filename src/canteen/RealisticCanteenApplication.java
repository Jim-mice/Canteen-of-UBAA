package canteen;

import canteen.domain.OrderRequest;
import canteen.config.CanteenDefaults;
import canteen.simulation.SimulationEngine;
import java.time.Duration;
import java.util.List;

/** Minimal reproducible example of the new campus canteen business model. */
public final class RealisticCanteenApplication {
    private RealisticCanteenApplication() { }
    public static void main(String[] args) {
        var service=new SimulationEngine(CanteenDefaults.windows(),2026L);
        service.addListener(e->System.out.printf("%s %-22s customer=%s window=%s order=%s%n",e.time(),e.type(),e.customerId(),e.windowId(),e.orderId()));
        String customer=service.createCustomer("演示顾客");
        String noodles=service.submitTicketOrder(customer,"W5",List.of(new OrderRequest("beef-noodles",1)));
        service.joinQueue(customer,"W1");
        String flatbread=service.buyAtQueueWindow(customer,"flatbread",1);
        service.advance(Duration.ofSeconds(60));
        service.collect(customer,noodles);
        service.leaveCanteen(customer);
        System.out.println("Final orders: " + service.snapshot().orders());
        System.out.println("Walk-up order: " + flatbread);
    }
}
