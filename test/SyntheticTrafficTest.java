import canteen.domain.CustomerStrategy;
import canteen.simulation.SimulationEngine;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/** Executes the shareable testdata/synthetic-traffic.csv fixture end-to-end. */
public final class SyntheticTrafficTest {
    private SyntheticTrafficTest() { }
    public static void run() {
        try {
            SimulationEngine engine = SimulationEngine.createDefault(2026L);
            engine.setCustomerStrategy(null);
            for (String line : Files.readAllLines(Path.of("testdata", "synthetic-traffic.csv"))) {
                if (line.isBlank() || line.startsWith("#") || line.startsWith("second,")) continue;
                String[] f = line.split(",", -1);
                if (f.length != 8) throw new AssertionError("Expected 8 CSV columns: " + line);
                engine.scheduleArrival(new CustomerStrategy.Arrival(Long.parseLong(f[0]), f[1], f[2], f[3],
                        Integer.parseInt(f[4]), true, f[5], f[6], Integer.parseInt(f[7])));
            }
            engine.advance(Duration.ofSeconds(240));
            var snapshot = engine.snapshot();
            if (snapshot.customers().size() != 3 || snapshot.customers().stream().anyMatch(c -> c.status().name().equals("LEFT")) == false)
                throw new AssertionError("Synthetic customers did not all complete and leave");
            if (snapshot.customers().stream().anyMatch(c -> !c.status().name().equals("LEFT")))
                throw new AssertionError("Synthetic run did not clear every customer");
            if (snapshot.orders().size() != 6 || snapshot.orders().stream().anyMatch(o -> !o.status().equals("COMPLETED")))
                throw new AssertionError("Synthetic run did not complete all six orders");
            if (snapshot.windows().stream().flatMap(w -> w.stations().stream()).anyMatch(s -> !s.idle()))
                throw new AssertionError("Synthetic run left a station busy");
            if (!engine.automaticFailures().isEmpty()) throw new AssertionError("Synthetic run recorded failures: " + engine.automaticFailures());
            System.out.println("Synthetic traffic: 3 customers, 6 completed orders, all stations idle at 240s.");
        } catch (java.io.IOException failure) { throw new AssertionError("Could not read synthetic traffic fixture", failure); }
    }
}
