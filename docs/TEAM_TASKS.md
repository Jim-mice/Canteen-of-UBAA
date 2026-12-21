# 模块分工与当前交付

## 新版校园食堂核心业务（当前开发分支）

主入口为 `canteen.application.CanteenService`，实现为 `canteen.simulation.SimulationEngine`。领域对象位于 `src/canteen/domain/`；默认八窗口配置在 `canteen.config.CanteenDefaults`；只读快照与观察事件位于 `canteen.api`。可视化请只依赖门面、快照和事件，接口约定见 `docs/VISUALIZATION_API.md`。新版分支正在替换旧演示规则，旧 GUI 暂未接入新版服务。

| 模块 | 入口 | 当前实现 | 后续可扩展工作 |
|---|---|---|---|
| A：用户与权限 | `src/user/` | 用户继承模型、内存用户 Repository、通用组权限策略 | 真实身份认证、用户持久化 |
| A：订单 | `src/order/` | 内存订单 Repository、校验/提交服务、BigDecimal 工作量计算 | 外部存储、取消订单用例、服务接口强化 |
| B：菜单与资源 | `src/menu/`、`src/config/`、`src/resource/` | 自定义容量配置、窗口 Repository、同窗/跨窗原子分配、释放 | 外部配置、停业/资源维护用例 |
| C：调度 | `src/scheduling/` | FIFO 等待队列、自动分配、状态更新、启动失败清理 | 队首阻塞策略评估、持久化恢复 |
| C：仿真 | `src/simulation/` | 手动仿真时钟、制作生命周期、完成释放与重试 | 时间推进和仿真能力扩展 |
| 展示层 | `src/CanteenRuntime.java`、`src/*TerminalPanel.java` | CLI/Swing 共用 Runtime；用户、厨师、管理、进度四个视角 | 可视化扩展；保持只观察共享业务对象 |
| 集成 | `src/CanteenRuntime.java`、`test/SystemIntegrationTest.java` | 共享实例组装、端到端运行和故障测试 | 新场景和长期回归测试 |

所有模块已经通过 `integration/system-e2e` 集成。新改动应在独立分支提交，通过 PR 合并；跨模块接口调整需同步文档和端到端测试，不应另建 Repository 或 ResourceManager 实例。
