package canteen.domain;

import java.util.Objects;

/** One independent service slot. Its task progress is advanced only by SimulationEngine. */
public final class ServiceStation {
    public record Task(String taskId, String customerId, String orderId, long totalSeconds, long elapsedSeconds) {
        public int progressPercent(){return (int)Math.min(100,elapsedSeconds*100/totalSeconds);}
        public long remainingSeconds(){return Math.max(0,totalSeconds-elapsedSeconds);}
    }
    private final String id; private Task task;
    public ServiceStation(String id){this.id=Objects.requireNonNull(id);}
    public String id(){return id;} public Task task(){return task;} public boolean idle(){return task==null;}
    public void start(String taskId,String customerId,String orderId,long seconds){if(!idle()||seconds<=0)throw new IllegalStateException("Station unavailable or invalid duration");task=new Task(taskId,customerId,orderId,seconds,0);}
    public boolean tick(){if(task==null)return false;long e=task.elapsedSeconds()+1;if(e>=task.totalSeconds()){task=null;return true;}task=new Task(task.taskId(),task.customerId(),task.orderId(),task.totalSeconds(),e);return false;}
}
