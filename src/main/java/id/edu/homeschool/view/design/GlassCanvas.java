package id.edu.homeschool.view.design;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;

/**
 * The application background: a soft ice-blue to lavender gradient with gentle blooms.
 *
 * <p>The background is rendered once per size into an image and then copied on every repaint.
 * Before, five radial gradients, a curve and a vignette were recalculated on each repaint, which
 * happened on every mouse move over a table and on every page change.</p>
 */
public final class GlassCanvas extends JPanel {

    private BufferedImage cache;

    /** Forgets the painted background so the next paint uses the current palette. */
    public void invalidateCache() {
        cache = null;
    }
    private int cacheWidth;
    private int cacheHeight;

    public GlassCanvas() {
        setOpaque(true);
        setBackground(Theme.CANVAS_TOP);
    }

    @Override protected void paintComponent(Graphics graphics) {
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;
        if (cache == null || cacheWidth != width || cacheHeight != height) {
            cache = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D buffer = cache.createGraphics();
            Glass.prepare(buffer);
            Glass.paintCanvas(buffer, width, height);
            buffer.dispose();
            cacheWidth = width;
            cacheHeight = height;
        }
        graphics.drawImage(cache, 0, 0, null);
    }
}
