package id.edu.homeschool.view.design;

import javax.swing.JButton;

/**
 * The light and dark mode switch. Pressing it saves the new palette and asks the window to build
 * itself again, because every page takes its colours when it is created.
 */
public final class ThemeToggle {

    private static Runnable rebuild = () -> { };

    private ThemeToggle() { }

    /** The window registers the action that rebuilds its content with the new palette. */
    public static void onSwitch(Runnable action) {
        rebuild = action == null ? () -> { } : action;
    }

    /** A button that shows the mode it switches to. */
    public static JButton create() {
        JButton button = Ui.button(Theme.DARK ? "Mode terang" : "Mode gelap", Ui.Variant.SECONDARY);
        button.setToolTipText("Ganti antara tampilan gelap dan terang");
        button.addActionListener(event -> {
            Theme.setDark(!Theme.DARK);
            rebuild.run();
        });
        return button;
    }
}
