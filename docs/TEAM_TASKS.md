# 小组开发任务

| 模块 | 开发入口 | 依赖接口 | 交付内容 |
|---|---|---|---|
| 用户与权限（A） | `src/user/` | `UserRepository`、`WindowAccessPolicy` | 当前分支待接入；实现用户存储及组权限判断 |
| 菜品与窗口（B） | `src/menu/`、`src/config/`、`src/resource/` | `WindowRepository` | 菜品/窗口配置校验和窗口查询已实现 |
| 订单管理（A） | `src/order/` | `OrderRepository`、`UserRepository`、`SchedulerService`、`WorkloadCalculator` | 当前分支待接入；实现订单校验/提交与测试 |
| 资源分配（B） | `src/resource/` | `ResourceAllocator`、`ResourceManager`、`WindowRepository` | 同窗/跨窗原子分配、资源占用/释放及测试已实现 |
| 调度算法（C） | `src/scheduling/` | `SchedulingStrategy`、`ResourceAllocator`、`OrderRepository` | FIFO、等待队列和调度服务已存在；待与 A/B 正式集成 |
| 仿真运行（C） | `src/simulation/` | `SimulationClock`、`ResourceManager`、`OrderRepository` | 手动时钟和运行器已存在；入口仍使用演示资源管理器 |

所有类直接放入对应模块目录，不新增 `domain`、`application`、`repository` 等中间层目录。跨组签名变化需更新接口文档，并确保 `test.bat` 通过。本阶段不要求填写组员姓名。
