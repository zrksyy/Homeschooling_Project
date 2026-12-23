package id.edu.homeschool.view.design;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import javax.swing.BorderFactory;
import javax.swing.JTextArea;

/**
 * The multi line counterpart of {@link ModernTextField}.
 *
 * <p>The previous text area used the translucent field colour as its background while staying
 * opaque. Swing then paints that colour over whatever is already on screen, so every typed
 * character was drawn on top of the old text and the content turned into an unreadable smear.
 * This area is transparent and paints the glass field itself, exactly like the single line input.</p>
 */
public final class ModernTextArea extends JTextArea {

    private boolean focused;

    public ModernTextArea(String value) {
        super(value);
        setFont(Theme.FONT_13);
        setForeground(Theme.TEXT);
        setCaretColor(Theme.ACCENT);
        setSelectionColor(Theme.alpha(Theme.ACCENT, 70));
        setSelectedTextColor(Theme.TEXT);
        setLineWrap(true);
        setWrapStyleWord(true);
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(9, 12, 9, 12));
        addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent event) { focused = true; repaint(); }
            @Override public void focusLost(FocusEvent event) { focused = false; repaint(); }
        });
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        Glass.prepare(g);
        Glass.paintField(g, 0, 0, getWidth(), getHeight(), Theme.RADIUS_SM, focused);
        g.dispose();
        super.paintComponent(graphics);
    }
}
