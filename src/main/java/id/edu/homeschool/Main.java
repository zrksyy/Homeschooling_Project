package id.edu.homeschool;

import id.edu.homeschool.dao.ApplicationDaos;
import id.edu.homeschool.service.AuthService;
import id.edu.homeschool.service.ConnectionService;
import id.edu.homeschool.service.DemoDataService;
import id.edu.homeschool.service.LearningService;
import id.edu.homeschool.service.LearningWorkspaceService;
import id.edu.homeschool.service.SessionRegistry;
import id.edu.homeschool.view.MainFrame;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.JOptionPane;

/** Entry point of the Personal Homeschooling Learning System. */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        // The database, the password hashing of the demo accounts and the sample curriculum are
        // prepared on this thread. Doing that work inside the event thread froze the application
        // before the first window could even be painted.
        ApplicationDaos daos;
        try {
            daos = ApplicationDaos.inDefaultLocation();
        } catch (RuntimeException exception) {
            String message = exception.getMessage();
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "Aplikasi tidak dapat memulai penyimpanan SQLite. "
                    + message + "\nData JSON asli tidak dihapus.",
                    "Gagal memulai aplikasi", JOptionPane.ERROR_MESSAGE));
            return;
        }
        SessionRegistry sessions = new SessionRegistry(daos.accounts());
        AuthService authentication = new AuthService(daos.accounts(), sessions);
        ConnectionService connections = new ConnectionService(daos.accounts(), daos.invitations(),
                daos.connectionRequests(), daos.connections(), sessions);
        LearningWorkspaceService learning = new LearningWorkspaceService(daos, sessions);
        DemoDataService demo = new DemoDataService(daos, authentication, connections, learning);
        // The sample curriculum is only created when the stores are still empty.
        demo.seedIfNeeded();

        SwingUtilities.invokeLater(() -> {
            applyLookAndFeel();
            new MainFrame(authentication, connections, learning, new LearningService(daos), demo)
                    .setVisible(true);
        });
    }

    /**
     * The application paints its own glass surfaces, so it is pinned to the cross-platform look and
     * feel. The native one (Windows, GTK, macOS) draws table headers, scroll bars, tooltips and
     * text areas in the platform colours, which clashed with the dark theme and differed per
     * operating system.
     */
    private static void applyLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception exception) {
            // Swing memakai tampilan default jika tema tidak tersedia.
        }
        // The shared defaults align the parts that are painted by the platform with the theme.
        id.edu.homeschool.view.design.LookAndFeel.apply();
    }
}
