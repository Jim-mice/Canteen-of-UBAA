# 开发指南

## 环境

- JDK 17 或更新版本；源码以 `javac --release 17` 编译，也支持 JDK 25。
- Windows PowerShell、CMD 均可使用项目根目录的批处理脚本。
- 不需要 Maven、Gradle、Python 或第三方测试库。

## IDE

VS Code 或 IntelliJ IDEA 直接打开仓库根目录。项目不使用 Maven/Gradle 模型；如需设置源码根目录，将 `src/` 标记为 Sources，将 `test/` 标记为 Tests，语言级别设为 Java 17。测试类位于默认包，生产类按 `user`、`order`、`resource` 等一级模块包组织。

## 编译、测试和运行

```powershell
.\build.bat
.\test.bat
.\run.bat
.\run-demo.bat
.\run-lunchdesk.bat
.\run-lunchlab.bat
```

`build.bat` 清理并编译 `src/`；`test.bat` 重新构建、编译 `test/` 并运行 `TestSuite`；`run.bat` 构建后运行真实三模块命令行演示；`run-demo.bat` 构建后启动 Swing 多端工作台。任一脚本失败会返回非零退出码。Swing 事件与刷新都在 EDT，UI 定时刷新不会自动推进模拟时钟。

## 开发约定

- 将业务类放入现有一级模块目录，不添加新的架构层。
- 新的测试放在 `test/`，并在 `TestSuite.main()` 中登记。
- 订单是不可变记录；状态变化必须保存 `transitionTo` 返回的新对象。
- 资源预约和释放共用一个 `ResourceManager`；释放必须传回预约时返回的原始 `ResourceAllocation` 对象。
- 所有服务通过构造器注入共享 Repository、时钟和策略对象。
- 修改接口或生命周期时同步更新 `docs/INTERFACES.md`、`docs/SYSTEM_INTEGRATION.md`，并运行全部测试。
- 不提交 `build/`、`*.class`、IDE 缓存、凭证或本地临时文件。
