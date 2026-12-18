import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Swing application entry point; all workbench actions run on the event dispatch thread. */
public final class CanteenDemoApplication {
    private CanteenDemoApplication() { }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            UIManager.put("Panel.background", DemoUi.BACKGROUND);
            UIManager.put("TabbedPane.background", DemoUi.PANEL);
            UIManager.put("TabbedPane.foreground", DemoUi.TEXT);
            UIManager.put("OptionPane.background", DemoUi.PANEL);
            UIManager.put("OptionPane.messageForeground", DemoUi.TEXT);
            UIManager.put("ComboBox.background", DemoUi.PANEL_ALT);
            UIManager.put("ComboBox.foreground", DemoUi.TEXT);
            CanteenDemoFrame frame = new CanteenDemoFrame(CanteenRuntime.createDefault());
            frame.setVisible(true);
        });
    }
}
