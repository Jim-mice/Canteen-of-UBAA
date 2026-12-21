# 开发指南

## 环境

- JDK 17 或更新版本；源码由 javac --release 17 编译，也支持 JDK 25。
- Windows PowerShell、CMD 均可从仓库根目录运行批处理脚本。
- 不需要 Maven、Gradle、Python 或第三方测试库。

## IDE

VS Code 或 IntelliJ IDEA 直接打开仓库根目录。项目不使用 Maven/Gradle 模型；将 src/ 标记为 Sources、test/ 标记为 Tests，语言级别设为 Java 17。当前业务核心位于 src/canteen/，Swing 兼容入口和 LunchDesk 位于 src/ 默认包。旧 config/menu/order/resource/scheduling/user/simulation 包为历史模块，不是新版业务依赖。

## 编译、测试和运行

PowerShell 命令：

    .\build.bat
    .\test.bat
    .\run.bat
    .\run-demo.bat
    .\run-realistic.bat
    .\run-lunchdesk.bat
    .\run-lunchlab.bat

- build.bat 清理并编译 src/；test.bat 重新构建、编译 test/ 并运行 14 个测试组。
- run.bat 启动新版 canteen.* 命令行演示。
- run-demo.bat 启动像素风八窗口 Swing 演示台；它使用 canteen.* 快照和业务事件。
- run-lunchdesk.bat 保留为兼容别名，启动同一像素演示入口。
- run-realistic.bat 是新版 CLI 兼容入口。
- run-lunchlab.bat 只启动独立历史调度实验，输出不属于新版业务场景。

Swing 按钮操作与播放定时器在 EDT 上串行执行。播放时 Timer 显式推进同一个 SimulationEngine，随后从 SimulationSnapshot 刷新；停止播放不会后台推进仿真。

## 开发约定

- 新版正式业务只改 canteen.*，不要把第二份库存、订单、队伍或时钟放进展示层。
- 可视化操作通过 CanteenService，状态读取 SimulationSnapshot，日志通过 SimulationListener。
- 新测试放在 test/ 并登记到 TestSuite.main()；CSV 合成客流保存在 testdata/。
- 订单转换和排队、窗口状态、库存等约束由业务引擎负责。
- 修改快照/事件和界面调用时同步更新 docs/VISUALIZATION_API.md、docs/SYSTEM_INTEGRATION.md。
- 不提交 build/、*.class、IDE 缓存或本地临时文件。
