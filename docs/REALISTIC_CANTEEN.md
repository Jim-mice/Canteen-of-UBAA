# 新版校园食堂核心业务

本分支的 `canteen.*` 是新版唯一业务入口。旧版 `user/order/resource/scheduling`、LunchDesk 和 LunchLab 仍保留作为课程阶段演示，但其籍贯权限、顾客指定厨师数、金额工时和跨窗厨师调度均不进入新版业务。

## 领域边界

- `QueueWindow` 接受现场顾客 FIFO 队伍；顾客到队首后调用 `buyAtQueueWindow`，占用一个空闲工位完成该次购买。
- `TicketWindow` 接受归属该窗口的多菜品订单；每个菜品库存独立，提交前整单校验，待制作队列 FIFO。无跨窗调度。
- `ServiceStation` 是可并行服务单元，每个工位一次处理一份任务。工时为订单项菜品工时乘数量之和；两工位并行两份订单，不缩短单份工时。
- 菜单、价格、初始库存、工时、窗口类型和工位数在 `CanteenDefaults` 配置；也可用 `SimulationEngine(List<Window>, seed)` 注入自定义窗口。
- 顾客与订单多对多业务方向为一个顾客持有多个订单；现场队列只保存顾客 ID，叫号队列只保存订单 ID。

## 时间与事件

`SimulationEngine.advance(Duration)` 按仿真秒推进，非整秒时向上补足一秒。每秒先完成到期工位任务，再接收该秒预定客流，最后启动开放窗口内可开始的叫号订单。窗口暂停期间拒绝新到达和新任务，现有工位继续计时；恢复时立即尝试启动等待单。核心过程不休眠、不建后台线程。

`DefaultCustomerStrategy` 每个仿真分钟按注入随机种子选一个叫号窗口生成一位自动顾客。测试可以通过 `scheduleArrival` 提交显式到达数据；关闭自动策略可直接构造引擎或调用 `setCustomerStrategy(null)`。重置重新创建窗口、清空顾客订单和到达计划，并重设随机种子。

事件按业务状态变更同步发出。监听器异常被隔离并汇总在 `SimulationEngine.listenerFailures()`，不会回滚已完成的业务操作。

## 已知边界

- 现场订单在顾客到队首并开始服务时创建，现场购买和付款以模拟订单表示，不接支付渠道。
- 领取已制作叫号单前必须退出任何现场队伍或现场服务；完成后才允许顾客离开食堂。
- 暂停/恢复由调用者在当前仿真时刻操作；本版没有未来窗口状态变更日程。
- 每次推进按秒循环，适合课程规模演示；尚未做大规模性能优化。
- 默认价格、库存和秒数均为教学模拟参数，不代表实地采样数据。
- 现有 Swing 端仍展示旧版运行时；新版 UI 应以 `CanteenService`、`SimulationSnapshot` 和 `SimulationListener` 接入，接口示例见 `VISUALIZATION_API.md`。

## 启动

```powershell
.\build.bat
.\test.bat
.\run-realistic.bat
```
