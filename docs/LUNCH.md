# 八窗口交互台与午峰客流

## 正式启动

运行 run-demo.bat 打开新版像素风八窗口 Swing 演示台；run-lunchdesk.bat 是兼容别名。CLI 使用 run.bat。所有脚本需要 JDK 17 或更高版本以及 PATH 中的 java、javac。演示台数据来自统一 SimulationEngine，右侧记录顾客流量及 W1-W8 排队长度。

## 界面操作

1. 填写顾客显示名并点击“进入食堂”。选择该顾客后，点击牛肉面、馄饨、黄焖鸡或砂锅按钮提交到 W5-W8 对应的叫号窗口。订单显示窗口生成的取餐号。
2. 在 W1-W4 选择现场窗口、菜品与数量，加入 FIFO 队伍。只有队首可以开始现场购买；顾客可以随时退出，重新加入时位于队尾。
3. 现场服务进行时，该顾客不接受另一现场服务，但可同时有叫号订单。叫号制作由自己的窗口工位继续推进。顾客退出现场服务/队伍后，才能领取 READY 叫号单。
4. 订单表显示订单、顾客、餐品、窗口、状态与真实工位进度。所有者可取消 WAITING 叫号单或领取 READY 餐品。取消和取餐均调用业务服务。
5. 点击窗口卡片在 OPEN 与 PAUSED 间切换。暂停不接新客、不启动新任务，已开始任务继续推进。播放每 200ms 推进 2 秒；步进推进 30 秒；重置经确认后调用引擎重置。
6. “下课 +18 人”将 18 个合成到达计划排入核心仿真，顾客会按实际窗口能力等待、制作、取餐和离场。窗口容量、售罄和队列阻塞均由引擎状态决定。

## 统一业务调用

LunchDesk 保留为旧 Swing 控件适配入口。正式 run-demo 启动 PixelLunch；其 LunchScene 只适配像素绘制，CanteenService 与 engine 引用同一个 SimulationEngine。批量到达用 scheduleArrival 安排，播放推进 SimulationEngine.advance，窗口/订单/库存/工位状态读取 SimulationSnapshot，事件日志订阅 SimulationListener。

LunchTest 验证牛肉面叫号制作与掉渣饼现场服务并行、现场单完成、叫号单领取和顾客离场，并检查 UI 表格与日志反映核心快照/事件。合成客流测试从 testdata/synthetic-traffic.csv 读取三位顾客，验证六笔订单完成、队伍清空和工位释放。

## 午峰旧代码迁移说明

- 保留八窗口卡片、菜单按钮、窗口暂停/恢复、餐票/订单表、取消、取餐、播放、步进、重置和客流批量入口。
- 原 LunchSession 的独立订单仓库、库存 Map、服务工位 Map、到期时间 Map、预测估算器和旧调度器不再参与正式运行。适配器只转发到新版引擎。
- 原批量客流比例迁移为一组预设 CustomerStrategy.Arrival 事件，通过 scheduleArrival 输入新版模型；不会复制旧业务状态。
- 旧 LunchLab 仍可通过 run-lunchlab.bat 单独打开，作为独立历史调度对比实验。它不属于新版食堂业务，不用它的结果描述新版运行效果。
