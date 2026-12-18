package canteen.api;
import java.time.Instant;
public record SimulationEvent(Instant time,SimulationEventType type,String customerId,String windowId,String orderId,String stationId,String description) { }
