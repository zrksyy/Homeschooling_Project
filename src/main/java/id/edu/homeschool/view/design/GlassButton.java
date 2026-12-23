package id.edu.homeschool.view.design;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JButton;

/**
 * A button that paints its own glass surface. Swing's own button rendering cannot produce the
 * translucent layered look, so every button in the application is drawn by this class and the
 * look and feel never changes the appearance.
 */
public final class GlassButton extends JButton {

    private final Ui.Variant variant;
    private boolean hover;
    private boolean pressed;

    GlassButton(String text, Ui.Variant variant) {
        super(text);
        this.variant = variant;
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setMargin(new Insets(0, 0, 0, 0));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent event) { hover = true; repaint(); }
            @Override public void mouseExited(MouseEvent event) { hover = false; pressed = false; repaint(); }
            @Override public void mousePressed(MouseEvent event) { pressed = true; repaint(); }
            @Override public void mouseReleased(MouseEvent event) { pressed = false; repaint(); }
        });
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        Glass.prepare(g);
        int width = getWidth();
        int height = getHeight();
        int radius = Theme.RADIUS_SM;

        if (variant == Ui.Variant.PRIMARY) {
            if (!isEnabled()) {
                Glass.paintSurface(g, 0, 0, width, height, radius,
                        Theme.DARK ? Theme.alpha(Color.WHITE, 10) : new Color(226, 232, 240),
                        Theme.alpha(Theme.BORDER, 150), false);
            } else {
                // A wide, soft accent glow lifts the primary action off the glass.
                if (!pressed) {
                    g.setColor(Theme.alpha(Theme.GLOW, hover ? 90 : 60));
                    g.fillRoundRect(1, 3, width - 2, height - 2, radius, radius);
                    g.setColor(Theme.alpha(Theme.ACCENT, hover ? 40 : 24));
                    g.fillRoundRect(2, 6, width - 4, height - 4, radius, radius);
                }

                Color top = pressed ? Theme.ACCENT_PRESSED
                        : hover ? Theme.ACCENT_HOVER : Theme.ACCENT_TOP;
                Color bottom = pressed ? Theme.darken(Theme.ACCENT_BOTTOM, 0.10f)
                        : hover ? Theme.ACCENT : Theme.ACCENT_BOTTOM;
                RoundRectangle2D shape = new RoundRectangle2D.Float(0, 0, width, height, radius, radius);
                g.setPaint(new java.awt.GradientPaint(0, 0, top, 0, height, bottom));
                g.fill(shape);

                // Luminous rim and a specular line along the very top.
                g.setColor(Theme.alpha(Color.WHITE, hover ? 130 : 100));
                g.setStroke(new BasicStroke(1f));
                g.draw(shape);
                g.setColor(Theme.alpha(Color.WHITE, hover ? 190 : 150));
                g.drawLine(radius / 2, 1, width - radius / 2, 1);
            }
        } else if (variant == Ui.Variant.SECONDARY) {
            Color body;
            Color edge;
            if (!isEnabled()) {
                body = Theme.DARK ? Theme.alpha(Color.WHITE, 8) : Theme.alpha(Color.WHITE, 120);
                edge = Theme.alpha(Theme.BORDER, 120);
            } else if (pressed) {
                body = Theme.DARK ? Theme.GLASS_STRONG : new Color(0xE0, 0xE7, 0xFF);
                edge = Theme.ACCENT_BORDER;
            } else if (hover) {
                body = Theme.DARK ? Theme.GLASS_HOVER : Theme.alpha(Theme.ACCENT_SOFT, 245);
                edge = Theme.ACCENT_BORDER;
            } else {
                body = Theme.DARK ? Theme.GLASS : Theme.alpha(Color.WHITE, 230);
                edge = Theme.alpha(Theme.BORDER, 220);
            }
            Glass.paintSurface(g, 0, 0, width, height, radius, body, edge, hover && !pressed);
        } else if (variant == Ui.Variant.DANGER) {
            Color body;
            Color edge;
            if (!isEnabled()) {
                body = Theme.DARK ? Theme.alpha(Color.WHITE, 8) : Theme.alpha(Color.WHITE, 120);
                edge = Theme.alpha(Theme.BORDER, 120);
            } else {
                body = pressed ? Theme.alpha(Theme.DANGER, 60)
                        : hover ? Theme.alpha(Theme.DANGER, 42) : Theme.DANGER_SOFT;
                edge = hover ? Theme.alpha(Theme.DANGER, 200) : Theme.DANGER_BORDER;
            }
            Glass.paintSurface(g, 0, 0, width, height, radius, body, edge, false);
        } else {
            // Ghost and link variants stay flat so they do not compete with the primary action.
            if (hover || pressed) {
                Color body = variant == Ui.Variant.LINK
                        ? Theme.alpha(Theme.ACCENT, 34)
                        : Theme.alpha(Theme.ACCENT, 22);
                g.setColor(body);
                g.fillRoundRect(0, 0, width, height, radius, radius);
            }
        }

        // A visible ring marks the control that owns the keyboard focus.
        if (isFocusable() && hasFocus()) {
            g.setColor(Theme.alpha(Theme.FOCUS, 200));
            g.setStroke(new BasicStroke(2f));
            g.drawRoundRect(2, 2, width - 5, height - 5, radius - 2, radius - 2);
        }

        g.setFont(variant == Ui.Variant.PRIMARY ? Theme.FONT_13_BOLD : getFont());
        g.setColor(foregroundFor());
        FontMetrics metrics = g.getFontMetrics();
        int textWidth = metrics.stringWidth(getText());
        int textY = (height + metrics.getAscent() - metrics.getDescent()) / 2;
        g.drawString(getText(), Math.max(0, (width - textWidth) / 2), textY);
        g.dispose();
    }

    private Color foregroundFor() {
        if (!isEnabled()) return Theme.TEXT_SUBTLE;
        return switch (variant) {
            case PRIMARY -> Theme.TEXT_ON_ACCENT;
            case SECONDARY -> Theme.TEXT;
            case GHOST -> Theme.TEXT_MUTED;
            case LINK -> Theme.DARK ? Theme.ACCENT_LAVENDER : Theme.ACCENT;
            case DANGER -> Theme.DANGER;
        };
    }

    /** Sizes the button to its label so the layout stays predictable and comfortable. */
    void applyPreferredSize() {
        FontMetrics metrics = getFontMetrics(variant == Ui.Variant.PRIMARY ? Theme.FONT_13_BOLD : getFont());
        int width = metrics.stringWidth(getText()) + Theme.SPACE_5 * 2;
        setPreferredSize(new Dimension(Math.max(width, 76), Theme.CONTROL_HEIGHT));
    }
}
