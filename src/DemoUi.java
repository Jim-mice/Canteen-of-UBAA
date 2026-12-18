import config.CanteenConfiguration;
import order.Order;
import order.OrderRepository;
import order.OrderStatus;
import resource.ChefStatus;
import resource.WindowStatus;
import menu.DishType;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Shared visual helpers and read-only projections for the Swing presentation layer. */
final class DemoUi {
    static final Color BACKGROUND = new Color(13, 17, 23);
    static final Color PANEL = new Color(22, 27, 34);
    static final Color PANEL_ALT = new Color(28, 35, 45);
    static final Color BORDER = new Color(48, 54, 61);
    static final Color TEXT = new Color(230, 237, 243);
    static final Color MUTED = new Color(139, 148, 158);
    static final Color CYAN = new Color(47, 190, 220);
    static final Color BLUE = new Color(73, 150, 235);
    static final Color GREEN = new Color(63, 185, 80);
    static final Color ORANGE = new Color(240, 145, 55);
    static final Color PURPLE = new Color(170, 125, 245);
    static final Color GOLD = new Color(230, 190, 85);
    static final Color GRAY = new Color(110, 118, 129);
    static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private DemoUi() { }

    static JPanel panel() {
        JPanel panel = new JPanel();
        panel.setBackground(PANEL);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER), BorderFactory.createEmptyBorder(12, 14, 12, 14)));
        return panel;
    }

    static JScrollPane scrollPane(java.awt.Component view, Color background) {
        JScrollPane scroll = new JScrollPane(view);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER));
        scroll.setBackground(background);
        scroll.getViewport().setBackground(background);
        styleScrollBar(scroll.getVerticalScrollBar());
        styleScrollBar(scroll.getHorizontalScrollBar());
        return scroll;
    }

    private static void styleScrollBar(javax.swing.JScrollBar bar) {
        bar.setUI(new BasicScrollBarUI() {
            @Override protected void configureScrollBarColors() {
                thumbColor = BORDER;
                thumbHighlightColor = new Color(75, 85, 99);
                thumbDarkShadowColor = BACKGROUND;
                thumbLightShadowColor = BORDER;
                trackColor = PANEL_ALT;
            }
            @Override protected JButton createDecreaseButton(int orientation) { return zeroButton(); }
            @Override protected JButton createIncreaseButton(int orientation) { return zeroButton(); }
            private JButton zeroButton() {
                JButton button = new JButton();
                button.setPreferredSize(new java.awt.Dimension(0, 0));
                button.setMinimumSize(new java.awt.Dimension(0, 0));
                button.setMaximumSize(new java.awt.Dimension(0, 0));
                return button;
            }
        });
        bar.setBackground(PANEL_ALT);
        bar.setForeground(BORDER);
    }

    static JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(TEXT);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 16f));
        return label;
    }

    static JLabel muted(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(MUTED);
        label.setFont(label.getFont().deriveFont(12f));
        return label;
    }

    static void styleTable(JTable table) {
        table.setBackground(PANEL);
        table.setForeground(TEXT);
        table.setGridColor(BORDER);
        table.setSelectionBackground(new Color(35, 70, 94));
        table.setSelectionForeground(Color.WHITE);
        table.setRowHeight(28);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setBackground(PANEL_ALT);
        table.getTableHeader().setForeground(TEXT);
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD));
        table.setDefaultRenderer(Object.class, new DarkCellRenderer());
    }

    static List<Order> allOrders(OrderRepository repository) {
        Map<String, Order> byId = new LinkedHashMap<>();
        for (OrderStatus status : OrderStatus.values()) {
            for (Order order : repository.findByStatus(status)) byId.put(order.id(), order);
        }
        return byId.values().stream().sorted(Comparator.comparing(Order::createdAt).thenComparing(Order::id)).toList();
    }

    static String dishName(CanteenRuntime runtime, DishType type) {
        return runtime.configuration().dishes().stream().filter(dish -> dish.type() == type)
                .map(dish -> dish.name()).findFirst().orElse(type.name());
    }

    static String statusName(OrderStatus status) {
        return switch (status) {
            case CREATED -> "已创建";
            case WAITING -> "等待资源";
            case ALLOCATED -> "已分配";
            case IN_PROGRESS -> "制作中";
            case COMPLETED -> "已完成";
            case CANCELLED -> "已取消";
            case REJECTED -> "已拒绝";
        };
    }

    static Color statusColor(OrderStatus status) {
        return switch (status) {
            case CREATED -> CYAN;
            case WAITING -> GOLD;
            case ALLOCATED -> PURPLE;
            case IN_PROGRESS -> ORANGE;
            case COMPLETED -> GREEN;
            case CANCELLED, REJECTED -> GRAY;
        };
    }

    static Color chefColor(ChefStatus status) {
        return switch (status) {
            case IDLE -> GREEN;
            case WORKING -> ORANGE;
            case OFFLINE -> GRAY;
        };
    }

    static String chefStatusName(ChefStatus status) {
        return switch (status) {
            case IDLE -> "空闲";
            case WORKING -> "工作中";
            case OFFLINE -> "离线";
        };
    }

    static String windowStatusName(WindowStatus status) {
        return status == WindowStatus.OPEN ? "开放" : "关闭";
    }

    static final class OrderTableModel extends AbstractTableModel {
        private static final String[] COLUMNS = {"订单 ID", "用户", "菜品", "金额（模拟工作量）", "厨师需求", "同窗", "状态"};
        private final Supplier<CanteenRuntime> runtimeSupplier;
        private List<Order> orders = List.of();

        OrderTableModel(Supplier<CanteenRuntime> runtimeSupplier) {
            this.runtimeSupplier = runtimeSupplier;
        }

        void setOrders(List<Order> next) {
            List<Order> snapshot = List.copyOf(next);
            if (!orders.equals(snapshot)) {
                orders = snapshot;
                fireTableDataChanged();
            }
        }

        Order orderAt(int row) { return orders.get(row); }

        @Override public int getRowCount() { return orders.size(); }
        @Override public int getColumnCount() { return COLUMNS.length; }
        @Override public String getColumnName(int column) { return COLUMNS[column]; }

        @Override public Object getValueAt(int row, int column) {
            Order order = orders.get(row);
            return switch (column) {
                case 0 -> order.id();
                case 1 -> order.submitter().displayName();
                case 2 -> DemoUi.dishName(runtimeSupplier.get(), order.dishType());
                case 3 -> order.amount().toPlainString() + " 元";
                case 4 -> order.requirement().chefCount() + " 人";
                case 5 -> order.requirement().sameWindowRequired() ? "是" : "否";
                case 6 -> statusName(order.status());
                default -> "";
            };
        }
    }

    private static final class DarkCellRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                                 boolean focused, int row, int column) {
            JLabel label = (JLabel) super.getTableCellRendererComponent(table, value, selected, focused, row, column);
            label.setBackground(selected ? table.getSelectionBackground() : PANEL);
            label.setForeground(selected ? Color.WHITE : TEXT);
            if (column == 6 && row < table.getModel().getRowCount()) {
                Order order = ((OrderTableModel) table.getModel()).orderAt(row);
                if (!selected) label.setForeground(statusColor(order.status()));
            }
            return label;
        }
    }
}
