import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JOptionPane;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/** Main frame coordinating the three role-oriented terminals over one CanteenRuntime. */
public final class CanteenDemoFrame extends JFrame {
    private CanteenRuntime runtime;
    private final DemoEventLog eventLog = new DemoEventLog();
    private final JTabbedPane tabs = new JTabbedPane();
    private UserTerminalPanel userPanel;
    private ChefTerminalPanel chefPanel;
    private AdminTerminalPanel adminPanel;
    private final Timer refreshTimer;

    public CanteenDemoFrame(CanteenRuntime runtime) {
        super("Canteen of UBAA — Multi-Terminal Demo");
        this.runtime = runtime;
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(1180, 760));
        setSize(1500, 960);
        setLocationRelativeTo(null);
        getContentPane().setBackground(DemoUi.BACKGROUND);
        getContentPane().setLayout(new BorderLayout(0, 0));
        getContentPane().add(buildBanner(), BorderLayout.NORTH);
        tabs.setBackground(DemoUi.PANEL);
        tabs.setForeground(DemoUi.TEXT);
        tabs.setFont(tabs.getFont().deriveFont(Font.BOLD, 14f));
        getContentPane().add(tabs, BorderLayout.CENTER);
        rebuildTerminals();
        refreshTimer = new Timer(450, event -> refreshAll());
        refreshTimer.start();
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) { refreshTimer.stop(); }
        });
    }

    private JPanel buildBanner() {
        JPanel banner = new JPanel(new BorderLayout(4, 3));
        banner.setBackground(DemoUi.BACKGROUND);
        banner.setBorder(BorderFactory.createEmptyBorder(13, 20, 10, 20));
        JLabel title = new JLabel("Canteen of UBAA — Multi-Terminal Demo");
        title.setForeground(DemoUi.TEXT);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 21f));
        JLabel subtitle = new JLabel("多角色视角下的资源调度示意系统 · 用户提出需求，厨师观察资源，管理端推进调度与仿真");
        subtitle.setForeground(DemoUi.MUTED);
        subtitle.setHorizontalAlignment(SwingConstants.LEFT);
        banner.add(title, BorderLayout.NORTH);
        banner.add(subtitle, BorderLayout.SOUTH);
        return banner;
    }

    private void rebuildTerminals() {
        tabs.removeAll();
        userPanel = new UserTerminalPanel(() -> runtime, eventLog, this::refreshAll);
        chefPanel = new ChefTerminalPanel(() -> runtime, eventLog);
        adminPanel = new AdminTerminalPanel(() -> runtime, eventLog, this::refreshAll, this::resetForDemo);
        tabs.addTab("用户端", userPanel);
        tabs.addTab("厨师端", chefPanel);
        tabs.addTab("管理端", adminPanel);
        tabs.addTab("项目实现进度", new ProjectProgressPanel());
    }

    private void refreshAll() {
        if (userPanel == null || chefPanel == null || adminPanel == null) return;
        userPanel.refresh();
        chefPanel.refresh();
        adminPanel.refresh();
    }

    private boolean resetForDemo(String reason) {
        int choice = JOptionPane.showConfirmDialog(this,
                "将创建全新的 CanteenRuntime，并清空本次演示的内存订单和资源状态。\n继续：" + reason + "？",
                "确认重置演示系统", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) return false;
        runtime = CanteenRuntime.createDefault();
        eventLog.clear();
        eventLog.append(runtime.simulationClock().now(), reason + "：已创建全新共享运行实例。");
        rebuildTerminals();
        refreshAll();
        return true;
    }
}
