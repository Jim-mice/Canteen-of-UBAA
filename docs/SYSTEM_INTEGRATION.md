# 统一业务引擎与演示入口

## 单一状态来源

`canteen.simulation.SimulationEngine` 是新版系统唯一业务状态所有者，同时实现 `CanteenService`。它持有顾客、订单、窗口、工位、库存、队列和仿真时间。CLI、像素 Swing 界面、`LunchDesk` 兼容面板、自动客流及 CSV 测试都使用该业务模型。

```text
PixelLunch / LunchDesk / CLI / CSV arrivals
              | CanteenService + scheduleArrival
              v
      SimulationEngine.advance(Duration)
          | snapshot()       | SimulationListener
          v                  v
     UI / tests          event log / metrics
```

像素 UI 在 `canteen.pixel.LunchScene` 中创建一份运行时引擎；`service` 和 `engine` 引用相同对象。重置会丢弃该运行实例并创建干净实例。图层只从快照读取业务状态，像素坐标插值只用于绘制。

## 订单与客流流程

1. `scheduleArrival` 接收单人或批量顾客计划；到达时由引擎创建顾客并发出 `CUSTOMER_ENTERED`。
2. 到达计划根据窗口类型提交叫号订单或加入现场队伍。现场顾客可以在窗口开放、到达队首且有空闲工位时开始服务。
3. 叫号订单按窗口队列使用空闲 `ServiceStation`；制作结束转入 `READY`，领取后转为 `COMPLETED`。
4. `advance(Duration)` 逐秒推进服务任务、到达和自动顾客动作，并产生业务事件。
5. UI 在推进后读取不可变 `SimulationSnapshot`，不直接写业务对象。

## 像素展示数据

八个窗口卡片、库存、营业状态、现场队列人数、叫号待制作数、工位占用和订单进度都映射到快照字段。食堂客流和 W1–W8 队列曲线由连续快照计数构成。像素顾客只保留渲染坐标，不持有订单状态、排队状态或制作时间。

## 测试和运行

```powershell
.\build.bat
.\test.bat
.\run.bat
.\run-demo.bat
```

`PixelLunchIntegrationTest` 验证 Swing 操作安排真实到达、订单经真实工位完成并由自动顾客领取，且事件和图表样本来自同一引擎。`SystemIntegrationTest`、`LunchTest`、`SyntheticTrafficTest` 验证完整生命周期、窗口并行、CSV 客流与资源回收。

## 旧成果边界

- 复用：八窗口像素场景、像素人物绘制、场景布局和鼠标/键盘控件。
- 改造：`LunchScene` 变为快照及事件适配器，批量到达改由 `scheduleArrival` 提交，时间只由 `SimulationEngine.advance` 推进。
- 弃用：原 ZIP 场景内第二套本地订单、顾客状态、队列、库存和进度逻辑。
- 保留为历史：旧 GPU 调度实验 `LunchLab` 及早期 `user/order/resource/scheduling` 模块；不属于新版食堂正式运行路径。
