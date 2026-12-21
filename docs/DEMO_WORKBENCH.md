# PixelLunch Visualization Workbench

Launch the unified Swing demo with `run-demo.bat` from the repository root. `CanteenDemoApplication` opens `canteen.pixel.PixelLunch`; its pixel scene is a presentation adapter over one `canteen.simulation.SimulationEngine`.

## Business data and controls

- Single-customer and rush-arrival controls schedule `CustomerStrategy.Arrival` through the core engine.
- Play and step controls advance the same engine through `SimulationEngine.advance(Duration)`.
- Windows, orders, inventory, queue membership, station progress and customer status come from immutable `SimulationSnapshot` data.
- The event notice is driven by `SimulationListener` callbacks.
- The right-hand chart records the number of customers inside and queue lengths for W1–W8 from successive snapshots.
- Pixel coordinates are interpolation state used only to animate drawing. They do not change business lifecycle state.

The ZIP's original `LunchScene` held a separate business state and created its own engine. That logic was discarded. The integration reuses its floor artwork, sprites, pixel scene, layout and controls.

## Verification

`PixelLunchIntegrationTest` runs on the Swing EDT, triggers a UI arrival, and checks that the customer, ticket, station, completion, pickup events and chart sample all come from the one engine. `SystemIntegrationTest`, `LunchTest` and `SyntheticTrafficTest` cover the complete lifecycle and batch traffic through the same business model.
