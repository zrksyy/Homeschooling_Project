package id.edu.homeschool.view.design;

import java.awt.BasicStroke;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import javax.swing.BorderFactory;
import javax.swing.JPasswordField;

/**
 * The password counterpart of {@link ModernTextField}. The text stays masked by default and is never
 * copied into a string, so the secure behaviour of a password field is preserved; only the painted
 * surface changes. A small eye button at the right edge shows or hides the characters while typing.
 */
public class ModernPasswordField extends JPasswordField {

    /** Width of the reserved area that holds the eye button. */
    static final int EYE_AREA = 40;
    private static final char MASK = '•';

    private boolean focused;
    private boolean revealed;

    public ModernPasswordField() {
        setFont(Theme.FONT_13);
        setForeground(Theme.TEXT);
        setCaretColor(Theme.ACCENT);
        setSelectionColor(Theme.alpha(Theme.ACCENT, 45));
        setSelectedTextColor(Theme.TEXT);
        setOpaque(false);
        setEchoChar(MASK);
        setBorder(BorderFactory.createEmptyBorder(0, Theme.SPACE_4, 0, Theme.SPACE_4 + EYE_AREA));
        setPreferredSize(new Dimension(0, Theme.CONTROL_HEIGHT));
        addFocusListener(new FocusListener() {
            @Override public void focusGained(FocusEvent event) { focused = true; repaint(); }
            @Override public void focusLost(FocusEvent event) { focused = false; repaint(); }
        });
        MouseAdapter eye = new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent event) {
                if (inEyeArea(event.getX())) setRevealed(!revealed);
            }

            @Override public void mouseMoved(MouseEvent event) {
                setCursor(inEyeArea(event.getX())
                        ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                        : Cursor.getDefaultCursor());
                setToolTipText(inEyeArea(event.getX())
                        ? (revealed ? "Sembunyikan kata sandi" : "Lihat kata sandi") : null);
            }

            @Override public void mouseExited(MouseEvent event) {
                setCursor(Cursor.getDefaultCursor());
            }
        };
        addMouseListener(eye);
        addMouseMotionListener(eye);
    }

    /** True while the typed characters are shown instead of the mask. */
    public boolean isRevealed() {
        return revealed;
    }

    /** Shows the typed characters (true) or the mask (false). The text itself is not changed. */
    public void setRevealed(boolean value) {
        revealed = value;
        setEchoChar(value ? (char) 0 : MASK);
        setToolTipText(value ? "Sembunyikan kata sandi" : "Lihat kata sandi");
        repaint();
    }

    private boolean inEyeArea(int x) {
        return x >= getWidth() - EYE_AREA;
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        Glass.prepare(g);
        Glass.paintField(g, 0, 0, getWidth(), getHeight(), Theme.RADIUS_SM, focused);
        g.dispose();

        super.paintComponent(graphics);
        paintEye(graphics);
    }

    /** A plain eye outline; a slash is added while the password is visible. */
    private void paintEye(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double cx = getWidth() - EYE_AREA / 2.0;
        double cy = getHeight() / 2.0;
        g.setColor(revealed ? Theme.ACCENT : Theme.TEXT_MUTED);
        g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Ellipse2D.Double(cx - 8, cy - 5, 16, 10));
        g.fill(new Ellipse2D.Double(cx - 2.5, cy - 2.5, 5, 5));
        if (revealed) g.draw(new Line2D.Double(cx - 8, cy + 6, cx + 8, cy - 6));
        g.dispose();
    }
}
