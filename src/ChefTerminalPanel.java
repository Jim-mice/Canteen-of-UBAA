import resource.Chef;
import resource.ChefStatus;
import resource.ResourceManager;
import resource.Window;
import resource.WindowStatus;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Chef-facing terminal: real window and chef availability without invented order-to-chef links. */
public final class ChefTerminalPanel extends JPanel {
    private final Supplier<CanteenRuntime> runtimeSupplier;
    private final DemoEventLog eventLog;
    private final JPanel windowGrid = new JPanel(new GridLayout(0, 2, 10, 10));
    private final JPanel details = DemoUi.panel();
    private final JLabel detailsTitle = DemoUi.title("窗口详情");
    private final JLabel taskStatus = DemoUi.muted("");
    private final JLabel staffCounts = DemoUi.muted("");
    private final Map<String, WindowCard> cards = new LinkedHashMap<>();
    private final Map<String, ChefStatus> lastChefStatuses = new LinkedHashMap<>();
    private final Map<String, WindowStatus> lastWindowStatuses = new LinkedHashMap<>();
    private String selectedWindowId;
    private String renderedDetailsKey;

    public ChefTerminalPanel(Supplier<CanteenRuntime> runtimeSupplier, DemoEventLog eventLog) {
        this.runtimeSupplier = runtimeSupplier;
        this.eventLog = eventLog;
        setLayout(new BorderLayout(12, 12));
        setBackground(DemoUi.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        buildWindowCards();
        add(buildHeader(), BorderLayout.NORTH);
        add(buildWindowArea(), BorderLayout.CENTER);
        details.setLayout(new BorderLayout(8, 12));
        details.setPreferredSize(new Dimension(300, 500));
        add(details, BorderLayout.EAST);
        refresh();
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(5, 5));
        header.setOpaque(false);
        header.add(DemoUi.title("厨师端 · 生产现场"), BorderLayout.NORTH);
        header.add(DemoUi.muted("窗口与厨师状态来自共享 ResourceManager；本端不接收订单或选择调度顺序"), BorderLayout.SOUTH);
        return header;
    }

    private JPanel buildWindowArea() {
        JPanel outer = DemoUi.panel();
        outer.setLayout(new BorderLayout(8, 8));
        outer.add(DemoUi.title("窗口资源总览 · 8 个窗口"), BorderLayout.NORTH);
        windowGrid.setBackground(DemoUi.PANEL);
        JScrollPane windowScroll = DemoUi.scrollPane(windowGrid, DemoUi.PANEL);
        outer.add(windowScroll, BorderLayout.CENTER);
        return outer;
    }

    private void buildWindowCards() {
        windowGrid.removeAll();
        cards.clear();
        for (Window window : runtimeSupplier.get().windowRepository().findAll()) {
            WindowCard card = new WindowCard(window);
            cards.put(window.id(), card);
            windowGrid.add(card);
            if (selectedWindowId == null) selectedWindowId = window.id();
        }
    }

    public void refresh() {
        CanteenRuntime runtime = runtimeSupplier.get();
        ResourceManager resources = runtime.resourceManager();
        for (Window window : runtime.windowRepository().findAll()) {
            WindowStatus windowStatus = resources.windowStatus(window.id());
            EnumMap<ChefStatus, Integer> counts = new EnumMap<>(ChefStatus.class);
            for (ChefStatus status : ChefStatus.values()) counts.put(status, 0);
            for (Chef chef : window.chefs()) {
                ChefStatus status = resources.chefStatus(chef.id());
                counts.put(status, counts.get(status) + 1);
                ChefStatus previous = lastChefStatuses.put(chef.id(), status);
                if (previous != null && previous != status) {
                    eventLog.append(runtime.simulationClock().now(), "厨师状态变化：" + chef.id() + " "
                            + DemoUi.chefStatusName(previous) + " → " + DemoUi.chefStatusName(status));
                }
            }
            WindowStatus previousWindow = lastWindowStatuses.put(window.id(), windowStatus);
            if (previousWindow != null && previousWindow != windowStatus) {
                eventLog.append(runtime.simulationClock().now(), "窗口状态变化：" + window.id() + " "
                        + DemoUi.windowStatusName(previousWindow) + " → " + DemoUi.windowStatusName(windowStatus));
            }
            cards.get(window.id()).update(windowStatus, counts);
        }
        updateSelectedWindow();
    }

    private void selectWindow(String windowId) {
        selectedWindowId = windowId;
        cards.values().forEach(card -> card.setSelected(card.window.id().equals(windowId)));
        updateSelectedWindow();
    }

    private void updateSelectedWindow() {
        CanteenRuntime runtime = runtimeSupplier.get();
        Window selected = runtime.windowRepository().findById(selectedWindowId).orElse(null);
        if (selected == null) return;
        ResourceManager resources = runtime.resourceManager();
        WindowStatus windowStatus = resources.windowStatus(selected.id());
        long busy = selected.chefs().stream().filter(chef -> resources.chefStatus(chef.id()) == ChefStatus.WORKING).count();
        long idle = selected.chefs().stream().filter(chef -> resources.chefStatus(chef.id()) == ChefStatus.IDLE).count();
        long offline = selected.chefs().stream().filter(chef -> resources.chefStatus(chef.id()) == ChefStatus.OFFLINE).count();
        StringBuilder detailKey = new StringBuilder(selected.id()).append('|').append(windowStatus);
        for (Chef chef : selected.chefs()) detailKey.append('|').append(chef.id()).append(':').append(resources.chefStatus(chef.id()));
        detailKey.append('|').append(runtime.simulationClock().now());
        for (var production : runtime.simulationRunner().activeProductionSnapshot()) {
            detailKey.append('|').append(production.orderId()).append(':').append(production.finishAt());
        }
        if (detailKey.toString().equals(renderedDetailsKey)) return;
        renderedDetailsKey = detailKey.toString();

        JPanel content = new JPanel(new BorderLayout(8, 10));
        content.setOpaque(false);
        JPanel heading = new JPanel(new BorderLayout(4, 4));
        heading.setOpaque(false);
        detailsTitle.setText(selected.id() + " · " + DemoUi.dishName(runtime, selected.dishType()));
        heading.add(detailsTitle, BorderLayout.NORTH);
        heading.add(DemoUi.muted("窗口状态：" + DemoUi.windowStatusName(windowStatus)), BorderLayout.SOUTH);
        content.add(heading, BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(8, 8));
        body.setOpaque(false);
        staffCounts.setText("厨师 " + selected.chefs().size() + " 名 · 空闲 " + idle + " · 工作中 " + busy + " · 离线 " + offline);
        body.add(staffCounts, BorderLayout.NORTH);
        JPanel chefList = new JPanel(new GridLayout(0, 2, 6, 6));
        chefList.setOpaque(true);
        chefList.setBackground(DemoUi.PANEL);
        for (Chef chef : selected.chefs()) {
            ChefStatus status = resources.chefStatus(chef.id());
            JLabel id = new JLabel(chef.id());
            id.setForeground(DemoUi.TEXT);
            JLabel state = new JLabel(DemoUi.chefStatusName(status), SwingConstants.CENTER);
            state.setForeground(Color.WHITE);
            state.setOpaque(true);
            state.setBackground(DemoUi.chefColor(status).darker());
            state.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
            chefList.add(id);
            chefList.add(state);
        }
        JScrollPane chefScroll = DemoUi.scrollPane(chefList, DemoUi.PANEL);
        body.add(chefScroll, BorderLayout.CENTER);
        content.add(body, BorderLayout.CENTER);

        JPanel taskNote = new JPanel(new BorderLayout(4, 5));
        taskNote.setOpaque(false);
        taskNote.add(DemoUi.title("当前窗口正在处理的订单"), BorderLayout.NORTH);
        JPanel taskList = new JPanel(new GridLayout(0, 1, 0, 6));
        taskList.setOpaque(false);
        List<simulation.SimulationRunner.ProductionSnapshot> active = runtime.simulationRunner()
                .activeProductionSnapshot().stream()
                .filter(production -> production.windowIds().contains(selected.id())).toList();
        if (active.isEmpty()) {
            taskList.add(DemoUi.muted("当前没有正在处理的订单"));
        } else {
            for (var production : active) taskList.add(buildProductionCard(runtime, production));
        }
        taskNote.add(taskList, BorderLayout.CENTER);
        JLabel limitation = DemoUi.muted("进度基于仿真时钟和实际开始、结束时间计算。订单关联到窗口；系统未提供单个厨师与订单的逐一绑定。");
        limitation.setVerticalAlignment(SwingConstants.TOP);
        taskNote.add(limitation, BorderLayout.SOUTH);
        content.add(taskNote, BorderLayout.SOUTH);
        details.removeAll();
        details.add(content, BorderLayout.CENTER);
        details.revalidate();
        details.repaint();
    }

    private JPanel buildProductionCard(CanteenRuntime runtime,
            simulation.SimulationRunner.ProductionSnapshot production) {
        var order = runtime.orderRepository().findById(production.orderId()).orElse(null);
        JPanel card = new JPanel(new BorderLayout(4, 5));
        card.setBackground(DemoUi.PANEL_ALT);
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(DemoUi.BORDER),
                BorderFactory.createEmptyBorder(7, 8, 7, 8)));
        if (order == null) {
            card.add(DemoUi.muted(production.orderId() + " · repository record unavailable"), BorderLayout.CENTER);
            return card;
        }
        JLabel title = DemoUi.title(order.id() + " · " + DemoUi.dishName(runtime, order.dishType()));
        title.setFont(title.getFont().deriveFont(java.awt.Font.BOLD, 13f));
        card.add(title, BorderLayout.NORTH);
        long totalNanos = java.time.Duration.between(production.startedAt(), production.finishAt()).toNanos();
        long elapsedNanos = java.time.Duration.between(production.startedAt(), runtime.simulationClock().now()).toNanos();
        int percent = totalNanos <= 0 ? 100 : (int) Math.max(0, Math.min(100, elapsedNanos * 100.0 / totalNanos));
        JProgressBar progress = new JProgressBar(0, 100);
        progress.setValue(percent);
        progress.setStringPainted(true);
        progress.setString(percent + "% · " + DemoUi.statusName(order.status()));
        progress.setForeground(DemoUi.ORANGE);
        progress.setBackground(DemoUi.PANEL);
        progress.setBorder(BorderFactory.createLineBorder(DemoUi.BORDER));
        card.add(progress, BorderLayout.CENTER);
        JLabel meta = DemoUi.muted(order.submitter().displayName() + " · " + order.amount().toPlainString()
                + " 元工作量 · " + order.requirement().chefCount() + " 名厨师 · "
                + production.startedAt() + " → " + production.finishAt());
        card.add(meta, BorderLayout.SOUTH);
        return card;
    }

    private final class WindowCard extends JPanel {
        private final Window window;
        private final JLabel status = DemoUi.muted("");
        private final JLabel counts = DemoUi.muted("");
        private final JPanel dots = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 4));
        private final Map<String, ChefDot> chefDots = new LinkedHashMap<>();

        private WindowCard(Window window) {
            this.window = window;
            setLayout(new BorderLayout(5, 5));
            setBackground(DemoUi.PANEL_ALT);
            setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(DemoUi.BORDER),
                    BorderFactory.createEmptyBorder(8, 9, 8, 9)));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            JLabel heading = new JLabel(window.id() + " · " + DemoUi.dishName(runtimeSupplier.get(), window.dishType()));
            heading.setForeground(DemoUi.TEXT);
            heading.setFont(heading.getFont().deriveFont(java.awt.Font.BOLD, 13f));
            JPanel north = new JPanel(new BorderLayout());
            north.setOpaque(false);
            north.add(heading, BorderLayout.WEST);
            north.add(status, BorderLayout.EAST);
            add(north, BorderLayout.NORTH);
            JPanel center = new JPanel(new BorderLayout(3, 3));
            center.setOpaque(false);
            dots.setOpaque(false);
            for (Chef chef : window.chefs()) {
                ChefDot dot = new ChefDot(chef.id());
                chefDots.put(chef.id(), dot);
                dots.add(dot);
            }
            center.add(dots, BorderLayout.CENTER);
            center.add(counts, BorderLayout.SOUTH);
            add(center, BorderLayout.CENTER);
            MouseAdapter click = new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent event) { selectWindow(window.id()); }
            };
            addMouseListener(click);
            heading.addMouseListener(click);
            dots.addMouseListener(click);
            update(WindowStatus.OPEN, new EnumMap<>(ChefStatus.class));
        }

        private void update(WindowStatus windowStatus, Map<ChefStatus, Integer> countByStatus) {
            for (Chef chef : window.chefs()) {
                // The live status is fetched through ResourceManager by refresh(); this update is filled below.
                ChefStatus actual = runtimeSupplier.get().resourceManager().chefStatus(chef.id());
                chefDots.get(chef.id()).setStatus(actual);
            }
            int idle = countByStatus.getOrDefault(ChefStatus.IDLE, 0);
            int working = countByStatus.getOrDefault(ChefStatus.WORKING, 0);
            int offline = countByStatus.getOrDefault(ChefStatus.OFFLINE, 0);
            status.setText(DemoUi.windowStatusName(windowStatus));
            status.setForeground(windowStatus == WindowStatus.OPEN ? DemoUi.GREEN : DemoUi.GRAY);
            counts.setText("总 " + window.chefs().size() + " · 空闲 " + idle + " · 工作中 " + working + " · 离线 " + offline);
            setSelected(window.id().equals(selectedWindowId));
        }

        private void setSelected(boolean selected) {
            setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(
                    selected ? DemoUi.CYAN : DemoUi.BORDER, selected ? 2 : 1),
                    BorderFactory.createEmptyBorder(8, 9, 8, 9)));
        }
    }

    private static final class ChefDot extends JPanel {
        private final String chefId;
        private ChefStatus status = ChefStatus.IDLE;

        private ChefDot(String chefId) {
            this.chefId = chefId;
            setPreferredSize(new Dimension(13, 13));
            setToolTipText(chefId);
            setOpaque(false);
        }

        private void setStatus(ChefStatus status) {
            this.status = status;
            setToolTipText(chefId + " · " + DemoUi.chefStatusName(status));
            repaint();
        }

        @Override protected void paintComponent(java.awt.Graphics graphics) {
            super.paintComponent(graphics);
            java.awt.Graphics2D g = (java.awt.Graphics2D) graphics.create();
            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(DemoUi.chefColor(status));
            g.fillOval(1, 1, getWidth() - 3, getHeight() - 3);
            g.dispose();
        }
    }
}
