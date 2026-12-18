# 可视化组接口契约（新版食堂业务）

新版业务位于 `canteen.*` 包树，与旧版演示对象隔离。可视化只依赖 `CanteenService`，通过不可变 `SimulationSnapshot` 绘制界面，通过 `SimulationListener` 接收业务事件；不得直接操作窗口队列、工位或库存。

## 初始化与调用

```java
SimulationEngine engine = SimulationEngine.createDefault(42L);
CanteenService canteen = engine;
canteen.addListener(event -> eventLog.append(event));
String customerId = canteen.createCustomer("小明");
canteen.submitTicketOrder(customerId, "window-5", List.of(new OrderRequest("beef-noodles", 1)));
canteen.advance(Duration.ofSeconds(30));
SimulationSnapshot snapshot = canteen.snapshot();
```

门面方法：创建/离开顾客，提交叫号订单，加入/退出现场队伍，在队首开始现场购买，领取叫号餐品，取消待制作订单，暂停/恢复窗口，推进仿真时间，取得快照及重置。规则错误抛出 `CanteenRuleException`；无效参数抛出 `IllegalArgumentException`。

## 快照

`SimulationSnapshot` 只包含不可变记录、标识符、数值和列表，不暴露领域对象或可写集合：仿真时间；顾客位置/状态/持有订单；每个现场窗口的 FIFO 顾客 ID；每个叫号窗口待制作订单；工位状态、当前任务、制作百分比和剩余秒数；待取订单及号码；各窗口营业状态与菜单库存。顾客可有多个待取订单。现场服务任务与叫号订单任务均明确记录所属窗口和工位。

## 事件

`SimulationEvent` 包含仿真时间、`SimulationEventType`、顾客/窗口/订单/工位 ID（不相关字段为空）和只读说明。事件覆盖顾客进出、加入/退出队伍、订单提交、服务开始、制作完成、取餐、取消、窗口暂停/恢复。监听器按仿真线程同步调用；监听异常不会回滚已经提交的业务变更，并由引擎隔离记录。

## 事件顺序与确定性

引擎按事件时间推进；相同时间先完成已有工位任务并释放工位，再处理窗口状态变更和新到达，最后按窗口队列顺序启动任务。配置、显式输入和随机种子相同，结果一致。时钟不使用 `Thread.sleep`。

## 状态模型

- 叫号单：`WAITING → IN_PROGRESS → READY → COMPLETED`；只允许 `WAITING → CANCELLED`。
- 现场单：`PLACED → IN_SERVICE → COMPLETED`。
- 工位完成制作即释放；叫号餐品进入 READY 后不占工位，顾客领取后才进入 COMPLETED。
- 现场顾客至多属于一个队列；退出再加入会排到队尾。排队顾客可另持叫号单，但须先退出队伍才能跨窗取餐。

接口以 `canteen.application.CanteenService`、`canteen.simulation.SimulationEngine` 和 `canteen.api.SimulationSnapshot` 为准。变更需同步更新本文件与 `TestSuite`。
