package canteen.domain;
import java.util.List;
import java.util.random.RandomGenerator;
/** Produces deterministic arrivals from the supplied seeded random source. */
@FunctionalInterface public interface CustomerStrategy {
    List<Arrival> arrivals(long fromSecond,long toSecond,RandomGenerator random);
    record Arrival(long second,String name,String windowId,String dishId,int quantity,boolean ticketOrder,
                   String queueWindowId,String queueDishId,int queueQuantity) {
        public Arrival(long second,String name,String windowId,String dishId,int quantity,boolean ticketOrder) {
            this(second,name,windowId,dishId,quantity,ticketOrder,null,null,0);
        }
        public Arrival {
            if(second<0||name==null||name.isBlank()||windowId==null||windowId.isBlank()||quantity<=0)
                throw new IllegalArgumentException("Invalid scheduled arrival");
            if ((queueWindowId == null) != (queueDishId == null) || (queueWindowId == null && queueQuantity != 0)
                    || (queueWindowId != null && (queueWindowId.isBlank() || queueDishId.isBlank() || queueQuantity <= 0)))
                throw new IllegalArgumentException("Invalid walk-up plan");
        }
        public boolean hasQueueVisit() { return queueWindowId != null; }
    }
}
