# Canteen of UBAA

基于纯 Java 的智能食堂点餐、FIFO 调度与仿真项目。项目以 JDK 17 为语言兼容基线，支持 JDK 25，不使用 Maven、数据库或第三方依赖。

## 快速开始

在 Windows PowerShell 或 CMD 中，从项目根目录运行：

```powershell
.\build.bat
.\run.bat
.\test.bat
.\run-demo.bat
.\run-lunchdesk.bat
.\run-lunchlab.bat
```

需要 JDK 17 或更高版本，并确保 `java`、`javac` 已加入 PATH。`run.bat` 启动原命令行演示；`run-demo.bat` 启动 Swing 多端工作台；`run-lunchdesk.bat` 启动八窗口午峰互动台；`run-lunchlab.bat` 启动双屏调度实验；`test.bat` 执行完整测试集。

## 午峰互动台与独立实验

LunchDesk 是独立的午餐取号演示，包含窗口补料、库存、取消、取餐和可控播放。它使用简化的单服务位模型和演示时长，不改变原系统的订单金额工作量规则。LunchLab 是独立的四窗口合成调度对比实验，通过场景选择、暂停窗口和播放/步进观察两种策略。两者均为模拟数据，不接入真实用户、支付或现场业务。

新增策略只在显式采用 `DishQueueStrategy` 时允许被资源阻塞的菜品队列跳过，以便其他菜品继续调度；默认策略保持原有 FIFO 行为。

## 多端演示工作台

运行 `.\run-demo.bat` 后可切换“用户端”“厨师端”“管理端”和“项目实现进度”。用户端真实调用订单服务，厨师端展示共享资源管理器中的窗口/厨师状态，管理端读取 Repository 与 FIFO 队列并手动推进同一仿真时钟。场景按钮调用真实系统服务；界面不伪造业务状态。

厨师端展示真实的窗口状态、正在制作的订单及基于仿真时钟计算的进度；当前接口没有暴露具体厨师与订单的逐单映射。金额字段代表仿真工作量，不是支付金额。重置会确认后创建全新的共享运行时实例。

## 系统能力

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

这是单进程、单线程推进的内存仿真程序。FIFO 会产生队首阻塞；仿真时间由调用者显式推进；程序重启后内存中的用户和订单不会保留。没有登录认证、支付、数据库或自动实时执行。
