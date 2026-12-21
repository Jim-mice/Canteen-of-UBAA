# 架构说明

## 正式业务模型

新版 `canteen.*` 是正式业务核心。`SimulationEngine` 实现 `CanteenService`，集中持有顾客、订单、窗口、库存、现场队列、叫号队列、工位和仿真时钟。UI、命令行、自动客流和测试通过服务接口操作，并通过只读快照及事件观察结果。

```mermaid
classDiagram
  Window <|-- QueueWindow
  Window <|-- TicketWindow
  Window *-- Dish
  Window *-- ServiceStation
  QueueWindow o-- Customer : FIFO queue
  TicketWindow o-- Order : waiting and ready IDs
  Customer o-- Order : multiple orders
  Order *-- OrderItem
  OrderItem --> Dish
  SimulationEngine ..|> CanteenService
  SimulationEngine *-- Window
  SimulationEngine *-- Customer
  SimulationEngine *-- Order
  SimulationEngine ..> CustomerStrategy
  SimulationEngine ..> SimulationSnapshot
  SimulationEngine ..> SimulationListener
  PixelLunch --> LunchScene : presentation
  LunchScene --> SimulationEngine : one shared instance
  LunchScene --> SimulationSnapshot : read only
  LunchScene --> SimulationListener : events
```

## 责任边界

- `CanteenService` 提供顾客、订单、排队、取餐、取消和窗口营业操作。
- `SimulationEngine` 校验业务规则、推进仿真、处理到达、工位任务、完成与事件发布。
- `SimulationSnapshot` 是不可变的观察数据，含顾客位置状态、每窗队列和订单 ID、工位进度、库存与订单。
- `SimulationListener` 发布带仿真时间及顾客/窗口/订单/工位标识的业务事件。
- `CustomerStrategy` 生成可复现的自动到达；手动场景与 CSV 也可调用相同 `scheduleArrival` 入口。
- `canteen.pixel.LunchScene` 转换快照为像素角色位置，坐标平滑不影响核心状态。

## 关键规则

W1–W4 为现场 FIFO 窗口，W5–W8 为叫号窗口。顾客拥有独立身份并可持有多笔叫号订单；业务引擎保证最多进入一个现场队伍。顾客在现场服务时不能转去领取餐品。窗口有多个独立工位时可以并行处理不同任务，单份任务的制作时间不会因工位数量缩短。叫号订单制作完成后不再占用工位，只有顾客领取后才完成。

## UI 与引擎共享

`CanteenDemoApplication` 启动像素 Swing 界面。像素场景仅建立一份 `SimulationEngine`，将同一对象同时作为 `CanteenService` 使用。单人和批量客流由 `scheduleArrival` 安排；仿真控制调用 `advance(Duration)`；订单、队列、库存、顾客状态、窗口状态、工位进度和曲线样本均由引擎快照或监听事件提供。

```mermaid
sequenceDiagram
  actor UI as PixelLunch
  participant Scene as LunchScene adapter
  participant Engine as SimulationEngine / CanteenService
  participant Snapshot as SimulationSnapshot
  UI->>Scene: single or batch arrival command
  Scene->>Engine: scheduleArrival(...)
  UI->>Scene: play or step
  Scene->>Engine: advance(Duration)
  Engine-->>Scene: SimulationListener events
  Scene->>Engine: snapshot()
  Engine-->>Scene: immutable state
  Scene-->>UI: render state and queue/customer history
```

## 历史成果

旧版 GPU 资源调度、`LunchLab` 双屏实验、旧 `CanteenRuntime` / `CanteenDemoFrame` 及早期模块保留为历史课程成果。它们不由新版演示入口组装；其调度结果不能被描述为新版食堂业务实验结果。
