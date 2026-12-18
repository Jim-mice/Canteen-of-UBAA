import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;

/** Source-based module progress page; test presence is not presented as a passing test run. */
public final class ProjectProgressPanel extends JPanel {
    public ProjectProgressPanel() {
        setLayout(new BorderLayout(12, 12));
        setBackground(DemoUi.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        JPanel heading = new JPanel(new BorderLayout(4, 5));
        heading.setOpaque(false);
        heading.add(DemoUi.title("项目实现进度"), BorderLayout.NORTH);
        heading.add(DemoUi.muted("状态按当前源码与集成入口说明；测试是否通过需以实际运行 .\\test.bat 为准。"), BorderLayout.SOUTH);
        add(heading, BorderLayout.NORTH);

        JPanel cards = new JPanel(new GridLayout(2, 2, 12, 12));
        cards.setOpaque(false);
        cards.add(moduleCard("A · 用户与订单", DemoUi.BLUE,
                "状态：已实现、已集成",
                "核心代码：\n"
                        + "src/user/User.java\nsrc/user/RegularUser.java\nsrc/user/GroupUser.java\n"
                        + "src/user/InMemoryUserRepository.java\nsrc/user/DefaultWindowAccessPolicy.java\n"
                        + "src/order/DefaultOrderService.java\nsrc/order/DefaultWorkloadCalculator.java\n"
                        + "src/order/InMemoryOrderRepository.java",
                "功能：用户继承与用户组；权限策略；订单参数和静态容量校验；订单创建/保存/提交；BigDecimal 工作量计算。"));
        cards.add(moduleCard("B · 资源管理", DemoUi.GREEN,
                "状态：已实现、已集成",
                "核心代码：\n"
                        + "src/config/CanteenConfiguration.java\nsrc/resource/Window.java\nsrc/resource/Chef.java\n"
                        + "src/resource/InMemoryWindowRepository.java\nsrc/resource/InMemoryResourceManager.java\n"
                        + "src/resource/DefaultResourceAllocator.java",
                "功能：窗口和厨师建模；厨师/窗口状态；同窗与跨窗分配；原子预约；基于原始 ResourceAllocation 身份凭据释放；并发预约保护。"));
        cards.add(moduleCard("C · 调度与仿真", DemoUi.PURPLE,
                "状态：已实现、已集成；FIFO 基线",
                "核心代码：\n"
                        + "src/scheduling/DefaultSchedulerService.java\nsrc/scheduling/FifoSchedulingStrategy.java\n"
                        + "src/simulation/ManualSimulationClock.java\nsrc/simulation/SimulationRunner.java",
                "功能：FIFO 等待队列；资源不足等待；订单状态调度；制作时长计算；手动时间推进；完成释放与重新调度；启动/完成异常清理。"));
        cards.add(testAndRoadmapCard());
        add(cards, BorderLayout.CENTER);
    }

    private JPanel moduleCard(String title, Color accent, String state, String files, String functions) {
        JPanel card = DemoUi.panel();
        card.setLayout(new BorderLayout(7, 7));
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(accent, 1),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)));
        JLabel heading = DemoUi.title(title);
        JLabel badge = new JLabel(state);
        badge.setForeground(accent);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(heading, BorderLayout.WEST);
        head.add(badge, BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);
        JTextArea content = new JTextArea(files + "\n\n" + functions);
        styleContent(content);
        card.add(DemoUi.scrollPane(content, content.getBackground()), BorderLayout.CENTER);
        return card;
    }

    private JPanel testAndRoadmapCard() {
        JPanel card = DemoUi.panel();
        card.setLayout(new BorderLayout(7, 7));
        card.add(DemoUi.title("测试覆盖与未实现内容"), BorderLayout.NORTH);
        JTextArea content = new JTextArea(
                "TestSuite 登记的 9 个测试组（此列表不代表本次运行结果）：\n"
                        + "1. CanteenConfigurationTest\n2. OrderTest\n3. UserRepositoryTest\n"
                        + "4. WindowAccessPolicyTest\n5. OrderRepositoryTest\n6. WorkloadCalculatorTest\n"
                        + "7. OrderServiceTest\n8. ResourceModuleTest\n9. SystemIntegrationTest\n\n"
                        + "尚未实现：\n"
                        + "• 数据库持久化与登录认证\n• 支付系统\n• 自动实时执行与生产级并发执行器\n"
                        + "• SJF、优先级等其他调度策略及性能比较实验\n• 真实 GPU 资源后端\n\n"
                        + "已知限制：FIFO 队首阻塞；仿真时间由用户手动推进。");
        styleContent(content);
        card.add(DemoUi.scrollPane(content, content.getBackground()), BorderLayout.CENTER);
        return card;
    }

    private static void styleContent(JTextArea content) {
        content.setEditable(false);
        content.setLineWrap(true);
        content.setWrapStyleWord(true);
        content.setBackground(DemoUi.PANEL);
        content.setForeground(DemoUi.TEXT);
        content.setCaretColor(DemoUi.TEXT);
        content.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        content.setFont(content.getFont().deriveFont(13f));
    }
}
