import menu.DishType;
import order.Order;
import order.OrderStatus;
import order.ResourceRequirement;
import resource.Chef;
import resource.ChefStatus;
import resource.Window;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/** System-level terminal: global order/queue view, metrics, controls and observed event journal. */
public final class AdminTerminalPanel extends JPanel {
    private final Supplier<CanteenRuntime> runtimeSupplier;
    private final DemoEventLog eventLog;
    private final Runnable refreshAll;
    private final Function<String, Boolean> resetForDemo;
    private final JPanel metrics = new JPanel(new GridLayout(2, 4, 8, 8));
    private final Map<String, Metric> metricCards = new LinkedHashMap<>();
    private final DemoUi.OrderTableModel ordersModel;
    private final JTable ordersTable;
    private final javax.swing.DefaultListModel<String> waitingModel = new javax.swing.DefaultListModel<>();
    private final JList<String> waitingList = new JList<>(waitingModel);
    private final JTextArea systemLog = new JTextArea();
    private final Map<String, OrderStatus> lastOrderStatuses = new LinkedHashMap<>();
    private List<String> lastWaitingIds = List.of();
    private boolean baselineSet;

    public AdminTerminalPanel(Supplier<CanteenRuntime> runtimeSupplier, DemoEventLog eventLog,
                              Runnable refreshAll, Function<String, Boolean> resetForDemo) {
        this.runtimeSupplier = runtimeSupplier;
        this.eventLog = eventLog;
        this.refreshAll = refreshAll;
        this.resetForDemo = resetForDemo;
        setLayout(new BorderLayout(10, 10));
        setBackground(DemoUi.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(12, 16, 14, 16));

        ordersModel = new DemoUi.OrderTableModel(runtimeSupplier);
        ordersTable = new JTable(ordersModel);
        DemoUi.styleTable(ordersTable);
        configureWaitingList();

        add(buildAdminHeader(), BorderLayout.NORTH);
        add(buildAdminWorkspace(), BorderLayout.CENTER);
        add(buildEventLog(), BorderLayout.SOUTH);
        refresh();
    }

    private JPanel buildAdminHeader() {
        JPanel header = new JPanel(new BorderLayout(8, 9));
        header.setOpaque(false);
        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.setOpaque(false);
        titleRow.add(DemoUi.title("管理端 · 调度中枢"), BorderLayout.WEST);
        titleRow.add(DemoUi.muted("共享 Repository · FIFO · 手动仿真"), BorderLayout.EAST);
        header.add(titleRow, BorderLayout.NORTH);
        metrics.setOpaque(false);
        addMetric("time", "仿真时间");
        addMetric("orders", "订单总数");
        addMetric("waiting", "等待订单");
        addMetric("workingOrders", "制作中订单");
        addMetric("completed", "已完成订单");
        addMetric("workingChefs", "工作中厨师");
        addMetric("idleChefs", "空闲厨师");
        addMetric("occupancy", "当前资源占用率");
        header.add(metrics, BorderLayout.CENTER);
        header.add(buildControls(), BorderLayout.SOUTH);
        return header;
    }

    private void addMetric(String key, String label) {
        Metric metric = new Metric(label);
        metricCards.put(key, metric);
        metrics.add(metric);
    }

    private JPanel buildControls() {
        JPanel controls = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 7, 2));
        controls.setOpaque(false);
        controls.add(button("推进 1 分钟", DemoUi.CYAN, () -> advance(1)));
        controls.add(button("推进 5 分钟", DemoUi.CYAN, () -> advance(5)));
        controls.add(button("推进 10 分钟", DemoUi.CYAN, () -> advance(10)));
        controls.add(button("重置系统", DemoUi.GRAY, () -> resetForDemo.apply("重置系统")));
        controls.add(button("场景一 · FIFO 排队", DemoUi.PURPLE, this::scenarioFifo));
        controls.add(button("场景二 · 用户组权限", DemoUi.BLUE, this::scenarioAccess));
        controls.add(button("场景三 · 同窗 / 跨窗", DemoUi.GOLD, this::scenarioWindowRules));
        return controls;
    }

    private JSplitPane buildAdminWorkspace() {
        JPanel orderPanel = DemoUi.panel();
        orderPanel.setLayout(new BorderLayout(7, 7));
        JPanel orderHeading = new JPanel(new BorderLayout());
        orderHeading.setOpaque(false);
        orderHeading.add(DemoUi.title("全局订单"), BorderLayout.WEST);
        orderHeading.add(DemoUi.muted("所有状态均从共享 OrderRepository 查询"), BorderLayout.EAST);
        orderPanel.add(orderHeading, BorderLayout.NORTH);
        JScrollPane orderScroll = DemoUi.scrollPane(ordersTable, DemoUi.PANEL);
        orderScroll.setPreferredSize(new Dimension(850, 220));
        orderPanel.add(orderScroll, BorderLayout.CENTER);

        JPanel waitingPanel = DemoUi.panel();
        waitingPanel.setLayout(new BorderLayout(5, 5));
        waitingPanel.add(DemoUi.title("FIFO 等待队列"), BorderLayout.NORTH);
        JScrollPane queueScroll = DemoUi.scrollPane(waitingList, DemoUi.PANEL);
        waitingPanel.add(queueScroll, BorderLayout.CENTER);
        JPanel logSnapshot = DemoUi.panel();
        logSnapshot.setLayout(new BorderLayout(5, 5));
        logSnapshot.add(DemoUi.title("队列说明"), BorderLayout.NORTH);
        logSnapshot.add(DemoUi.muted("队首暂时无法分配时会阻塞本轮调度；释放资源后由仿真器重试。"), BorderLayout.CENTER);
        JSplitPane lower = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, waitingPanel, logSnapshot);
        lower.setResizeWeight(.65);
        lower.setBorder(null);
        lower.setOpaque(false);

        JSplitPane vertical = new JSplitPane(JSplitPane.VERTICAL_SPLIT, orderPanel, lower);
        vertical.setResizeWeight(.63);
        vertical.setBorder(null);
        vertical.setOpaque(false);
        return vertical;
    }

    private JPanel buildEventLog() {
        JPanel panel = DemoUi.panel();
        panel.setLayout(new BorderLayout(6, 6));
        panel.setPreferredSize(new Dimension(1000, 160));
        panel.add(DemoUi.title("系统事件日志 · 来自 UI 操作及真实状态快照"), BorderLayout.NORTH);
        UserTerminalPanel.styleLog(systemLog);
        JScrollPane logScroll = DemoUi.scrollPane(systemLog, new Color(10, 14, 19));
        panel.add(logScroll, BorderLayout.CENTER);
        return panel;
    }

    private void configureWaitingList() {
        waitingList.setBackground(DemoUi.PANEL);
        waitingList.setForeground(DemoUi.TEXT);
        waitingList.setSelectionBackground(new Color(35, 70, 94));
        waitingList.setCellRenderer(new ListCellRenderer<>() {
            private final JLabel label = new JLabel();
            @Override public Component getListCellRendererComponent(JList<? extends String> list, String value,
                    int index, boolean selected, boolean focused) {
                label.setOpaque(true);
                label.setBackground(selected ? list.getSelectionBackground() : DemoUi.PANEL);
                label.setForeground(selected ? Color.WHITE : DemoUi.GOLD);
                label.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
                label.setText(value);
                return label;
            }
        });
    }

    public void refresh() {
        CanteenRuntime runtime = runtimeSupplier.get();
        List<Order> orders = DemoUi.allOrders(runtime.orderRepository());
        List<Order> waiting = runtime.schedulerService().waitingOrders();
        Map<String, OrderStatus> currentStatuses = new LinkedHashMap<>();
        for (Order order : orders) {
            currentStatuses.put(order.id(), order.status());
            OrderStatus previous = lastOrderStatuses.put(order.id(), order.status());
            if (baselineSet && previous == null) {
                eventLog.append(runtime.simulationClock().now(), "Repository 新订单：" + order.id()
                        + "，当前持久化状态 " + DemoUi.statusName(order.status()));
                if (order.status() == OrderStatus.IN_PROGRESS) {
                    eventLog.append(runtime.simulationClock().now(), "调度结果快照：该新订单已进入制作状态；具体厨师分配由厨师端按窗口显示。");
                }
            } else if (baselineSet && previous != order.status()) {
                eventLog.append(runtime.simulationClock().now(), "订单状态变化：" + order.id() + " "
                        + DemoUi.statusName(previous) + " → " + DemoUi.statusName(order.status()));
                if (previous == OrderStatus.WAITING && order.status() == OrderStatus.IN_PROGRESS) {
                    eventLog.append(runtime.simulationClock().now(), "FIFO 等待订单已取得完整资源并开始制作：" + order.id());
                } else if (order.status() == OrderStatus.COMPLETED) {
                    eventLog.append(runtime.simulationClock().now(), "订单完成状态已写入共享 Repository：" + order.id());
                }
            }
        }
        lastOrderStatuses.keySet().retainAll(currentStatuses.keySet());
        List<String> waitingIds = waiting.stream().map(Order::id).toList();
        if (baselineSet) {
            for (Order order : waiting) {
                if (!lastWaitingIds.contains(order.id())) {
                    eventLog.append(runtime.simulationClock().now(), "SchedulerService 当前报告资源暂不可分配，订单保持 WAITING："
                            + queueDescription(order));
                }
            }
            for (String oldId : lastWaitingIds) {
                if (!waitingIds.contains(oldId)) {
                    eventLog.append(runtime.simulationClock().now(), "等待队列快照中移除订单：" + oldId);
                }
            }
        }
        lastWaitingIds = waitingIds;
        baselineSet = true;
        ordersModel.setOrders(orders);
        List<String> queueRows = new java.util.ArrayList<>();
        for (int i = 0; i < waiting.size(); i++) queueRows.add((i + 1) + ". " + queueDescription(waiting.get(i)));
        List<String> currentRows = new java.util.ArrayList<>();
        for (int i = 0; i < waitingModel.size(); i++) currentRows.add(waitingModel.get(i));
        if (!currentRows.equals(queueRows)) {
            waitingModel.clear();
            queueRows.forEach(waitingModel::addElement);
        }
        refreshMetrics(runtime, orders, waiting);
        renderLog();
    }

    private void refreshMetrics(CanteenRuntime runtime, List<Order> orders, List<Order> waiting) {
        long workingChefs = 0;
        long idleChefs = 0;
        for (Window window : runtime.windowRepository().findAll()) {
            for (Chef chef : window.chefs()) {
                ChefStatus status = runtime.resourceManager().chefStatus(chef.id());
                if (status == ChefStatus.WORKING) workingChefs++;
                else if (status == ChefStatus.IDLE) idleChefs++;
            }
        }
        long activeOrders = orders.stream().filter(order -> order.status() == OrderStatus.IN_PROGRESS).count();
        long completed = orders.stream().filter(order -> order.status() == OrderStatus.COMPLETED).count();
        int total = runtime.configuration().totalChefCount();
        metricCards.get("time").setValue(runtime.simulationClock().now().toString(), "共享 ManualSimulationClock");
        metricCards.get("orders").setValue(Integer.toString(orders.size()), "当前 Repository 中订单");
        metricCards.get("waiting").setValue(Integer.toString(waiting.size()), "SchedulerService 当前队列");
        metricCards.get("workingOrders").setValue(Long.toString(activeOrders), "OrderRepository: IN_PROGRESS");
        metricCards.get("completed").setValue(Long.toString(completed), "OrderRepository: COMPLETED");
        metricCards.get("workingChefs").setValue(Long.toString(workingChefs), "ResourceManager 快照");
        metricCards.get("idleChefs").setValue(Long.toString(idleChefs), "ResourceManager 快照");
        metricCards.get("occupancy").setValue(String.format("%.1f%%", total == 0 ? 0 : workingChefs * 100.0 / total),
                "当前快照，不代表长期利用效率");
    }

    private void advance(int minutes) {
        CanteenRuntime runtime = runtimeSupplier.get();
        try {
            runtime.simulationRunner().advance(Duration.ofMinutes(minutes), runtime.schedulerService());
            eventLog.append(runtime.simulationClock().now(), "调用 SimulationRunner.advance(" + minutes
                    + " 分钟)，仿真时钟现在为 " + runtime.simulationClock().now());
        } catch (RuntimeException failure) {
            eventLog.append(runtime.simulationClock().now(), "推进仿真失败：" + failure.getClass().getSimpleName()
                    + "：" + failure.getMessage());
            JOptionPane.showMessageDialog(this, failure.toString(), "仿真错误", JOptionPane.ERROR_MESSAGE);
        }
        refreshAll.run();
    }

    private void scenarioFifo() {
        if (!resetForDemo.apply("场景一：FIFO 排队与资源释放")) return;
        submitScenario(runtimeSupplier.get().regularUser(), DishType.YELLOW_BRAISED_CHICKEN,
                "100", 10, true, "场景一第一笔黄焖鸡订单");
        submitScenario(runtimeSupplier.get().regularUser(), DishType.YELLOW_BRAISED_CHICKEN,
                "100", 10, true, "场景一第二笔黄焖鸡订单");
        eventLog.append(runtimeSupplier.get().simulationClock().now(),
                "场景一已提交；请使用推进 10 分钟按钮观察首单完成和队列重试。");
        refresh();
    }

    private void scenarioAccess() {
        if (!resetForDemo.apply("场景二：用户组权限")) return;
        submitScenario(runtimeSupplier.get().regularUser(), DishType.HUNAN_SPECIALTY,
                "25", 5, true, "普通用户尝试湖南特色菜");
        submitScenario(runtimeSupplier.get().hunanUser(), DishType.HUNAN_SPECIALTY,
                "25", 5, true, "湖南用户提交湖南特色菜");
        refresh();
    }

    private void scenarioWindowRules() {
        if (!resetForDemo.apply("场景三：同窗与跨窗分配")) return;
        submitScenario(runtimeSupplier.get().regularUser(), DishType.BEEF_NOODLES,
                "40", 4, true, "牛肉面 4 人同窗需求");
        submitScenario(runtimeSupplier.get().regularUser(), DishType.BEEF_NOODLES,
                "40", 4, false, "牛肉面 4 人跨窗需求");
        refresh();
    }

    private void submitScenario(user.User user, DishType dishType, String amount, int chefs,
                                boolean sameWindow, String description) {
        CanteenRuntime runtime = runtimeSupplier.get();
        eventLog.append(runtime.simulationClock().now(), description + "：调用 OrderService.submit()。");
        try {
            Order order = runtime.orderService().submit(user, dishType, new java.math.BigDecimal(amount),
                    new ResourceRequirement(chefs, sameWindow));
            eventLog.append(runtime.simulationClock().now(), "提交被接受：" + order.id() + "，当前状态 "
                    + DemoUi.statusName(order.status()));
        } catch (RuntimeException failure) {
            eventLog.append(runtime.simulationClock().now(), "提交实际失败：" + failure.getClass().getSimpleName()
                    + "：" + failure.getMessage());
        }
    }

    private String queueDescription(Order order) {
        return order.id() + " · " + DemoUi.dishName(runtimeSupplier.get(), order.dishType()) + " · "
                + order.requirement().chefCount() + " 人 · 同窗 " + (order.requirement().sameWindowRequired() ? "是" : "否");
    }

    private void renderLog() {
        String text = String.join(System.lineSeparator(), eventLog.entries());
        if (!systemLog.getText().equals(text)) {
            systemLog.setText(text);
            systemLog.setCaretPosition(systemLog.getDocument().getLength());
        }
    }

    private static JButton button(String label, Color color, Runnable action) {
        JButton button = new JButton(label);
        button.setBackground(DemoUi.PANEL_ALT);
        button.setForeground(DemoUi.TEXT);
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(color),
                BorderFactory.createEmptyBorder(7, 10, 7, 10)));
        button.addActionListener(event -> action.run());
        return button;
    }

    private static final class Metric extends JPanel {
        private final JLabel value = new JLabel("—");
        private final JLabel detail = DemoUi.muted("");

        private Metric(String title) {
            setLayout(new BorderLayout(3, 2));
            setBackground(DemoUi.PANEL);
            setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(DemoUi.BORDER),
                    BorderFactory.createEmptyBorder(6, 9, 6, 9)));
            JLabel label = DemoUi.muted(title);
            value.setForeground(DemoUi.CYAN);
            value.setFont(value.getFont().deriveFont(java.awt.Font.BOLD, 18f));
            add(label, BorderLayout.NORTH);
            add(value, BorderLayout.CENTER);
            add(detail, BorderLayout.SOUTH);
        }

        private void setValue(String valueText, String detailText) {
            value.setText(valueText);
            detail.setText(detailText);
        }
    }
}
