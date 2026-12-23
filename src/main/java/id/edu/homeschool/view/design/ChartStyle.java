package id.edu.homeschool.view.design;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/**
 * Shared drawing helpers for the charts, so every chart uses the same grid, glow, gradients and
 * value labels in both the light and the dark palette.
 */
public final class ChartStyle {

    private ChartStyle() { }

    /** Anti-aliased painting with readable text, used at the start of every chart paint. */
    public static void prepare(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    /** A dashed horizontal guide line, quieter than a solid rule. */
    public static void guide(Graphics2D g, int left, int right, int y) {
        g.setColor(Theme.alpha(Theme.BORDER, Theme.DARK ? 90 : 170));
        g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 4f}, 0f));
        g.drawLine(left, y, right, y);
        g.setStroke(new BasicStroke(1f));
    }

    /** The accent gradient used by the bars: light at the top, deeper at the bottom. */
    public static GradientPaint barGradient(int top, int bottom) {
        return barGradient(top, bottom, 255);
    }

    /** The same gradient with an opacity, used to dim the bars that are not under the pointer. */
    public static GradientPaint barGradient(int top, int bottom, int alpha) {
        return new GradientPaint(0, top, Theme.alpha(Theme.ACCENT_TOP, alpha), 0, bottom,
                Theme.alpha(Theme.ACCENT_BOTTOM, alpha));
    }

    /** A soft halo behind a rounded shape; it gives bars and dots a light, floating feel. */
    public static void glow(Graphics2D g, int x, int y, int width, int height, int arc, Color color) {
        Color halo = Theme.alpha(color, Theme.DARK ? 46 : 36);
        g.setColor(halo);
        g.fill(new RoundRectangle2D.Double(x - 3, y - 2, width + 6, height + 4, arc + 6, arc + 6));
    }

    /** A rounded value label drawn on a surface pill, readable on both palettes. */
    public static void pill(Graphics2D g, String text, int centerX, int baselineY, int chartWidth) {
        java.awt.FontMetrics metrics = g.getFontMetrics();
        int width = metrics.stringWidth(text) + Theme.SPACE_3 * 2;
        int height = metrics.getHeight() + 4;
        // Keep the label inside the chart even when its point sits on the left or right edge.
        int x = Math.max(0, Math.min(chartWidth - width, centerX - width / 2));
        int y = baselineY - metrics.getAscent() - 2;
        g.setColor(Theme.GLASS_SOLID);
        g.fillRoundRect(x, y, width, height, height, height);
        g.setColor(Theme.alpha(Theme.BORDER_STRONG, 180));
        g.drawRoundRect(x, y, width, height, height, height);
        g.setColor(Theme.TEXT);
        g.drawString(text, x + Theme.SPACE_3, baselineY);
    }

    /**
     * A smooth curve through the points (a monotone Bézier spline in its simplest form), plus a
     * gradient area under it that fades to the baseline.
     */
    public static GeneralPath smoothPath(List<java.awt.Point> points) {
        GeneralPath path = new GeneralPath();
        if (points.isEmpty()) return path;
        java.awt.Point first = points.getFirst();
        path.moveTo(first.x, first.y);
        for (int index = 1; index < points.size(); index++) {
            java.awt.Point previous = points.get(index - 1);
            java.awt.Point current = points.get(index);
            double middle = (previous.x + current.x) / 2.0;
            path.append(new CubicCurve2D.Double(previous.x, previous.y, middle, previous.y,
                    middle, current.y, current.x, current.y), true);
        }
        return path;
    }

    /** The area between the curve and the baseline, filled with a fading accent gradient. */
    public static void areaUnder(Graphics2D g, GeneralPath curve, List<java.awt.Point> points, int baseline,
            int top) {
        if (points.isEmpty()) return;
        GeneralPath area = new GeneralPath(curve);
        area.lineTo(points.getLast().x, baseline);
        area.lineTo(points.getFirst().x, baseline);
        area.closePath();
        g.setPaint(new GradientPaint(0, top, Theme.alpha(Theme.ACCENT, Theme.DARK ? 90 : 70), 0, baseline,
                Theme.alpha(Theme.ACCENT, 0)));
        g.fill(area);
    }
}
