# 系统集成说明

## 架构和对象组装

`CanteenRuntime.createDefault()` 按依赖顺序构造并复用以下实例；命令行入口和 Swing 工作台都使用它：

1. `CanteenConfiguration.defaults()` 创建菜品、窗口和厨师对象。
2. `InMemoryUserRepository`、`InMemoryOrderRepository` 和 `InMemoryWindowRepository` 创建各自的数据存取对象。
3. `InMemoryResourceManager` 以同一配置窗口初始化运行状态；`DefaultResourceAllocator` 注入同一资源管理器。
4. `DefaultWindowAccessPolicy` 与 `DefaultWorkloadCalculator` 提供权限和工作量策略。
5. `ManualSimulationClock` 是订单创建与仿真执行共用的时钟。
6. `SimulationRunner` 注入共享订单 Repository、工作量计算器、时钟和资源管理器。
7. `DefaultSchedulerService` 注入共享订单 Repository、资源分配器、资源管理器、FIFO 策略、权限策略和菜品配置；启动回调为 `runner::start`。
8. `DefaultOrderService` 注入共享用户/订单 Repository、权限策略、调度器、时钟和菜品定义。

调度器需要在订单服务之前构造；Runner 不依赖 Scheduler，因此 `runner::start` 回调不形成循环构造。

```mermaid
flowchart LR
  Config[CanteenConfiguration] --> Windows[Window and Chef configuration]
  Config --> Menu[DishDefinition list]
  Windows --> WR[InMemoryWindowRepository]
  Windows --> RM[Shared InMemoryResourceManager]
  RR[Shared InMemoryOrderRepository] --> OS[DefaultOrderService]
  RR --> SS[DefaultSchedulerService]
  RR --> SR[SimulationRunner]
  RM --> RA[DefaultResourceAllocator]
  RA --> SS
  RM --> SS
  RM --> SR
  Clock[Shared ManualSimulationClock] --> OS
  Clock --> SR
  SS -->|runner.start original allocation| SR
  OS --> SS
```

## 订单生命周期

下单者调用 `OrderService.submit(user, dishType, amount, requirement)`。A 模块验证请求、从 Repository 读取正式用户、查找菜品、检查组权限和静态容量，创建并保存 CREATED 订单后仅调用一次 `SchedulerService.enqueue`。

C 模块将订单保存为 WAITING 并按 FIFO 扫描。B 分配器仅筛选该订单菜品的候选窗口，资源管理器原子预留全部所需厨师。暂时无资源时不做部分占用，订单继续等待；释放资源后调度器会重试。

完整分配后，调度器保存 ALLOCATED 并把订单和原始 `ResourceAllocation` 交给 Runner。Runner 保存 IN_PROGRESS，记录完成时间。时间推进到期后保存 COMPLETED、将相同分配对象交给同一个资源管理器释放，再触发等待队列调度。

每次状态变更都保存 `Order.transitionTo` 返回的新订单记录。不能丢弃转换结果或重新构造资源释放凭据。

## 异常和资源清理

资源预约本身是原子的，无法满足时返回 `Optional.empty()`。永久无法满足的请求由下单服务在入队前拒绝。

如果仿真启动回调抛出运行时异常，调度器释放原始分配，尝试将订单保存为 CANCELLED，随后传播原异常。仿真完成状态保存失败时，Runner 尝试取消订单并释放资源；失败的清理动作作为 suppressed exception 附在原异常上。此策略保证不会静默吞错，并尽力避免资源遗留。生产 Repository 若改为可失败的外部存储，应实现事务或等价恢复机制。

## 调度与时间

调度策略保持严格 FIFO。队首订单缺少资源时，本轮不越过队首，可能造成其他菜品资源暂时空闲。仿真时钟不会自行运行；调用者使用 `SimulationRunner.advance(Duration, scheduler)` 显式推进，Runner 按订单完成时间处理并在释放后调度等待单。

## 运行与测试

Windows PowerShell 或 CMD 在仓库根目录运行：

```powershell
.\build.bat
.\test.bat
.\run.bat
```

`SystemIntegrationTest` 使用真实 A/B/C 实现，覆盖普通下单、湖南组权限、同窗/跨窗、排队重试、不同菜品并行、非法订单、资源恢复和仿真启动异常清理。`TestSuite` 同时运行 A 的用户/订单测试、B 的资源测试、原配置测试及完整端到端测试。

## 已知限制

- 数据只保存在进程内存中。
- 单线程手动仿真，无真实并发生产执行器。
- FIFO 存在队首阻塞。
- 用户对象在下单调用中代表其 ID；订单服务以 Repository 中登记对象做权限判断，但没有密码或登录认证。
- Swing 多端演示说明见 `docs/DEMO_WORKBENCH.md`。系统仍无 Web、支付或数据库持久化。
