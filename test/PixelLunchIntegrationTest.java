package canteen.pixel;

import canteen.api.SimulationEventType;
import canteen.domain.Customer;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.time.Duration;
import java.util.Objects;

/** Regression checks that pixel controls use the same core engine and paint its snapshot. */
public final class PixelLunchIntegrationTest {
    private PixelLunchIntegrationTest() { }

    public static void run() {
        try {
            SwingUtilities.invokeAndWait(() -> {
                realArrivalCompletesThroughEngine();
                batchRushUsesTheSameEngine();
            });
        } catch (Exception failure) {
            throw new AssertionError("Pixel UI integration test failed", failure);
        }
    }

    private static void batchRushUsesTheSameEngine() {
        PixelLunch app = new PixelLunch();
        app.setSize(1440, 900);
        click(app, 100, 860);
        check(app.scene.engine == app.scene.service, "rush service and clock share one engine");
        check(app.scene.pending == 18, "rush button schedules 18 arrivals");
        app.scene.engine.advance(Duration.ofSeconds(1000));
        app.scene.update();
        check(app.scene.snap.customers().size() == 18, "rush creates 18 core customers");
        check(app.scene.snap.orders().size() == 36, "rush includes one ticket and one queue purchase per customer");
        check(app.scene.snap.orders().stream().allMatch(order -> order.status().equals("COMPLETED")), "rush orders complete through the engine");
        check(app.scene.snap.customers().stream().allMatch(customer -> customer.status() == Customer.Status.LEFT), "rush customers leave through the engine");
        check(app.scene.snap.windows().stream().flatMap(window -> window.stations().stream()).allMatch(station -> station.idle()), "rush releases all stations");
    }

    private static void realArrivalCompletesThroughEngine() {
        PixelLunch app = new PixelLunch();
        app.setSize(1440, 900);
        check(app.scene.engine == app.scene.service, "UI service is the exact engine instance");
        click(app, 260, 859); // Select a real ticket-window arrival at W5.
        check(app.scene.pending == 1, "single arrival is scheduled through the engine");
        app.scene.tick();
        check(app.scene.snap.customers().size() == 1, "scheduled customer exists in business snapshot");
        check(app.scene.snap.orders().size() == 1, "arrival submitted a real ticket order");
        String orderId = app.scene.snap.orders().get(0).id();
        check(app.scene.orders.containsKey(orderId), "display order comes from snapshot");
        check(app.scene.snap.windows().get(4).stations().stream()
                .anyMatch(station -> Objects.equals(station.orderId(), orderId)), "real W5 station owns the order");
        for (int i = 0; i < 60; i++) app.scene.tick();
        check(app.scene.orders.get(orderId).status().equals("COMPLETED"), "automatic customer collected the prepared order");
        check(app.scene.snap.customers().get(0).status() == Customer.Status.LEFT, "customer lifecycle is engine-owned");
        check(app.scene.eventLog.stream().anyMatch(line -> line.contains(SimulationEventType.PREPARATION_COMPLETED.name())), "event display uses engine notifications");
        check(app.scene.eventLog.stream().anyMatch(line -> line.contains(SimulationEventType.PICKUP_COMPLETED.name())), "pickup event is displayed");
        check(!app.scene.samples.isEmpty() && app.scene.samples.peekLast().length == 9, "chart snapshot includes customer flow and each window queue");
        app.scene.move(.1);
        app.floor.draw(new BufferedImage(1440, 900, BufferedImage.TYPE_INT_ARGB).createGraphics(),
                app.scene, 1, 4, -1, true, 1);
    }

    private static void click(PixelLunch app, int x, int y) {
        app.dispatchEvent(new MouseEvent(app, MouseEvent.MOUSE_PRESSED, 0, 0, x, y, 1, false));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
