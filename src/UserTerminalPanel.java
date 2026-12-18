import menu.DishDefinition;
import order.Order;
import order.ResourceRequirement;
import user.User;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.ListSelectionModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JList;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.util.List;
import java.util.function.Supplier;

/** User-facing terminal: identity, order request and the user's own persisted orders. */
public final class UserTerminalPanel extends JPanel {
    private final Supplier<CanteenRuntime> runtimeSupplier;
    private final DemoEventLog eventLog;
    private final Runnable refreshAll;
    private final JComboBox<UserChoice> users = new JComboBox<>();
    private final JComboBox<DishDefinition> dishes = new JComboBox<>();
    private final JTextField amount = new JTextField("20.00");
    private final JSpinner chefCount = new JSpinner(new SpinnerNumberModel(2, 1, 45, 1));
    private final JCheckBox sameWindow = new JCheckBox("必须由同一窗口完成");
    private final JLabel identityDetails = DemoUi.muted("用户组：");
    private final DemoUi.OrderTableModel ordersModel;
    private final JTable ordersTable;
    private final JTextArea userLog = new JTextArea();

    public UserTerminalPanel(Supplier<CanteenRuntime> runtimeSupplier, DemoEventLog eventLog,
                             Runnable refreshAll) {
        this.runtimeSupplier = runtimeSupplier;
        this.eventLog = eventLog;
        this.refreshAll = refreshAll;
        setLayout(new BorderLayout(12, 12));
        setBackground(DemoUi.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        ordersModel = new DemoUi.OrderTableModel(runtimeSupplier);
        ordersTable = new JTable(ordersModel);
        DemoUi.styleTable(ordersTable);
        ordersTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        sameWindow.setOpaque(false);
        sameWindow.setForeground(DemoUi.TEXT);

        add(buildIdentityAndForm(), BorderLayout.WEST);
        add(buildOrders(), BorderLayout.CENTER);
        add(buildUserLog(), BorderLayout.SOUTH);
        refresh();
    }

    private JPanel buildIdentityAndForm() {
        JPanel outer = DemoUi.panel();
        outer.setLayout(new BorderLayout(8, 12));
        outer.setPreferredSize(new Dimension(330, 560));

        JPanel heading = new JPanel(new BorderLayout(4, 4));
        heading.setOpaque(false);
        heading.add(DemoUi.title("需求提出者"), BorderLayout.NORTH);
        heading.add(DemoUi.muted("用户端只提交订单需求，不选择厨师或调度顺序"), BorderLayout.SOUTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.gridy = 0; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(7, 0, 3, 0); c.anchor = GridBagConstraints.WEST;
        addField(form, c, "当前用户", users);
        c.gridy++;
        form.add(identityDetails, c);
        dishes.setRenderer(new DefaultListCellRenderer() {
            @Override public java.awt.Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focused) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focused);
                if (value instanceof DishDefinition dish) label.setText(dish.name());
                label.setBackground(selected ? new Color(35, 70, 94) : DemoUi.PANEL_ALT);
                label.setForeground(DemoUi.TEXT);
                return label;
            }
        });
        addField(form, c, "菜品", dishes);
        addField(form, c, "金额（模拟工作量，非支付金额）", amount);
        addField(form, c, "申请厨师数", chefCount);
        c.gridy++; c.insets = new Insets(7, 0, 10, 0);
        form.add(sameWindow, c);

        JButton submit = button("提交订单", DemoUi.BLUE);
        submit.addActionListener(event -> submitCurrentOrder());
        JButton sample = button("加载示例订单", DemoUi.CYAN);
        sample.addActionListener(event -> {
            amount.setText("20.00");
            chefCount.setValue(2);
            sameWindow.setSelected(false);
            submitCurrentOrder();
        });

        JPanel actions = new JPanel(new GridLayoutLike());
        actions.setOpaque(false);
        actions.add(submit);
        actions.add(sample);
        outer.add(heading, BorderLayout.NORTH);
        outer.add(form, BorderLayout.CENTER);
        outer.add(actions, BorderLayout.SOUTH);
        return outer;
    }

    private static void addField(JPanel panel, GridBagConstraints c, String label, java.awt.Component input) {
        c.gridy++;
        JLabel title = new JLabel(label);
        title.setForeground(DemoUi.MUTED);
        panel.add(title, c);
        c.gridy++;
        styleInput(input);
        panel.add(input, c);
    }

    private JPanel buildOrders() {
        JPanel panel = DemoUi.panel();
        panel.setLayout(new BorderLayout(8, 10));
        JPanel heading = new JPanel(new BorderLayout());
        heading.setOpaque(false);
        heading.add(DemoUi.title("我的订单"), BorderLayout.WEST);
        heading.add(DemoUi.muted("数据来自当前共享 OrderRepository"), BorderLayout.EAST);
        panel.add(heading, BorderLayout.NORTH);
        JScrollPane orderScroll = DemoUi.scrollPane(ordersTable, DemoUi.PANEL);
        panel.add(orderScroll, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildUserLog() {
        JPanel panel = DemoUi.panel();
        panel.setLayout(new BorderLayout(8, 6));
        panel.setPreferredSize(new Dimension(900, 145));
        panel.add(DemoUi.title("用户反馈"), BorderLayout.NORTH);
        styleLog(userLog);
        panel.add(DemoUi.scrollPane(userLog, userLog.getBackground()), BorderLayout.CENTER);
        return panel;
    }

    private void submitCurrentOrder() {
        UserChoice choice = (UserChoice) users.getSelectedItem();
        DishDefinition dish = (DishDefinition) dishes.getSelectedItem();
        if (choice == null || dish == null) return;
        try {
            BigDecimal parsedAmount = new BigDecimal(amount.getText().trim());
            int requestedChefs = (Integer) chefCount.getValue();
            boolean oneWindow = sameWindow.isSelected();
            appendUserEvent("提交需求：" + choice.user().displayName() + " / " + dish.name()
                    + " / " + parsedAmount.toPlainString() + " 元模拟工作量 / " + requestedChefs + " 名厨师");
            Order accepted = runtimeSupplier.get().orderService().submit(choice.user(), dish.type(), parsedAmount,
                    new ResourceRequirement(requestedChefs, oneWindow));
            appendUserEvent("OrderService 已接受，Repository 当前状态：" + DemoUi.statusName(accepted.status())
                    + "（" + accepted.id() + "）");
            refreshAll.run();
        } catch (RuntimeException failure) {
            String reason = failure.getClass().getSimpleName() + "：" + failure.getMessage();
            appendUserEvent("系统拒绝或未能提交：" + reason);
            JOptionPane.showMessageDialog(this, reason, "订单未提交", JOptionPane.WARNING_MESSAGE);
            refreshAll.run();
        }
    }

    private void appendUserEvent(String message) {
        CanteenRuntime runtime = runtimeSupplier.get();
        String entry = "[" + runtime.simulationClock().now() + "] " + message;
        eventLog.append(runtime.simulationClock().now(), "用户端：" + message);
        userLog.append(entry + System.lineSeparator());
        userLog.setCaretPosition(userLog.getDocument().getLength());
    }

    public void refresh() {
        CanteenRuntime runtime = runtimeSupplier.get();
        UserChoice selected = (UserChoice) users.getSelectedItem();
        String selectedId = selected == null ? runtime.regularUser().id() : selected.user().id();
        if (users.getItemCount() != 2 || !users.getItemAt(0).user().id().equals(runtime.regularUser().id())) {
            users.removeAllItems();
            users.addItem(new UserChoice(runtime.regularUser(), "普通用户"));
            users.addItem(new UserChoice(runtime.hunanUser(), "湖南用户"));
        }
        for (int i = 0; i < users.getItemCount(); i++) {
            if (users.getItemAt(i).user().id().equals(selectedId)) users.setSelectedIndex(i);
        }
        if (dishes.getItemCount() != runtime.configuration().dishes().size()) {
            dishes.removeAllItems();
            runtime.configuration().dishes().forEach(dishes::addItem);
        }
        UserChoice current = (UserChoice) users.getSelectedItem();
        if (current != null) {
            String groups = current.user().groups().isEmpty() ? "无专属用户组"
                    : current.user().groups().stream().map(group -> group.name()).sorted()
                    .reduce((a, b) -> a + "、" + b).orElse("");
            identityDetails.setText("用户组：" + groups);
        }
        List<Order> mine = DemoUi.allOrders(runtime.orderRepository()).stream()
                .filter(order -> current != null && order.submitter().id().equals(current.user().id())).toList();
        ordersModel.setOrders(mine);
    }

    private static JButton button(String text, Color color) {
        JButton button = new JButton(text);
        button.setForeground(Color.WHITE);
        button.setBackground(color.darker());
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(color),
                BorderFactory.createEmptyBorder(9, 10, 9, 10)));
        return button;
    }

    static void styleInput(java.awt.Component input) {
        input.setFont(input.getFont().deriveFont(13f));
        if (input instanceof javax.swing.JComponent component) {
            component.setBackground(DemoUi.PANEL_ALT);
            component.setForeground(DemoUi.TEXT);
            component.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(DemoUi.BORDER),
                    BorderFactory.createEmptyBorder(5, 7, 5, 7)));
        }
        if (input instanceof JSpinner spinner) {
            javax.swing.JComponent editor = spinner.getEditor();
            editor.setBackground(DemoUi.PANEL_ALT);
            editor.setForeground(DemoUi.TEXT);
            if (editor instanceof JSpinner.DefaultEditor defaultEditor) {
                defaultEditor.getTextField().setBackground(DemoUi.PANEL_ALT);
                defaultEditor.getTextField().setForeground(DemoUi.TEXT);
                defaultEditor.getTextField().setCaretColor(DemoUi.TEXT);
                defaultEditor.getTextField().setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
            }
            for (java.awt.Component child : spinner.getComponents()) {
                if (child instanceof javax.swing.JButton button) {
                    button.setBackground(DemoUi.PANEL_ALT);
                    button.setForeground(DemoUi.TEXT);
                    button.setBorder(BorderFactory.createLineBorder(DemoUi.BORDER));
                    button.setFocusPainted(false);
                }
            }
        }
        if (input instanceof JComboBox<?> combo) {
            combo.setRenderer(new DefaultListCellRenderer() {
                @Override public java.awt.Component getListCellRendererComponent(JList<?> list, Object value,
                        int index, boolean selected, boolean focused) {
                    JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focused);
                    label.setBackground(selected ? new Color(35, 70, 94) : DemoUi.PANEL_ALT);
                    label.setForeground(DemoUi.TEXT);
                    return label;
                }
            });
        }
    }

    static void styleLog(JTextArea area) {
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBackground(new Color(10, 14, 19));
        area.setForeground(DemoUi.TEXT);
        area.setCaretColor(DemoUi.TEXT);
        area.setBorder(BorderFactory.createEmptyBorder(8, 9, 8, 9));
    }

    private record UserChoice(User user, String role) {
        @Override public String toString() { return role + " · " + user.displayName() + "（" + user.id() + "）"; }
    }

    private static final class GridLayoutLike extends java.awt.GridLayout {
        private GridLayoutLike() { super(2, 1, 0, 8); }
    }
}
