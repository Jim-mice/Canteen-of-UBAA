# Swing 多端演示工作台

## 运行

在 Windows PowerShell 或 CMD 中从仓库根目录执行 `.\run-demo.bat`。脚本调用现有 `build.bat` 编译，再以 UTF-8 启动 `CanteenDemoApplication`。所有按钮动作和 Swing 刷新都在 EDT；定时器只刷新观察视图，不会自动推进仿真时间。

## 多端职责

- **用户端（`UserTerminalPanel`）**：选择已登记的普通/湖南用户，填写菜品、金额、厨师数和同窗约束；提交时调用共享 `OrderService`。我的订单从共享 `OrderRepository` 查询。拒绝原因显示真实异常，不创建伪造订单。
- **厨师端（`ChefTerminalPanel`）**：从共享 `WindowRepository` 读取 8 个窗口，通过同一个 `ResourceManager` 读取窗口和厨师实时状态。点击窗口查看厨师 ID 与状态；状态灯颜色分别表示 IDLE、WORKING、OFFLINE。
- **管理端（`AdminTerminalPanel`）**：统计共享 Repository、Scheduler 队列和 ResourceManager 快照；调用 `SimulationRunner.advance` 推进时间；提供重置和三个真实服务场景；事件日志根据真实调用结果及前后状态快照记录。
- **项目实现进度（`ProjectProgressPanel`）**：列出 A/B/C 的实际类和职责、TestSuite 登记的 9 组测试，以及尚未实现的功能。页面只说明测试组已登记，不把它显示成测试已通过。

## 共享对象与重置

`CanteenRuntime.createDefault()` 组装一套完整实例。命令行 `CanteenApplication` 和 Swing 工作台都调用该工厂。Swing 中用户端、厨师端、管理端共享同一个 Runtime。重置经用户确认后创建全新 Runtime，不在 UI 内部另建订单、用户、窗口或厨师 Repository。

## 三个演示场景

1. **FIFO 排队与资源释放**：确认重置后提交两笔黄焖鸡 100 元模拟工作量、10 名厨师、同窗订单。首单进入制作，次单等待；手动推进 10 分钟后首单完成并释放，次单由调度器启动；再推进 10 分钟完成第二单。
2. **用户组权限**：确认重置后，普通用户对湖南特色菜的提交由订单服务实际拒绝，湖南用户组成员随后提交同一菜品。
3. **同窗与跨窗**：确认重置后，牛肉面 4 人同窗请求由静态容量校验拒绝；跨窗请求通过真实资源分配器从多个窗口分配。

金额表示仿真工作量，不是支付金额。所有场景都调用正式业务服务；异常和状态来自实际实现。

## 订单级厨师任务边界

当前公共接口不提供订单与具体厨师的查询/映射。厨师端只显示窗口忙闲人数和各 Chef 的真实状态，并明确标注该限制；不会伪造“某 Chef 正在制作某订单”的映射。占用率是当前快照，不推算平均等待、剩余制作时间、P95 或吞吐量。
