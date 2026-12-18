# 核心接口与实现

> 本文件前半部分记录旧版调度演示契约。新版校园食堂由 `canteen.application.CanteenService` 统一提供业务操作，`canteen.simulation.SimulationEngine` 是纯 Java 实现；新 UI 不应调用旧 `OrderService`。详细签名、快照字段、事件类型和调用约定见 [`VISUALIZATION_API.md`](VISUALIZATION_API.md)。

新版门面：`createCustomer`、`submitTicketOrder`、`joinQueue`、`leaveQueue`、`buyAtQueueWindow`、`collect`、`cancel`、`setWindowStatus`、`advance`、`snapshot`、`addListener`、`scheduleArrival`、`reset`。业务状态冲突抛 `CanteenRuleException`，非法参数抛 `IllegalArgumentException`。窗口与订单详情通过只读 `SimulationSnapshot` 获取。

业务包名对应 `src/` 的一级目录。以下实现均为当前集成分支的可调用生产类，存储均为内存实现。

| 契约 | 方法 | 正式实现 | 约定 |
|---|---|---|---|
| `UserRepository` | `Optional<User> findById(String id)`、`User save(User user)` | `InMemoryUserRepository` | 按用户 ID 更新；拒绝空用户/空白 ID |
| `WindowAccessPolicy` | `boolean canAccess(User user, DishDefinition dish)` | `DefaultWindowAccessPolicy` | 菜品无组要求则开放，否则要求用户组成员资格 |
| `OrderService` | `Order submit(User, DishType, BigDecimal, ResourceRequirement)` | `DefaultOrderService` | 非法参数抛 `IllegalArgumentException`；身份、权限、菜品或静态容量拒绝抛 `OrderRejectedException` |
| `OrderRepository` | `Optional<Order> findById(String)`、`Order save(Order)`、`List<Order> findByStatus(OrderStatus)` | `InMemoryOrderRepository` | 保存不可变订单快照，状态查询按插入顺序返回不可变列表 |
| `WorkloadCalculator` | `BigDecimal estimatedMinutes(BigDecimal amount, int chefCount)`；订单重载 | `DefaultWorkloadCalculator` | DECIMAL128 精度，正金额/正人数 |
| `WindowRepository` | `Optional<Window> findById(String)`、`List<Window> findByDishType(DishType)`、`List<Window> findAll()` | `InMemoryWindowRepository` | 配置快照，不保存实时状态 |
| `ResourceManager` | `availableWindows()`、`reserve(...)`、`release(ResourceAllocation)`、状态查询 | `InMemoryResourceManager` | 同步原子预约；失败不部分占用；释放凭据要求同一个对象实例 |
| `ResourceAllocator` | `Optional<ResourceAllocation> tryAllocate(Order, List<Window>)` | `DefaultResourceAllocator` | 只从订单菜品候选窗口完整分配，不处理调度优先级 |
| `SchedulingStrategy` | `List<Order> orderWaitingOrders(List<Order>)` | `FifoSchedulingStrategy` | 由系统选择 FIFO；暂时资源不足时保留等待 |
| `SchedulerService` | `enqueue(Order)`、`waitingOrders()`、`scheduleAvailableOrders()` | `DefaultSchedulerService` | 订单状态写回共享 Repository；分配成功后回调仿真器 |
| `SimulationClock` | `Instant now()` | `ManualSimulationClock` | 仅显式推进时间 |

## 生命周期和异常

- 合法状态转换通过 `Order.transitionTo` 产生新订单，调用者必须保存返回对象。
- 订单提交先保存 `CREATED`，再调用 `enqueue`。调度器将其保存为 `WAITING`，资源分配后保存 `ALLOCATED`；仿真器保存 `IN_PROGRESS` 和 `COMPLETED`。
- 暂时资源不足不属于拒单，订单停留在等待队列。永久超容量在订单服务中拒绝。
- 调度器启动回调异常时释放原分配并尝试持久化 `CANCELLED`，原异常继续抛出，清理异常作为 suppressed exception。
- 仿真完成保存异常时尝试取消订单并释放原分配。`InMemoryOrderRepository` 本身不做失败注入；外部持久化实现需保持同等事务语义。
- `SimulationRunner` 保存从分配器收到的原始 `ResourceAllocation`，完成或取消时把该对象直接交给同一个 `ResourceManager.release`。

## 共享依赖约定

应用入口共享单个 `OrderRepository`、`ResourceManager` 和 `SimulationClock`。不得为订单服务、调度器、仿真器分别创建副本。所有跨模块服务使用构造器注入；`CanteenApplication` 不实现业务策略。
