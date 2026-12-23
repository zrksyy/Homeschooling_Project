package id.edu.homeschool.view.design;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JComponent;

/**
 * A stacked bar that shows how a total splits into up to three segments, such as completed,
 * outstanding and overdue tasks. Each segment has a soft gradient and a faint glow, and a light
 * separator marks where one segment ends and the next begins.
 */
public final class SegmentBar extends JComponent {

    private int[] values = new int[0];
    private Color[][] palettes = new Color[0][];

    public SegmentBar() {
        setOpaque(false);
        setPreferredSize(new Dimension(240, 16));
        setMinimumSize(new Dimension(60, 16));
    }

    /** Sets the segment sizes and their colours; {@code top} and {@code bottom} shade one segment. */
    public void setSegments(int[] values, Color[] tops, Color[] bottoms) {
        if (values == null || tops == null || bottoms == null
                || tops.length < values.length || bottoms.length < values.length) {
            this.values = new int[0];
            this.palettes = new Color[0][];
            repaint();
            return;
        }
        this.values = values.clone();
        this.palettes = new Color[values.length][];
        for (int i = 0; i < values.length; i++) {
            Color top = tops[i] == null ? Theme.ACCENT : tops[i];
            Color bottom = bottoms[i] == null ? top : bottoms[i];
            palettes[i] = new Color[]{top, bottom};
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int arc = Math.max(1, height);
        RoundRectangle2D pill = new RoundRectangle2D.Double(0, 0, width, height, arc, arc);
        g.setColor(Theme.ACCENT_SOFT);
        g.fill(pill);

        int total = 0;
        for (int value : values) total += Math.max(0, value);
        if (total > 0) {
            // Clip every segment to the pill outline and draw plain rectangles inside it, so
            // joins have no rounded notches and the halo cannot spill outside the bar.
            java.awt.Shape previousClip = g.getClip();
            g.clip(pill);
            double x = 0;
            for (int i = 0; i < values.length; i++) {
                int value = Math.max(0, values[i]);
                if (value == 0) continue;
                double segment = width * value / (double) total;
                Color[] palette = palettes[i];
                g.setColor(withAlpha(palette[0], 60));
                g.fill(new java.awt.geom.Rectangle2D.Double(x, 0, segment, height));
                g.setPaint(new GradientPaint(0, 0, palette[0], 0, height, palette[1]));
                g.fill(new java.awt.geom.Rectangle2D.Double(x, 0, segment, height));
                x += segment;
                if (x < width) {
                    // Separator from the theme surface colour: visible in light and dark mode.
                    g.setColor(withAlpha(Theme.over(Theme.SURFACE, Theme.TABLE_BASE), 170));
                    g.fillRect((int) Math.round(x) - 1, 2, 2, Math.max(0, height - 4));
                }
            }
            g.setClip(previousClip);
        }
        g.dispose();
    }

    private static Color withAlpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }
}
