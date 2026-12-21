package canteen.domain;

import java.util.LinkedHashSet;
import java.util.Set;

/** Persistent customer identity; mutable location and order links stay private to the engine. */
public final class Customer {
    public enum Status { INSIDE, IN_QUEUE, IN_SERVICE, LEFT }
    private final String id, name;
    private final Set<String> orderIds = new LinkedHashSet<>();
    private Status status = Status.INSIDE;
    private String queueWindowId, serviceWindowId;
    public Customer(String id, String name) { if(id==null||id.isBlank()||name==null||name.isBlank())throw new IllegalArgumentException();this.id=id;this.name=name; }
    public String id(){return id;} public String name(){return name;} public Status status(){return status;}
    public String queueWindowId(){return queueWindowId;} public String serviceWindowId(){return serviceWindowId;}
    public Set<String> orderIds(){return Set.copyOf(orderIds);}
    public void addOrder(String id){orderIds.add(id);} public void queueAt(String window){queueWindowId=window;status=Status.IN_QUEUE;}
    public void exitQueue(){if(queueWindowId==null)throw new IllegalStateException("Customer is not queued");queueWindowId=null;status=Status.INSIDE;}
    public void startService(String window){queueWindowId=null;serviceWindowId=window;status=Status.IN_SERVICE;}
    public void finishService(){serviceWindowId=null;status=Status.INSIDE;}
    public void leave(){if(queueWindowId!=null||serviceWindowId!=null)throw new IllegalStateException("Customer must leave queue/service first");status=Status.LEFT;}
}
