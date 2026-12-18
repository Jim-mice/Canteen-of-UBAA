# Canteen of UBAA

纯 Java 校园食堂业务建模与离散仿真项目。JDK 17 兼容，可运行于 JDK 25；不使用 Maven、数据库或第三方依赖。新版真实业务位于 `canteen.*`，旧调度实验和旧 GUI 保留为历史演示，不作为新版规则来源。

## 快速开始

在 Windows PowerShell 或 CMD 中，从项目根目录运行：

```powershell
.\build.bat
.\run.bat
.\test.bat
.\run-demo.bat
.\run-lunchdesk.bat
.\run-lunchlab.bat
.\run-realistic.bat
```

JDK 17 或更高版本并将 `java`、`javac` 加入 PATH。`run-realistic.bat` 启动新版校园食堂端到端命令行示例；`run.bat` 保留旧规则历史演示；`run-demo.bat`、`run-lunchdesk.bat`、`run-lunchlab.bat` 是既有展示程序；`test.bat` 执行新旧回归测试。

当前开发分支：`feature/realistic-canteen`（基于 `integration/lunchlab`）。

## 旧版午峰互动台与独立实验

LunchDesk 是独立的午餐取号演示，包含窗口补料、库存、取消、取餐和可控播放。它使用简化的单服务位模型和演示时长，不改变原系统的订单金额工作量规则。LunchLab 是独立的四窗口合成调度对比实验，通过场景选择、暂停窗口和播放/步进观察两种策略。两者均为模拟数据，不接入真实用户、支付或现场业务。

新增策略只在显式采用 `DishQueueStrategy` 时允许被资源阻塞的菜品队列跳过，以便其他菜品继续调度；默认策略保持原有 FIFO 行为。

## 多端演示工作台

运行 `.\run-demo.bat` 后可切换“用户端”“厨师端”“管理端”和“项目实现进度”。用户端真实调用订单服务，厨师端展示共享资源管理器中的窗口/厨师状态，管理端读取 Repository 与 FIFO 队列并手动推进同一仿真时钟。场景按钮调用真实系统服务；界面不伪造业务状态。

厨师端展示真实的窗口状态、正在制作的订单及基于仿真时钟计算的进度；当前接口没有暴露具体厨师与订单的逐单映射。金额字段代表仿真工作量，不是支付金额。重置会确认后创建全新的共享运行时实例。

## 新版核心业务

- 八个可配置窗口分为现场排队和点餐叫号两类；菜单、单价、库存、耗时与服务工位数来自配置。
- 顾客可持有多笔叫号单；现场队伍 FIFO 且同一顾客至多加入一个队伍。排队时可下叫号单，但取餐前必须离队。
- 叫号订单按窗口归属，不跨窗调度；多菜品库存先整体校验再扣减。取消仅适用于待制作单并恢复库存。
- 工位按各餐品耗时顺序工作；空闲工位可并行，制作完成释放工位，叫号餐品进入待取直到顾客领取。
- 统一 `CanteenService` / `SimulationEngine` 提供业务操作、可复现仿真、只读快照和事件订阅。

调用示例和快照/事件定义见 [`docs/VISUALIZATION_API.md`](docs/VISUALIZATION_API.md)。

## 旧版系统能力（历史）

- 用户必须登记；湖南特色菜通过用户组成员关系授权。
- 订单服务验证用户、菜品、权限及永久资源容量，再保存订单并交给 FIFO 调度器。
- 资源管理器原子分配同菜品窗口的空闲厨师；资源暂时不足时订单等待。
- 仿真器按金额/厨师数计算制作时长，完成后保存状态、释放厨师并触发等待队列重试。
- 默认资源为 8 个窗口、45 名厨师，牛肉面厨师分布为 3/3/2/2。

## 结构

```text
src/       原 OOP 模块、Swing 演示端及 lunchlab.LunchLab 实验
test/      纯 Java 测试与集成测试（含午峰场景）
docs/      架构、接口、模块说明和协作文档
build/     本地生成的 class 文件，不提交
```

详见 [`docs/SYSTEM_INTEGRATION.md`](docs/SYSTEM_INTEGRATION.md)、[`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) 和 [`docs/INTERFACES.md`](docs/INTERFACES.md)。

## 当前限制

新版目前为单线程内存离散仿真；自动顾客策略仅用于演示，营业参数为合成配置而非实地测量。未实现真实支付、身份认证、持久化或 GUI 新版接入。
