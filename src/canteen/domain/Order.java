package canteen.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** One customer's multi-item order belonging permanently to the chosen ticket window. */
public final class Order {
    public enum Status { WAITING, IN_PROGRESS, READY, COMPLETED, CANCELLED, PLACED, IN_SERVICE }
    private final String id, customerId, windowId, pickupNumber;
    private final List<OrderItem> items;
    private final Instant createdAt;
    private Status status;
    public Order(String id,String customerId,String windowId,String pickupNumber,List<OrderItem> items,Instant createdAt,Status status){
        if(id==null||id.isBlank()||customerId==null||customerId.isBlank()||windowId==null||windowId.isBlank()||pickupNumber==null||items==null||items.isEmpty()||createdAt==null||status==null)throw new IllegalArgumentException("Invalid order");
        this.id=id;this.customerId=customerId;this.windowId=windowId;this.pickupNumber=pickupNumber;this.items=List.copyOf(items);this.createdAt=createdAt;this.status=status;
    }
    public String id(){return id;} public String customerId(){return customerId;} public String windowId(){return windowId;}
    public String pickupNumber(){return pickupNumber;} public List<OrderItem> items(){return items;} public Instant createdAt(){return createdAt;} public Status status(){return status;}
    public BigDecimal total(){return items.stream().map(i->i.dish().unitPrice().multiply(BigDecimal.valueOf(i.quantity()))).reduce(BigDecimal.ZERO,BigDecimal::add);}
    public void transition(Status next){boolean ok=switch(status){case WAITING->next==Status.IN_PROGRESS||next==Status.CANCELLED;case IN_PROGRESS->next==Status.READY;case READY->next==Status.COMPLETED;case PLACED->next==Status.IN_SERVICE;case IN_SERVICE->next==Status.COMPLETED;default->false;};if(!ok)throw new IllegalStateException("Illegal order transition "+status+" -> "+next);status=next;}
}
