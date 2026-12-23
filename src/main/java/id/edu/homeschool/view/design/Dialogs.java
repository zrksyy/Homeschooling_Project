package id.edu.homeschool.view.design;

import java.awt.Component;
import java.awt.Window;

/** Consistent dialogs for errors, confirmations and read-only information. */
public final class Dialogs {

    private Dialogs() { }

    public static void error(Component parent, String title, String message) {
        GlassDialog.message(parent, title, message, GlassDialog.Kind.ERROR);
    }

    public static void info(Component parent, String title, String message) {
        GlassDialog.message(parent, title, message, GlassDialog.Kind.INFO);
    }

    public static void success(Component parent, String title, String message) {
        GlassDialog.message(parent, title, message, GlassDialog.Kind.SUCCESS);
    }

    public static void warn(Component parent, String title, String message) {
        GlassDialog.message(parent, title, message, GlassDialog.Kind.WARNING);
    }

    public static boolean confirm(Component parent, String title, String message) {
        return GlassDialog.confirm(parent, title, message);
    }

    /** Shows a long, selectable block of text such as a generated invitation code. */
    public static void code(Component parent, String title, String message, String code) {
        GlassDialog.code(parent, title, message, code);
    }

    /**
     * Maps an exception to a message that is safe to show: validation and access messages are
     * written for the user already, everything else becomes one clear sentence with a next step
     * instead of a raw technical detail.
     */
    public static String friendly(Throwable exception) {
        if (exception instanceof IllegalArgumentException || exception instanceof SecurityException
                || exception instanceof IllegalStateException) {
            String message = exception.getMessage();
            if (message != null && !message.isBlank()) return message;
        }
        return "Terjadi kesalahan. Coba lagi; bila tetap gagal, tutup dan buka kembali aplikasi.";
    }

    /** Returns the window that owns the component, used to centre modal dialogs. */
    public static Window owner(Component component) {
        return component == null ? null : javax.swing.SwingUtilities.getWindowAncestor(component);
    }
}
