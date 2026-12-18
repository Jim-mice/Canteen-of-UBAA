package canteen.api;
import canteen.domain.*;
import java.time.Instant;
import java.util.List;
public record SimulationSnapshot(Instant time,List<CustomerView> customers,List<WindowView> windows,List<OrderView> orders) {
 public SimulationSnapshot{customers=List.copyOf(customers);windows=List.copyOf(windows);orders=List.copyOf(orders);}
 public record CustomerView(String id,String name,Customer.Status status,String queueWindowId,String serviceWindowId,List<String> orderIds){public CustomerView{orderIds=List.copyOf(orderIds);}}
 public record StationView(String id,boolean idle,String taskId,String orderId,String customerId,int progressPercent,long remainingSeconds){}
 public record DishView(String id,String name,String unitPrice,int stock,long preparationSeconds){}
 public record WindowView(String id,String name,String type,Window.Status status,List<String> customerQueue,List<String> waitingOrders,List<String> readyOrders,List<StationView> stations,List<DishView> menu){public WindowView{customerQueue=List.copyOf(customerQueue);waitingOrders=List.copyOf(waitingOrders);readyOrders=List.copyOf(readyOrders);stations=List.copyOf(stations);menu=List.copyOf(menu);}}
 public record OrderView(String id,String customerId,String windowId,String pickupNumber,String status,String total,List<String> items){public OrderView{items=List.copyOf(items);}}
}
