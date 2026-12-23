package id.edu.homeschool.view.design;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.RadialGradientPaint;

/**
 * Central painting helpers for the Liquid Glass look. Every translucent surface in the
 * application is drawn through this class so the rim light, refraction gradient, hairline edge
 * and diffused shadow stay consistent instead of being re-implemented on every screen.
 *
 * <p>The frost is a convincing approximation rather than a real backdrop blur: Swing has no
 * dependable backdrop filter, and blurring the window on every repaint would be far too
 * expensive. Instead a translucent body, a soft vertical refraction gradient, a luminous top
 * rim and a diffused multi-layer shadow reproduce the depth of layered glass at a fraction of
 * the cost. Both the dark and the light palette are painted by the same code path; only the
 * token values differ.</p>
 */
public final class Glass {

    private Glass() { }

    /** Applies the anti-aliasing hints used by every glass painter. */
    public static void prepare(Graphics2D graphics) {
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    /**
     * Paints a floating frosted surface: diffused multi-layer shadow, translucent body,
     * refraction gradient, luminous hairline edge and a specular highlight along the top of the
     * shape.
     */
    public static void paintSurface(Graphics2D graphics, int x, int y, int width, int height, int radius,
            Color fill, Color outline, boolean shadow) {
        if (width <= 0 || height <= 0) return;
        RoundRectangle2D shape = new RoundRectangle2D.Float(x, y, width, height, radius, radius);

        if (shadow) paintShadow(graphics, x, y, width, height, radius);

        // Liquid-glass refraction: the upper third catches the ambient light, the base settles
        // into a slightly denser tone. Dark glass brightens towards the rim, light glass towards
        // white, so one gradient definition serves both palettes.
        Color top = Theme.DARK ? Theme.lighten(fill, 0.12f) : Theme.lighten(fill, 0.22f);
        Color bottom = Theme.DARK ? Theme.darken(fill, 0.10f) : Theme.darken(fill, 0.02f);
        graphics.setPaint(new GradientPaint(x, y, top, x, y + height, bottom));
        graphics.fill(shape);

        if (Theme.DARK) {
            // Inner ambient occlusion at the base of the pane gives the slab physical thickness.
            graphics.setColor(Theme.alpha(new Color(0, 0, 0), 34));
            graphics.setStroke(new BasicStroke(1f));
            graphics.draw(new RoundRectangle2D.Float(x + 1f, y + height - 2f, width - 2f, 1f,
                    radius, radius));
        }

        if (outline != null) {
            graphics.setColor(outline);
            graphics.setStroke(new BasicStroke(1f));
            graphics.draw(shape);
        }
        paintHighlight(graphics, x, y, width, height, radius);
    }

    /** Paints a soft, multi-tier ambient shadow so the glass surface appears to float with depth. */
    private static void paintShadow(Graphics2D graphics, int x, int y, int width, int height, int radius) {
        if (Theme.DARK) {
            graphics.setColor(Theme.alpha(Theme.SHADOW, 26));
            graphics.fill(new RoundRectangle2D.Float(x, y + 2, width, height, radius, radius));
            graphics.setColor(Theme.alpha(Theme.SHADOW, 34));
            graphics.fill(new RoundRectangle2D.Float(x - 1, y + 5, width + 2, height, radius, radius));
            graphics.setColor(Theme.alpha(Theme.SHADOW, 30));
            graphics.fill(new RoundRectangle2D.Float(x - 3, y + 10, width + 6, height, radius, radius));
            graphics.setColor(Theme.alpha(Theme.SHADOW, 18));
            graphics.fill(new RoundRectangle2D.Float(x - 6, y + 18, width + 12, height, radius, radius));
            return;
        }
        graphics.setColor(Theme.alpha(Theme.SHADOW, 10));
        graphics.fill(new RoundRectangle2D.Float(x, y + 1, width, height, radius, radius));
        graphics.setColor(Theme.alpha(Theme.SHADOW, 16));
        graphics.fill(new RoundRectangle2D.Float(x, y + 3, width, height, radius, radius));
        graphics.setColor(Theme.alpha(Theme.SHADOW, 18));
        graphics.fill(new RoundRectangle2D.Float(x, y + 6, width, height, radius, radius));
        graphics.setColor(Theme.alpha(Theme.SHADOW, 12));
        graphics.fill(new RoundRectangle2D.Float(x, y + 10, width, height, radius, radius));
    }

    /** Draws the luminous specular reflection along the upper rim of the glass. */
    private static void paintHighlight(Graphics2D graphics, int x, int y, int width, int height, int radius) {
        if (height < 6) return;
        int inset = Math.max(3, radius / 2);

        // Inner luminous rim: strong on the top edge, almost gone at the base.
        graphics.setPaint(new GradientPaint(x, y, Theme.GLASS_EDGE, x, y + height,
                Theme.alpha(Theme.GLASS_EDGE, Math.max(0, Theme.GLASS_EDGE.getAlpha() / 3))));
        graphics.setStroke(new BasicStroke(1f));
        graphics.draw(new RoundRectangle2D.Float(x + 0.5f, y + 0.5f, width - 1f, height - 1f,
                radius, radius));

        // Specular top reflection with a horizontal falloff towards the right.
        int sheen = Theme.DARK ? 130 : 220;
        GradientPaint highlight = new GradientPaint(
                x + inset, y + 1, Theme.alpha(Color.WHITE, sheen),
                x + width - inset, y + 1, Theme.alpha(Color.WHITE, Theme.DARK ? 40 : 90));
        graphics.setPaint(highlight);
        graphics.drawLine(x + inset, y + 1, x + width - inset, y + 1);

        // Soft secondary highlight just beneath the top edge.
        if (height > 16) {
            graphics.setColor(Theme.alpha(Color.WHITE, Theme.DARK ? 26 : 45));
            graphics.drawLine(x + inset + 2, y + 2, x + width - inset - 2, y + 2);
        }
    }

    /**
     * Paints the application background: a deep cinematic gradient lit by broad indigo, violet
     * and cyan blooms, closed with a soft vignette and a slow refraction wave. The composition is
     * deliberately low contrast so the glass surfaces above it stay readable.
     */
    public static void paintCanvas(Graphics2D graphics, int width, int height) {
        if (width <= 0 || height <= 0) return;
        graphics.setPaint(new GradientPaint(0, 0, Theme.CANVAS_TOP, 0, height, Theme.CANVAS_BOTTOM));
        graphics.fillRect(0, 0, width, height);

        float maxDim = Math.max(width, height);
        paintBloom(graphics, width * 0.06f, height * 0.02f, maxDim * 0.50f, Theme.CANVAS_GLOW_A);
        paintBloom(graphics, width * 0.95f, height * 0.06f, maxDim * 0.46f, Theme.CANVAS_GLOW_B);
        paintBloom(graphics, width * 0.50f, height * 1.02f, maxDim * 0.44f, Theme.CANVAS_GLOW_C);
        paintBloom(graphics, width * 0.86f, height * 0.74f, maxDim * 0.34f, Theme.CANVAS_GLOW_B);
        paintBloom(graphics, width * 0.18f, height * 0.82f, maxDim * 0.30f, Theme.CANVAS_GLOW_A);

        paintRefractionCurve(graphics, width, height);
        paintVignette(graphics, width, height);
    }

    /** A very subtle ambient liquid wave that adds glass depth without distracting. */
    private static void paintRefractionCurve(Graphics2D graphics, int width, int height) {
        if (width < 200 || height < 200) return;
        Path2D wave = new Path2D.Float();
        wave.moveTo(-50, height * 0.25f);
        wave.curveTo(width * 0.35f, height * 0.12f, width * 0.65f, height * 0.42f, width + 50, height * 0.28f);
        int alpha = Theme.DARK ? 20 : 14;
        graphics.setPaint(new GradientPaint(0, 0, Theme.alpha(Theme.ACCENT, alpha),
                width, height * 0.35f, Theme.alpha(Theme.ACCENT_LAVENDER, alpha)));
        graphics.setStroke(new BasicStroke(56f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.draw(wave);
    }

    /** Softens the window edges so the eye stays on the content in the centre. */
    private static void paintVignette(Graphics2D graphics, int width, int height) {
        if (width < 120 || height < 120) return;
        float radius = Math.max(width, height) * 0.78f;
        Point2D centre = new Point2D.Float(width / 2f, height * 0.46f);
        RadialGradientPaint vignette = new RadialGradientPaint(centre, radius,
                new float[]{0.45f, 1f},
                new Color[]{Theme.alpha(Theme.CANVAS_VIGNETTE, 0), Theme.CANVAS_VIGNETTE});
        graphics.setPaint(vignette);
        graphics.fillRect(0, 0, width, height);
    }

    /** Paints one soft radial bloom used to give the canvas depth. */
    private static void paintBloom(Graphics2D graphics, float centerX, float centerY, float radius, Color color) {
        if (radius <= 1) return;
        Point2D center = new Point2D.Float(centerX, centerY);
        graphics.setPaint(new RadialGradientPaint(center, radius, new float[]{0f, 0.55f, 1f},
                new Color[]{Theme.alpha(color, color.getAlpha()), Theme.alpha(color, color.getAlpha() / 3),
                        Theme.alpha(color, 0)}));
        graphics.fill(new Ellipse2D.Float(centerX - radius, centerY - radius, radius * 2, radius * 2));
    }

    /** Paints a translucent header band that fades into the canvas, used by the top bar. */
    public static void paintHeaderBand(Graphics2D graphics, int width, int height) {
        graphics.setPaint(new GradientPaint(0, 0, Theme.alpha(Theme.GLASS_SOLID, 235), 0, height,
                Theme.alpha(Theme.GLASS_SOLID, 120)));
        graphics.fillRect(0, 0, width, height);
        graphics.setColor(Theme.alpha(Theme.GLASS_OUTLINE, 180));
        graphics.fillRect(0, height - 1, width, 1);
    }

    /**
     * Paints the body of an input field. The focused state is marked by a ring around the
     * surface instead of a colour fill, so the text always keeps the same contrast.
     */
    public static void paintField(Graphics2D graphics, int x, int y, int width, int height, int radius,
            boolean focused) {
        if (width <= 0 || height <= 0) return;
        RoundRectangle2D shape = new RoundRectangle2D.Float(x, y, width, height, radius, radius);

        // Refraction gradient across the field body keeps it feeling like part of the glass.
        Color body = focused ? Theme.FIELD_FOCUS : Theme.FIELD;
        graphics.setPaint(new GradientPaint(x, y, Theme.DARK ? Theme.lighten(body, 0.06f) : body,
                x, y + height, Theme.DARK ? Theme.darken(body, 0.08f) : Theme.darken(body, 0.02f)));
        graphics.fill(shape);

        if (focused) {
            // A soft glowing halo outside the surface followed by a crisp ring.
            graphics.setColor(Theme.alpha(Theme.FOCUS, Theme.DARK ? 58 : 42));
            graphics.setStroke(new BasicStroke(3.4f));
            graphics.drawRoundRect(x - 1, y - 1, width + 2, height + 2, radius + 2, radius + 2);
            graphics.setColor(Theme.alpha(Theme.FOCUS, 220));
            graphics.setStroke(new BasicStroke(1.5f));
            graphics.drawRoundRect(x, y, width - 1, height - 1, radius, radius);
        } else {
            graphics.setColor(Theme.alpha(Theme.BORDER, 220));
            graphics.setStroke(new BasicStroke(1f));
            graphics.draw(shape);

            // Subtle top highlight for glass feel.
            graphics.setColor(Theme.alpha(Color.WHITE, Theme.DARK ? 34 : 180));
            graphics.drawLine(x + radius / 2, y + 1, x + width - radius / 2, y + 1);
        }
    }
}
