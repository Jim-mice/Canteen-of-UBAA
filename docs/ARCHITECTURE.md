# 系统架构

项目使用纯 JDK 构建。新版业务位于 `canteen.domain`、`canteen.application`、`canteen.simulation`、`canteen.api`、`canteen.config`，旧 `user/order/resource/scheduling` 仍供历史演示使用。新版入口由 `SimulationEngine` 统一协调，不依赖按金额分配厨师的旧规则。

```mermaid
classDiagram
  Window <|-- QueueWindow
  Window <|-- TicketWindow
  Window *-- Dish
  Window *-- ServiceStation
  QueueWindow o-- Customer : FIFO queue IDs
  TicketWindow o-- Order : ticket queue and ready list
  Customer o-- Order : many orders
  Order *-- OrderItem
  OrderItem --> Dish
  SimulationEngine ..|> CanteenService
  SimulationEngine *-- Window
  SimulationEngine *-- Customer
  SimulationEngine *-- Order
  SimulationEngine ..> SimulationClock
  SimulationEngine ..> CustomerStrategy
  SimulationEngine ..> SimulationSnapshot
  SimulationEngine ..> SimulationListener
```

新版调用关系、生命周期和旧版隔离说明见 [`REALISTIC_CANTEEN.md`](REALISTIC_CANTEEN.md)。

## 模块依赖

- `user`：用户继承模型、内存用户 Repository、基于用户组的访问策略。
- `menu`、`config`：菜品定义与食堂窗口/厨师配置。
- `order`：订单实体与状态转换、内存订单 Repository、订单提交、工作量计算。
- `resource`：窗口/厨师对象、窗口 Repository、原子资源管理器和资源分配器。
- `scheduling`：FIFO 等待队列、订单状态调度及资源分配调用。
- `simulation`：共享仿真时钟、制作启动和完成处理、资源释放。

```mermaid
classDiagram
  User <|-- RegularUser
  User <|-- GroupUser
  User *-- UserGroup : memberships
  Order *-- User : submitter
  Order *-- ResourceRequirement
  Order --> DishType
  DishDefinition --> DishType
  DishDefinition o-- UserGroup : optional required group
  Window *-- Chef
  Window --> DishType : serves
  ResourceAllocation o-- Window
  ResourceAllocation o-- Chef
  DefaultOrderService ..> UserRepository
  DefaultOrderService ..> OrderRepository
  DefaultOrderService ..> WindowAccessPolicy
  DefaultOrderService ..> SchedulerService
  DefaultOrderService ..> SimulationClock
  DefaultSchedulerService ..> SchedulingStrategy
  DefaultSchedulerService ..> ResourceAllocator
  DefaultSchedulerService ..> ResourceManager
  DefaultResourceAllocator ..|> ResourceAllocator
  InMemoryResourceManager ..|> ResourceManager
  InMemoryResourceManager ..> InMemoryWindowRepository
  SimulationRunner ..> OrderRepository
  SimulationRunner ..> ResourceManager
  SimulationRunner ..> SimulationClock
  CanteenRuntime ..> CanteenConfiguration
  CanteenRuntime ..> OrderRepository
  CanteenRuntime ..> ResourceManager
  CanteenRuntime ..> ManualSimulationClock
  UserTerminalPanel ..> OrderService
  ChefTerminalPanel ..> WindowRepository
  ChefTerminalPanel ..> ResourceManager
  AdminTerminalPanel ..> SchedulerService
  AdminTerminalPanel ..> SimulationRunner
```

## 共享实例

`CanteenRuntime.createDefault()` 只创建一份 `CanteenConfiguration`、`InMemoryOrderRepository`、`InMemoryResourceManager` 和 `ManualSimulationClock`。订单服务、调度器和仿真器引用同一个订单 Repository；资源分配器、调度器和仿真器引用同一个资源管理器；订单服务和仿真器引用同一个时钟。`WindowRepository` 与 `ResourceManager` 共享同一个配置 Repository。

Swing 界面拆分为 `UserTerminalPanel`、`ChefTerminalPanel`、`AdminTerminalPanel` 和 `ProjectProgressPanel`。所有面板持有当前 Runtime 的只读访问或既有业务服务，不复制业务状态。Swing Timer 只在 EDT 刷新快照，不推进仿真时间。

## 订单时序

```mermaid
sequenceDiagram
  actor Customer as Registered User
  participant OS as DefaultOrderService
  participant UR as UserRepository
  participant OR as Shared OrderRepository
  participant SS as DefaultSchedulerService
  participant RA as DefaultResourceAllocator
  participant RM as Shared ResourceManager
  participant SR as SimulationRunner
  participant Clock as Shared ManualSimulationClock
  Customer->>OS: submit(user, dish, amount, requirement)
  OS->>UR: findById(user.id)
  OS->>OS: check dish, group access, static capacity
  OS->>OR: save(CREATED)
  OS->>SS: enqueue(saved order)
  SS->>OR: save(WAITING)
  SS->>RA: tryAllocate(order, open candidate windows)
  RA->>RM: reserve(order ID, chefs, window rule)
  RM-->>RA: original ResourceAllocation
  SS->>OR: save(ALLOCATED)
  SS->>SR: start(order, original allocation)
  SR->>OR: save(IN_PROGRESS)
  SR->>Clock: read current time and await explicit advance
  SR->>OR: save(COMPLETED)
  SR->>RM: release(the same allocation object)
  SR->>SS: scheduleAvailableOrders()
```

## FIFO 行为与限制

`FifoSchedulingStrategy` 保留入队顺序。若队首订单暂时无法分配，调度器停止本轮扫描，后续订单即使使用其他空闲资源也会等待，形成队首阻塞；这是当前明确保留的 FIFO 语义。释放资源后仿真器再次触发调度。

启动回调失败时，调度器释放原始资源分配，尝试将已分配订单转成 `CANCELLED` 并保存，然后向上抛出原异常。完成持久化失败时，仿真器尝试取消订单并释放资源；清理失败通过 suppressed exception 附在原异常上。
