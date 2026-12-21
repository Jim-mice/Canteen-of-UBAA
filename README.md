# Canteen of UBAA

Java 17 校园食堂业务建模与离散仿真课程项目。项目使用纯 JDK，不依赖 Maven、数据库或第三方库。新版 `canteen.*` 是正式业务核心；命令行、像素可视化、自动客流和 CSV 测试共享同一套业务模型与仿真规则。

## 快速开始

在 Windows PowerShell 或 CMD 的仓库根目录运行：

```powershell
.\build.bat
.\run-demo.bat
.\test.bat
```

- `run-demo.bat`：启动像素风八窗口食堂演示台。
- `run.bat`：启动新版命令行演示。
- `run-lunchdesk.bat`：兼容启动入口，打开同一新版业务演示界面。
- `run-lunchlab.bat`：运行独立保留的历史 LunchLab 双屏调度实验；其数据不代表新版食堂业务实验结果。

需要 JDK 17 或更新版本，并确保 `java`、`javac` 位于 `PATH`。脚本使用 `javac --release 17` 编译到被 `.gitignore` 排除的 `build/`。

## 正式业务模型

- 默认八个窗口：W1–W4 为现场排队窗口，W5–W8 为点餐叫号窗口。
- 顾客由核心引擎分配唯一 ID，可持有多笔叫号订单；核心层保证同一顾客最多进入一个现场队伍。
- 窗口包含独立服务工位。现场服务和叫号订单使用各自队列；叫号餐品制作完成后等待顾客实际取餐。
- 操作通过 `canteen.application.CanteenService` 执行；时间通过 `SimulationEngine.advance(Duration)` 推进；状态通过只读 `SimulationSnapshot` 查询；事件由 `SimulationListener` 发布。
- 默认价格、库存与制作时间是教学演示参数，不是实地测量数据。

## 像素演示台

`run-demo.bat` 启动的像素场景保留了八个窗口、人物、工位和像素美术。场景数据从统一引擎快照读取，按钮将客流安排到同一引擎；工位进度、窗口队伍、待制作和待取餐状态均来自真实业务快照。右侧曲线展示食堂内顾客数及 W1–W8 的现场排队人数。

像素人物位置插值属于展示效果，不承担业务状态。原 ZIP 中自行创建 `SimulationEngine`、本地维护顾客状态和进度的 `LunchScene` 业务逻辑没有接入。`LunchDesk` 和 `LunchSession` 仍保留为兼容演示与测试适配入口。

## 测试

```powershell
.\test.bat
```

脚本编译并运行统一 `TestSuite`。当前测试组包括配置、订单与用户、资源模块、统一业务生命周期、CSV 合成客流、LunchDesk 适配及像素 UI 集成测试。以本地 `test.bat` 的实际输出为验收结果。

## 主要结构

```text
src/canteen/api/           快照、事件及监听器
src/canteen/application/   CanteenService 门面
src/canteen/domain/        顾客、订单、菜品、窗口、工位
src/canteen/simulation/    唯一 SimulationEngine
src/canteen/pixel/         像素场景和 Swing 展示适配器
src/                       命令行、兼容 Swing 与 LunchLab 入口
test/                      纯 Java 测试和统一 TestSuite
testdata/                  可复现 CSV 客流样例
docs/                      架构、接口和运行说明
```

## 历史代码边界

旧 `user/order/resource/scheduling` 包、`CanteenRuntime` / `CanteenDemoFrame` 及 `LunchLab` 作为历史课程成果保留，不参与新版食堂正式入口。旧 GPU 资源调度结果不得解释为新版食堂业务结果。

详情见 [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)、[`docs/SYSTEM_INTEGRATION.md`](docs/SYSTEM_INTEGRATION.md) 和 [`docs/VISUALIZATION_API.md`](docs/VISUALIZATION_API.md)。
