/**
 * ES234317-Algorithm and Data Structures
 * Semester Ganjil, 2026/2027
 * Group Capstone Project
 * Group #1 - DeGaYu
 * 1 - 5026251164 - Desanda Verdely Yulisar (mrpupperfish)
 * 2 - 5026251050 - Yusuf Adji Pamungkas (Mradjp)
 * 3 - 5026251114 - Galang Dharma Wibisono (RegentArcher524)
 */

package maze;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.Transparency;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/**
 * A self-drawn button (no JButton). Supports default, hover, pressed,
 * keyboard-focus and
 * active states, each eased over a few frames so state changes never "pop".
 */
public final class UIButton {
    public enum Style {
        /** Filled accent button. Use once per screen for the main action. */
        PRIMARY,
        /** Quiet glass button for secondary actions. */
        SECONDARY,
        /**
         * Text-only option inside a segmented control (the track draws the active
         * pill).
         */
        SEGMENT,
        /** Tiny keyboard keycap used in the footer legend. */
        KEYCAP
    }

    private String label;
    private final String shortcut;
    private final Style style;
    private final Runnable action;
    private Color iconColor;

    public final Rectangle2D.Double bounds = new Rectangle2D.Double();
    private boolean hovered, pressed, focused, active, visible = true;
    private double hoverAnim, pressAnim, focusAnim, activeAnim, flashAnim;

    // Cache sprite untuk kondisi tombol diam agar tidak membuat
    // GradientPaint/Stroke tiap frame.
    private static final int CACHE_PAD = 12;
    private BufferedImage cache;
    private int cacheW = -1, cacheH = -1, cacheScaleKey = -1, cacheTheme = -1, cacheFlags = -1;
    private String cacheLabel;
    private Color cacheIcon;

    public UIButton(String label, String shortcut, Style style, Runnable action) {
        this.label = label;
        this.shortcut = shortcut;
        this.style = style;
        this.action = action;
    }

    // ------------------------------------------------------------------ state
    public void setLabel(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public void setIconColor(Color c) {
        this.iconColor = c;
    }

    public void setHovered(boolean v) {
        hovered = v;
    }

    public void setPressed(boolean v) {
        pressed = v;
    }

    public void setFocused(boolean v) {
        focused = v;
    }

    public boolean isFocused() {
        return focused;
    }

    public void setActive(boolean v) {
        active = v;
    }

    public boolean isActive() {
        return active;
    }

    public void setVisible(boolean v) {
        visible = v;
    }

    public boolean isVisible() {
        return visible;
    }

    public Style style() {
        return style;
    }

    /** Brief pressed flash, used when the matching keyboard key is pressed. */
    public void flash() {
        flashAnim = 1;
    }

    public boolean contains(Point2D p) {
        return visible && bounds.contains(p);
    }

    public void fire() {
        flash();
        if (action != null)
            action.run();
    }

    public void update(double dt) {
        hoverAnim = snap(Theme.approach(hoverAnim, hovered ? 1 : 0, 18, dt));
        pressAnim = snap(Theme.approach(pressAnim, pressed ? 1 : 0, 30, dt));
        focusAnim = snap(Theme.approach(focusAnim, focused ? 1 : 0, 16, dt));
        activeAnim = snap(Theme.approach(activeAnim, active ? 1 : 0, 14, dt));
        flashAnim = Math.max(0, flashAnim - dt * 5);
    }

    private static double snap(double v) {
        if (v < 0.004)
            return 0;
        if (v > 0.996)
            return 1;
        return v;
    }

    private boolean isSettled() {
        return (hoverAnim == 0 || hoverAnim == 1)
                && (pressAnim == 0 || pressAnim == 1)
                && (focusAnim == 0 || focusAnim == 1)
                && (activeAnim == (active ? 1 : 0))
                && flashAnim == 0;
    }

    // ------------------------------------------------------------------ sizing
    public double preferredWidth(Graphics2D g) {
        return switch (style) {
            case KEYCAP -> Math.max(22, g.getFontMetrics(Theme.KEYCAP).stringWidth(label) + 12);
            case SEGMENT -> g.getFontMetrics(Theme.SEGMENT).stringWidth(label) + 30;
            default -> {
                double w = g.getFontMetrics(Theme.BUTTON).stringWidth(label) + 32;
                if (shortcut != null)
                    w += 8 + keyBadgeWidth(g);
                if (iconColor != null)
                    w += 14;
                yield w;
            }
        };
    }

    private double keyBadgeWidth(Graphics2D g) {
        return Math.max(18, g.getFontMetrics(Theme.KEYCAP).stringWidth(shortcut) + 10);
    }

    // ------------------------------------------------------------------ painting
    public void paint(Graphics2D g) {
        if (!visible || bounds.width <= 0 || bounds.height <= 0)
            return;
        if (isSettled()) {
            int bw = (int) Math.ceil(bounds.width);
            int bh = (int) Math.ceil(bounds.height);
            double scale = Math.max(1.0, g.getTransform().getScaleX());
            int scaleKey = (int) Math.round(scale * 100);
            int flags = (hoverAnim == 1 ? 1 : 0) | (pressAnim == 1 ? 2 : 0)
                    | (focusAnim == 1 ? 4 : 0) | (active ? 8 : 0);
            int tv = Theme.themeVersion();
            if (cache == null || bw != cacheW || bh != cacheH || scaleKey != cacheScaleKey
                    || tv != cacheTheme || flags != cacheFlags
                    || !label.equals(cacheLabel) || cacheIcon != iconColor) {
                cacheW = bw;
                cacheH = bh;
                cacheScaleKey = scaleKey;
                cacheTheme = tv;
                cacheFlags = flags;
                cacheLabel = label;
                cacheIcon = iconColor;
                int lw = bw + CACHE_PAD * 2;
                int lh = bh + CACHE_PAD * 2;
                cache = Theme.compatibleImage(g.getDeviceConfiguration(),
                        (int) Math.ceil(lw * scale), (int) Math.ceil(lh * scale), Transparency.TRANSLUCENT);
                Graphics2D cg = cache.createGraphics();
                Theme.quality(cg);
                cg.scale(scale, scale);
                cg.translate(CACHE_PAD - bounds.x, CACHE_PAD - bounds.y);
                paintDirect(cg);
                cg.dispose();
            }
            g.drawImage(cache, (int) Math.round(bounds.x) - CACHE_PAD, (int) Math.round(bounds.y) - CACHE_PAD,
                    bw + CACHE_PAD * 2, bh + CACHE_PAD * 2, null);
            return;
        }
        paintDirect(g);
    }

    private void paintDirect(Graphics2D g) {
        double press = Math.max(pressAnim, flashAnim);
        switch (style) {
            case PRIMARY -> paintPrimary(g, press);
            case SECONDARY -> paintSecondary(g, press);
            case SEGMENT -> paintSegment(g);
            case KEYCAP -> paintKeycap(g, press);
        }
        if (focusAnim > 0.02) {
            double grow = 3 + 2 * (1 - focusAnim);
            g.setStroke(Theme.STROKE_2);
            g.setColor(Theme.alpha(Theme.ACCENT, (int) (210 * focusAnim)));
            double r = radius() + grow * 2;
            g.draw(new RoundRectangle2D.Double(bounds.x - grow, bounds.y - grow,
                    bounds.width + grow * 2, bounds.height + grow * 2, r, r));
        }
    }

    private double radius() {
        return style == Style.KEYCAP ? Theme.RADIUS_KEYCAP + 1 : Theme.RADIUS_BUTTON + 3;
    }

    private RoundRectangle2D shape(double dy) {
        return new RoundRectangle2D.Double(bounds.x, bounds.y + dy, bounds.width, bounds.height, radius(), radius());
    }

    private void paintPrimary(Graphics2D g0, double press) {
        Graphics2D g = (Graphics2D) g0.create();
        double s = 1.0 + 0.020 * hoverAnim - 0.022 * press;
        double cx = bounds.getCenterX();
        double cy = bounds.getCenterY();
        g.translate(cx, cy);
        g.scale(s, s);
        g.translate(-cx, -cy);

        double skirt = 3.5;
        double dy = press * 2.8 - hoverAnim * 0.6;
        double rad = radius();

        // Soft drop shadow + luminous accent hover bloom.
        g.setColor(new Color(0, 0, 0, (int) (115 - 35 * press)));
        g.fill(new RoundRectangle2D.Double(bounds.x, bounds.y + skirt + 2.5, bounds.width, bounds.height, rad, rad));
        for (int i = 4; i >= 1; i--) {
            double grow = i * 2.3;
            g.setColor(Theme.alpha(Theme.ACCENT, (int) ((11 + 16 * hoverAnim) / i)));
            g.fill(new RoundRectangle2D.Double(bounds.x - grow, bounds.y + dy - grow + 2, bounds.width + grow * 2,
                    bounds.height + grow * 2, rad + grow * 1.6, rad + grow * 1.6));
        }

        // Tactile extruded 3D bottom lip.
        Color baseColor = Theme.mix(Theme.ACCENT_DEEP, Color.BLACK, 0.34);
        g.setColor(baseColor);
        g.fill(new RoundRectangle2D.Double(bounds.x, bounds.y + skirt, bounds.width, bounds.height, rad, rad));

        // Main rounded satin cap gradient.
        RoundRectangle2D face = shape(dy);
        Color top = Theme.mix(Theme.ACCENT, Color.WHITE, 0.16 + 0.12 * hoverAnim);
        Color bottom = Theme.mix(Theme.mix(Theme.ACCENT, Theme.ACCENT_DEEP, 0.56), Color.BLACK, 0.16 * press);
        g.setPaint(new GradientPaint(0, (float) (bounds.y + dy), top, 0, (float) (bounds.getMaxY() + dy), bottom));
        g.fill(face);

        // Soft upper cartoon-realistic glossy highlight band.
        Shape oldClip = g.getClip();
        g.clip(face);
        g.setPaint(new GradientPaint(0, (float) (bounds.y + dy), new Color(255, 255, 255, (int) (78 + 26 * hoverAnim)),
                0, (float) (bounds.y + dy + bounds.height * 0.48), new Color(255, 255, 255, 8)));
        g.fill(new RoundRectangle2D.Double(bounds.x + 2, bounds.y + dy + 1, bounds.width - 4,
                bounds.height * 0.48, rad * 0.85, rad * 0.85));
        g.setClip(oldClip);

        // Inner top catch-light & crisp dark stylized contour rim.
        g.setStroke(Theme.STROKE_1_1);
        g.setColor(Theme.alpha(Theme.ACCENT_CORE, 170));
        g.draw(new RoundRectangle2D.Double(bounds.x + 1.1, bounds.y + dy + 1.1, bounds.width - 2.2,
                bounds.height - 2.2, Math.max(2, rad - 1), Math.max(2, rad - 1)));
        g.setStroke(Theme.STROKE_1_25);
        g.setColor(new Color(0, 0, 0, 125));
        g.draw(new RoundRectangle2D.Double(bounds.x + 0.4, bounds.y + dy + 0.4, bounds.width - 0.8,
                bounds.height - 0.8, rad, rad));

        paintLabelWithShortcut(g, Theme.TEXT_ON_ACCENT, Theme.alpha(Theme.TEXT_ON_ACCENT, 160), dy, true);
        g.dispose();
    }

    private void paintSecondary(Graphics2D g0, double press) {
        Graphics2D g = (Graphics2D) g0.create();
        double s = 1.0 + 0.014 * hoverAnim - 0.018 * press;
        double cx = bounds.getCenterX();
        double cy = bounds.getCenterY();
        g.translate(cx, cy);
        g.scale(s, s);
        g.translate(-cx, -cy);

        double skirt = 2.4;
        double dy = press * 2.0 - hoverAnim * 0.4;
        double rad = radius();

        // Grounded shadow + slim extruded lip for raised glass-stone feel.
        g.setColor(new Color(0, 0, 0, (int) (90 - 28 * press)));
        g.fill(new RoundRectangle2D.Double(bounds.x, bounds.y + skirt + 1.8, bounds.width, bounds.height, rad, rad));
        g.setColor(Theme.mix(Theme.BG_EDGE, Color.BLACK, 0.35));
        g.fill(new RoundRectangle2D.Double(bounds.x, bounds.y + skirt, bounds.width, bounds.height, rad, rad));

        RoundRectangle2D face = shape(dy);
        Color top = Theme.mix(new Color(255, 255, 255, (int) (22 + 16 * hoverAnim)),
                Theme.alpha(Theme.ACCENT, 26), hoverAnim * 0.45);
        Color bottom = new Color(255, 255, 255, (int) (7 + 7 * hoverAnim));
        g.setColor(Theme.alpha(Theme.BG_CENTER, 200));
        g.fill(face);
        g.setPaint(new GradientPaint(0, (float) (bounds.y + dy), top, 0, (float) (bounds.getMaxY() + dy), bottom));
        g.fill(face);

        // Soft upper bevel sheen + rim brightened by zone accent on hover.
        g.setStroke(Theme.STROKE_1);
        g.setColor(Theme.mix(new Color(255, 255, 255, 38), Theme.alpha(Theme.ACCENT, 135), hoverAnim * 0.72));
        g.draw(new RoundRectangle2D.Double(bounds.x + 1.0, bounds.y + dy + 1.0, bounds.width - 2.0,
                bounds.height - 2.0, Math.max(2, rad - 1), Math.max(2, rad - 1)));
        g.setColor(new Color(0, 0, 0, 130));
        g.draw(new RoundRectangle2D.Double(bounds.x + 0.3, bounds.y + dy + 0.3, bounds.width - 0.6,
                bounds.height - 0.6, rad, rad));

        Color text = Theme.mix(Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, 0.62), Theme.TEXT, hoverAnim);
        paintLabelWithShortcut(g, text, Theme.TEXT_DIM, dy, false);
        g.dispose();
    }

    private void paintSegment(Graphics2D g) {
        if (hoverAnim > 0.02 && !active) {
            g.setColor(new Color(255, 255, 255, (int) (7 * hoverAnim)));
            g.fill(shape(0));
        }
        Color text = Theme.mix(Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, 0.5 * hoverAnim), Theme.TEXT, activeAnim);
        g.setFont(Theme.SEGMENT);
        drawCentered(g, label, bounds.getCenterX(), bounds.getCenterY(), text);
    }

    private void paintKeycap(Graphics2D g, double press) {
        double dy = press * 1.5;
        double depth = 2 - press * 1.5;
        // Key "skirt" gives the cap a little physical depth.
        g.setColor(new Color(0, 0, 0, 120));
        g.fill(new RoundRectangle2D.Double(bounds.x, bounds.y + depth, bounds.width, bounds.height, radius(),
                radius()));
        Color top = Theme.mix(new Color(46, 55, 72), Theme.ACCENT_DEEP, 0.55 * press + 0.12 * hoverAnim);
        Color bottom = Theme.mix(new Color(30, 37, 50), Theme.ACCENT_DEEP, 0.35 * press);
        g.setPaint(new GradientPaint(0, (float) bounds.y, top, 0, (float) bounds.getMaxY(), bottom));
        g.fill(shape(dy));
        g.setStroke(Theme.STROKE_1);
        g.setColor(new Color(255, 255, 255, (int) (22 + 30 * hoverAnim)));
        g.draw(new RoundRectangle2D.Double(bounds.x + 0.5, bounds.y + dy + 0.5, bounds.width - 1,
                bounds.height - 1, radius(), radius()));
        g.setFont(Theme.KEYCAP);
        Color text = Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, Math.max(hoverAnim, press));
        drawCentered(g, label, bounds.getCenterX(), bounds.getCenterY() + dy - 0.5, text);
    }

    private void paintLabelWithShortcut(Graphics2D g, Color text, Color badgeText, double dy, boolean onAccent) {
        g.setFont(Theme.BUTTON);
        FontMetrics fm = g.getFontMetrics();
        double labelW = fm.stringWidth(label);
        double badgeW = shortcut != null ? keyBadgeWidth(g) : 0;
        double iconW = iconColor != null ? 14 : 0;
        double total = iconW + labelW + (shortcut != null ? 8 + badgeW : 0);
        double x = bounds.getCenterX() - total / 2;
        double cy = bounds.getCenterY() + dy;

        if (iconColor != null) {
            double r = 3.5;
            g.setColor(Theme.alpha(iconColor, 60));
            g.fill(new Ellipse2D.Double(x + 3 - r * 1.8, cy - r * 1.8, r * 3.6, r * 3.6));
            g.setColor(iconColor);
            g.fill(new Ellipse2D.Double(x + 3 - r, cy - r, r * 2, r * 2));
            x += iconW;
        }
        g.setColor(text);
        g.drawString(label, (float) x, (float) (cy + (fm.getAscent() - fm.getDescent()) / 2.0));
        x += labelW + 8;

        if (shortcut != null) {
            double bh = 18;
            RoundRectangle2D badge = new RoundRectangle2D.Double(x, cy - bh / 2, badgeW, bh, 6, 6);
            g.setColor(onAccent ? new Color(0, 0, 0, 34) : new Color(255, 255, 255, 10));
            g.fill(badge);
            g.setColor(onAccent ? new Color(0, 0, 0, 40) : new Color(255, 255, 255, 18));
            g.draw(badge);
            g.setFont(Theme.KEYCAP);
            drawCentered(g, shortcut, x + badgeW / 2, cy, badgeText);
        }
    }

    static void drawCentered(Graphics2D g, String text, double cx, double cy, Color color) {
        Font f = g.getFont();
        FontMetrics fm = g.getFontMetrics(f);
        g.setColor(color);
        g.drawString(text, (float) (cx - fm.stringWidth(text) / 2.0),
                (float) (cy + (fm.getAscent() - fm.getDescent()) / 2.0));
    }
}
