import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Presentation-only journal of observed user actions and system snapshots. */
public final class DemoEventLog {
    private final List<String> entries = new ArrayList<>();

    public void append(Instant simulationTime, String message) {
        entries.add("[" + simulationTime + "] " + message);
    }

    public void clear() { entries.clear(); }

    public List<String> entries() { return List.copyOf(entries); }
}
