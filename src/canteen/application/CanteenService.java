package canteen.application;
import canteen.api.*; import canteen.domain.OrderRequest; import java.time.Duration; import java.util.List;
public interface CanteenService {
 String createCustomer(String name); void leaveCanteen(String customerId);
 String submitTicketOrder(String customerId,String windowId,List<OrderRequest> items);
 void joinQueue(String customerId,String windowId); void leaveQueue(String customerId);
 String buyAtQueueWindow(String customerId,String dishId,int quantity);
 default String buyAtQueueWindow(String customerId,List<OrderRequest> items) {
  if(items==null||items.size()!=1)throw new UnsupportedOperationException("This implementation does not support multi-item walk-up orders");
  OrderRequest item=items.get(0);return buyAtQueueWindow(customerId,item.dishId(),item.quantity());
 }
 void collect(String customerId,String orderId); void cancel(String customerId,String orderId);
 void setWindowStatus(String windowId,canteen.domain.Window.Status status); void advance(Duration duration);
 SimulationSnapshot snapshot(); void addListener(SimulationListener listener); void reset(long seed);
 void scheduleArrival(canteen.domain.CustomerStrategy.Arrival arrival);
}
