# Visualization API

The current canteen business API lives under `canteen.*`. A visualization should call `CanteenService`, render the immutable `SimulationSnapshot`, and subscribe to `SimulationListener`. Do not mutate windows, queues, stations, stock, customers, or orders directly.

## Compile-time usage example

```java
import canteen.api.SimulationEvent;
import canteen.api.SimulationSnapshot;
import canteen.application.CanteenService;
import canteen.domain.OrderRequest;
import canteen.simulation.SimulationEngine;

import java.time.Duration;
import java.util.List;

SimulationEngine engine = SimulationEngine.createDefault(42L);
CanteenService canteen = engine;
canteen.addListener((SimulationEvent event) -> eventLog.append(event + "\n"));
String customerId = canteen.createCustomer("小明");
String orderId = canteen.submitTicketOrder(customerId, "W5",
        List.of(new OrderRequest("beef-noodles", 1)));
canteen.advance(Duration.ofSeconds(30));
SimulationSnapshot snapshot = canteen.snapshot();
```

Window IDs in the default configuration are `W1` through `W8`. `W1`-`W4` are queue windows; `W5`-`W8` are ticket windows. Time is an `Instant` from the simulation clock, initially `1970-01-01T00:00:00Z` for the default engine. `advance(Duration)` advances simulation seconds, one tick at a time; a positive fractional second is rounded up to the next whole second. It does not sleep or run in a background thread.

## Snapshot structure

`SimulationSnapshot` is an immutable record with these top-level fields:

| Field | Contents |
|---|---|
| `time` | Current simulation `Instant`. |
| `customers` | `CustomerView`: `id`, `name`, `status`, `queueWindowId`, `serviceWindowId`, `orderIds`. |
| `windows` | `WindowView`: `id`, `name`, `type` (`QUEUE`/`TICKET`), `status`, `customerQueue`, `waitingOrders`, `readyOrders`, `stations`, `menu`. |
| `orders` | `OrderView`: `id`, `customerId`, `windowId`, `pickupNumber`, `status`, `total`, `items`. |

Each `StationView` contains `id`, `idle`, `taskId`, `orderId`, `customerId`, `progressPercent` (0-100), and `remainingSeconds`. Each `DishView` contains `id`, `name`, `unitPrice` (decimal string), `stock`, and `preparationSeconds`. All nested lists are defensive immutable copies. A ready ticket order is present in the ticket window's `readyOrders`; `pickupNumber` is on its `OrderView`. Queue and ticket stations report their active task and order independently.

## Events

`SimulationEvent` fields are `time` (`Instant`), `type` (`SimulationEventType`), `customerId`, `windowId`, `orderId`, `stationId`, and `description`. IDs unrelated to an event are `null`. Event types and meanings:

| Type | Meaning |
|---|---|
| `CUSTOMER_ENTERED` / `CUSTOMER_LEFT` | Customer entered or completed the canteen visit. |
| `QUEUE_JOINED` / `QUEUE_LEFT` | Customer joined the tail or discarded their current queue position. |
| `ORDER_SUBMITTED` | Ticket order or walk-up purchase was accepted. |
| `SERVICE_STARTED` | Work started; `stationId` identifies the actual service station. |
| `PREPARATION_COMPLETED` | Station finished preparation; `stationId` is the actual station ID, not the task/order ID. Ticket orders become ready; walk-up orders complete. |
| `PICKUP_COMPLETED` | Owner collected a ready ticket order. |
| `ORDER_CANCELLED` | A waiting ticket order was cancelled and stock restored. |
| `WINDOW_PAUSED` / `WINDOW_RESUMED` | Window changed availability. |

Listeners run synchronously on the simulation thread. A listener exception does not roll back business changes and is isolated in `SimulationEngine.listenerFailures()`.

## Common operations

```java
String customer = canteen.createCustomer("小明");
String noodleOrder = canteen.submitTicketOrder(customer, "W5",
        List.of(new OrderRequest("beef-noodles", 1)));
canteen.joinQueue(customer, "W1");
// Advance while the customer remains in the physical queue; beef noodles take 60 seconds.
canteen.advance(Duration.ofSeconds(60));
// The ticket order is now ready. Leave the physical queue before crossing to collect it.
canteen.leaveQueue(customer);
canteen.collect(customer, noodleOrder);
canteen.leaveCanteen(customer);
SimulationSnapshot current = canteen.snapshot();
```

The single-dish walk-up API remains available: `buyAtQueueWindow(customerId, dishId, quantity)`. For a multi-dish walk-up purchase, `SimulationEngine` also exposes `buyAtQueueWindow(customerId, List<OrderRequest>)`; the customer must be at the head of an open queue with a free station, and each requested dish must be unique and present on that window's menu. The selected queue window must have a multi-item menu for such an order. `CanteenService` retains the legacy overload and declares the multi-item overload for callers using the facade.

## Deterministic synthetic traffic

`testdata/synthetic-traffic.csv` contains a small reproducible sample in simulation seconds. Its columns are `second,name,ticketWindowId,ticketDishId,ticketQuantity,queueWindowId,queueDishId,queueQuantity`. A caller can parse each row into the nine-argument `CustomerStrategy.Arrival` constructor and pass it to `scheduleArrival`. `test/SyntheticTrafficTest.java` demonstrates loading the fixture and verifies that the three customers complete all six orders, leave, and clear all service stations by second 240.

The engine processes same-second arrivals in insertion order and isolates per-arrival operation failures in `automaticFailures()`; failed requests do not stop later arrivals in that batch. The default automatic strategy submits a ticket order and then visits the flatbread queue, collects the ticket when eligible, and leaves after both tasks finish. It is a small deterministic-seed demonstration behavior, not a measured traffic model.
