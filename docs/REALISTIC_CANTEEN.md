# 新版校园食堂核心业务

当前正式业务位于 canteen.* 包树，由 SimulationEngine 统一持有和推进。八窗口 CLI、Swing LunchDesk、自动客流和 CSV 回归场景都使用该模型。旧 GPU 厨师资源演示与 LunchLab 不参与新版订单或数据统计。

## 领域规则

- W1-W4 为现场 FIFO 窗口，顾客加入队伍后到队首，在一个空闲 ServiceStation 上完成现场订单。
- W5-W8 为点餐叫号窗口，订单归属于顾客选择的窗口；窗口不跨区调度订单。
- 每个窗口拥有菜单、价格、库存和一个或多个独立工位。工位并行处理不同任务，不缩短单份菜品制作时间。
- 顾客独立存在，可以拥有多笔叫号单，但同时最多加入一个现场队伍。叫号制作期间可以现场排队。
- 订单制作结束进入 READY；顾客离开现场队伍/服务后确认取餐，订单才转为 COMPLETED。
- 取消仅允许对 WAITING 叫号单进行，库存由核心引擎恢复。
- 窗口暂停时不接受新业务、不启动新任务，已开始任务继续推进。窗口状态和库存检查由 SimulationEngine 执行。

## 对外界面

- CanteenService 执行业务命令。
- SimulationEngine.advance(Duration) 推进唯一时钟和工位任务。
- SimulationSnapshot 提供只读顾客、窗口、队伍、订单、工位进度和库存状态。
- SimulationListener 提供业务事件和统计输入。

LunchSession 只作为兼容适配器，不拥有订单/库存/时钟副本。LunchDesk 通过它调用同一 Engine，并从快照刷新、从事件记录日志。详细调用和字段见 docs/VISUALIZATION_API.md。

## 自动客流和运行入口

LunchDesk 的“下课 +18 人”把合成 Arrival 记录排进当前 SimulationEngine。default CustomerStrategy 可用于可复现自动到达；CSV 测试使用 scheduleArrival 进入相同的业务流程。客流比例、价格、库存和秒数都是合成教学数据，不代表实地采样。

PowerShell/CMD 从仓库根目录：

    .\build.bat
    .\test.bat
    .\run.bat
    .\run-demo.bat

run.bat 启动新版命令行示例；run-demo.bat 启动新版八窗口 Swing。run-lunchlab.bat 仅运行独立历史实验。

## 旧成果边界

LunchDesk 的八窗口展示布局、窗口状态切换、订单表、取消/取餐、播放/步进/重置和批量客流入口被保留并接入新引擎。旧 LunchSession 独立业务实现已替换为 thin adapter；旧 LunchOrders、LunchCounters、estimate 逻辑和旧 SimulationRunner 不再驱动正式交互端。

旧 CanteenRuntime / CanteenDemoFrame 及 user/order/resource/scheduling 组件作为 GPU 资源课程阶段历史代码保留，不由正式入口调用。LunchLab 继续作为独立调度对比实验，其数字不能描述新版食堂运行成效。
