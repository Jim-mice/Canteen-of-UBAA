# B 模块：菜单、窗口与资源

## 已实现内容

- `CanteenConfiguration.defaults()`：保留原有 8 窗口、45 厨师的默认配置。
- `CanteenConfiguration.fromDishes(...)`：从自定义 `DishDefinition` 列表生成窗口和厨师；也可通过原有构造器传入自定义窗口。校验菜品重复、窗口/厨师 ID 重复、窗口未配置菜品、每窗容量与菜单不一致。ID 在整个食堂内唯一。
- `InMemoryWindowRepository`：按 ID、菜品类型或全部窗口查询，返回不可变配置。输入列表被复制，不承担实时状态管理。
- `InMemoryResourceManager`：实时厨师/窗口状态、同窗/跨窗原子预约和释放；支持配置初始关闭窗口、离线厨师。
- `DefaultResourceAllocator`：过滤订单菜品，调用资源管理器完成预约。按候选窗口和厨师的输入顺序选择，不额外决定订单优先级。

不依赖数据库、配置文件格式或第三方库。自定义配置目前通过 Java 对象装载。

## A、C 的组装方式

```java
var configuration = CanteenConfiguration.defaults();
WindowRepository windows = new InMemoryWindowRepository(configuration.windows());
ResourceManager resources = new InMemoryResourceManager(configuration.windows());
ResourceAllocator allocator = new DefaultResourceAllocator(resources);

// order 由 A 的订单服务创建；由 C 的调度器选择等待订单。
Optional<ResourceAllocation> result = allocator.tryAllocate(order, resources.availableWindows());
if (result.isPresent()) {
    ResourceAllocation allocation = result.get();
    // C 保存 allocation，推进并保存订单状态，开始制作。
    // 到达完成时间或取消订单时：
    resources.release(allocation);
    // C 更新订单并重试等待队列。
} else {
    // 这次没有完整可行分配，资源未改变；由 C 保持等待状态。
}
```

整个仿真共用一个 `ResourceManager` 实例，不能每单创建一个。上面的示例说明申请和释放的对应关系；实际释放应在完成或取消时发生。

## 行为约定

1. `availableWindows()` 返回所有开放窗口的不可变实时快照，即使其中没有空闲厨师。窗口可以同时承担多单，只要厨师不重复分配。旧快照可以用作候选，预约时重新检查实时状态。
2. `reserve` 只接受同菜品窗口，按 ID 解析内部真实资源；重复候选窗口去重，不信任外部厨师列表或状态。未知窗口 ID、候选菜品与实际不一致、混合菜品、空白订单 ID、非正人数抛 `IllegalArgumentException`。
3. 同窗要求必须由一个开放窗口的空闲厨师全部满足；跨窗允许组合多个同菜品开放窗口。关闭窗口、离线和工作中的厨师不参与。失败返回 `Optional.empty()`，不会留下部分占用。
4. 同一订单 ID 已持有资源时再次预约抛 `IllegalStateException`。释放后可以再次预约。并发调用通过同一把锁保证原子性。
5. **C 必须保存并传回本管理器返回的原始 `ResourceAllocation` 对象。** 它作为释放凭据；自行重建或复制的对象、其他管理器的对象、过期对象以及重复释放均不生效。旧对象不会释放同一订单 ID 后来的预约。
6. 查询/设置未知厨师或窗口状态抛 `IllegalArgumentException`；空引用抛 `NullPointerException`。配置中的初始 `WORKING` 厨师被拒绝，因为没有关联分配；工作状态只能通过预约/释放产生。
7. 具体类提供 `setWindowStatus` 和 `setChefStatus`，用于仿真或测试停用资源。窗口关闭后已有订单可完成并释放。工作中厨师不可直接设置状态，需先完成/取消并释放；离线与空闲可以互相转换。
8. `ResourceAllocation` 内含分配时快照，Repository 内含初始配置；之后查询实时状态请用 `chefStatus`、`windowStatus` 或 `availableWindows`。
9. A 负责订单参数和永久不可满足需求的业务拒绝，A 的权限策略由双方约定的位置调用；C 负责状态迁移、制作计时、保存分配对象和重试。B 的预约失败不区分永久超容量与暂时忙碌，不修改订单状态。

## 测试

### 联调测试记录（待复核）

以下为队友随交付包提供的既有测试记录，当前工作未在该历史提交上独立复现，因此标记为待复核：据称在隔离目录将 B 源码叠加到 `feature/user-order` 的 `dcc88cb` 后，A 的测试及资源测试通过，并以测试调度适配器验证订单提交、资源等待、释放重试和单窗超容量拒绝。该记录不代表当前分支的 A+B 或 A+B+C 联调已验证，也不能替代 C 的生产调度和仿真实现。

`ResourceModuleTest` 覆盖自定义配置、非法容量及重复 ID、查询快照、同窗与跨窗、失败回滚、旧快照、关闭与离线、重复/过期/伪造释放、非法输入，以及两线程争抢单名厨师。
``ResourceModuleTest` 已接入原有 `CanteenConfigurationTest.main()`，Windows 运行 `test.bat` 即会执行。覆盖自定义配置、非法容量及重复 ID、查询快照、同窗与跨窗、失败回滚、旧快照、关闭与离线、重复/过期/伪造释放、非法输入，以及两线程争抢单名厨师。

macOS / Linux 可在仓库根目录使用 JDK 17+ 执行：

```sh
mkdir -p build
find src test -name '*.java' > build/sources.txt
javac --release 17 -encoding UTF-8 -d build @build/sources.txt
java -cp build CanteenConfigurationTest
```
