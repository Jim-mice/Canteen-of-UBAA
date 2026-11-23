# Canteen of UBAA

基于纯 Java 的智能食堂点餐、FIFO 调度与仿真项目。项目以 JDK 17 为语言兼容基线，支持 JDK 25，不使用 Maven、数据库或第三方依赖。

## 快速开始

在 Windows PowerShell 或 CMD 中，从项目根目录运行：

```powershell
.\build.bat
.\run.bat
.\test.bat
```

需要 JDK 17 或更高版本，并确保 `java`、`javac` 已加入 PATH。`test.bat` 会运行 A、B、C 集成测试和系统端到端测试。

## 系统能力

- 用户必须登记；湖南特色菜通过用户组成员关系授权。
- 订单服务验证用户、菜品、权限及永久资源容量，再保存订单并交给 FIFO 调度器。
- 资源管理器原子分配同菜品窗口的空闲厨师；资源暂时不足时订单等待。
- 仿真器按金额/厨师数计算制作时长，完成后保存状态、释放厨师并触发等待队列重试。
- 默认资源为 8 个窗口、45 名厨师，牛肉面厨师分布为 3/3/2/2。

## 结构

```text
src/       按 user、menu、order、resource、scheduling、simulation、config 划分的 Java 包
test/      纯 Java 测试与集成测试
docs/      架构、接口、模块说明和协作文档
build/     本地生成的 class 文件，不提交
```

详见 [`docs/SYSTEM_INTEGRATION.md`](docs/SYSTEM_INTEGRATION.md)、[`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) 和 [`docs/INTERFACES.md`](docs/INTERFACES.md)。

## 当前限制

这是单进程、单线程推进的内存仿真程序。FIFO 会产生队首阻塞；仿真时间由调用者显式推进；程序重启后内存中的用户和订单不会保留。没有登录、支付、数据库或图形界面。
