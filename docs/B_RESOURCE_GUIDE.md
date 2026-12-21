# B 模块：菜品窗口与资源管理

## 正式实现

- `CanteenConfiguration.defaults()`：8 个窗口、45 名厨师，牛肉面窗口容量 3/3/2/2。
- `CanteenConfiguration.fromDishes(...)`：按菜品定义构造确定性窗口/厨师 ID；配置构造器检查菜品重复、窗口/厨师 ID 重复、未配置菜品的窗口及容量不一致。
- `InMemoryWindowRepository`：按 ID、菜品或全部窗口查询不可变配置快照。
- `InMemoryResourceManager`：维护窗口和厨师实时状态，提供同窗/跨窗原子预留与释放。
- `DefaultResourceAllocator`：仅筛选订单对应菜品并调用注入的资源管理器，不决定订单优先级或修改订单状态。

## 与调度和仿真模块协作

系统中只构造一个 `InMemoryResourceManager`，并把同一实例注入 `DefaultResourceAllocator`、`DefaultSchedulerService` 和 `SimulationRunner`。`availableWindows()` 返回当前开放窗口的实时快照；预约时仍会在资源管理器内重新检查状态和空闲厨师。

跨窗口预约允许组合多个同菜品窗口；同窗预约必须由单个窗口提供全部厨师。失败时返回空结果且不保留部分资源。FIFO 调度器负责等待和重试，资源模块不负责调度优先级。

`ResourceAllocation` 是释放凭据。调度器将分配器返回的原对象交给 `SimulationRunner`，Runner 持有并在完成时把同一个对象传给同一个 `ResourceManager.release`。复制对象、其他管理器分配对象、过期凭据和重复释放均不能释放当前预约。

## 验证

`ResourceModuleTest` 覆盖配置校验、窗口 Repository、同窗/跨窗分配、预约失败原子性、关闭窗口、离线厨师、释放凭据身份、非法请求及并发预约。`SystemIntegrationTest` 进一步覆盖 A 下单经 FIFO、资源分配和仿真完成的真实调用链。

随原始 B 交付压缩包提供的 A+B 联调结果仅作为队友测试记录；本集成分支已由当前统一测试入口实际执行 A、B、C 测试，不依赖该历史记录。
