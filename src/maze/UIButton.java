package maze;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/**
 * A self-drawn button (no JButton). Supports default, hover, pressed, keyboard-focus and
 * active states, each eased over a few frames so state changes never "pop".
 */
public final class UIButton {
    public enum Style {
        /** Filled accent button. Use once per screen for the main action. */
        PRIMARY,
        /** Quiet glass button for secondary actions. */
        SECONDARY,
        /** Text-only option inside a segmented control (the track draws the active pill). */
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

    public UIButton(String label, String shortcut, Style style, Runnable action) {
        this.label = label;
        this.shortcut = shortcut;
        this.style = style;
        this.action = action;
    }

    // ------------------------------------------------------------------ state
    public void setLabel(String label) { this.label = label; }
    public String label() { return label; }
    public void setIconColor(Color c) { this.iconColor = c; }
    public void setHovered(boolean v) { hovered = v; }
    public void setPressed(boolean v) { pressed = v; }
    public void setFocused(boolean v) { focused = v; }
    public boolean isFocused() { return focused; }
    public void setActive(boolean v) { active = v; }
    public boolean isActive() { return active; }
    public void setVisible(boolean v) { visible = v; }
    public boolean isVisible() { return visible; }
    public Style style() { return style; }

    /** Brief pressed flash, used when the matching keyboard key is pressed. */
    public void flash() { flashAnim = 1; }

    public boolean contains(Point2D p) {
        return visible && bounds.contains(p);
    }

    public void fire() {
        flash();
        if (action != null) action.run();
    }

    public void update(double dt) {
        hoverAnim = Theme.approach(hoverAnim, hovered ? 1 : 0, 18, dt);
        pressAnim = Theme.approach(pressAnim, pressed ? 1 : 0, 30, dt);
        focusAnim = Theme.approach(focusAnim, focused ? 1 : 0, 16, dt);
        activeAnim = Theme.approach(activeAnim, active ? 1 : 0, 14, dt);
        flashAnim = Math.max(0, flashAnim - dt * 5);
    }

    // ------------------------------------------------------------------ sizing
    public double preferredWidth(Graphics2D g) {
        return switch (style) {
            case KEYCAP -> Math.max(22, g.getFontMetrics(Theme.KEYCAP).stringWidth(label) + 12);
            case SEGMENT -> g.getFontMetrics(Theme.SEGMENT).stringWidth(label) + 30;
            default -> {
                double w = g.getFontMetrics(Theme.BUTTON).stringWidth(label) + 32;
                if (shortcut != null) w += 8 + keyBadgeWidth(g);
                if (iconColor != null) w += 14;
                yield w;
            }
        };
    }

    private double keyBadgeWidth(Graphics2D g) {
        return Math.max(18, g.getFontMetrics(Theme.KEYCAP).stringWidth(shortcut) + 10);
    }

    // ------------------------------------------------------------------ painting
    public void paint(Graphics2D g) {
        if (!visible) return;
        double press = Math.max(pressAnim, flashAnim);
        switch (style) {
            case PRIMARY -> paintPrimary(g, press);
            case SECONDARY -> paintSecondary(g, press);
            case SEGMENT -> paintSegment(g);
            case KEYCAP -> paintKeycap(g, press);
        }
        if (focusAnim > 0.02) {
            double grow = 3 + 2 * (1 - focusAnim);
            g.setStroke(new BasicStroke(2f));
            g.setColor(Theme.alpha(Theme.ACCENT, (int) (210 * focusAnim)));
            double r = radius() + grow * 2;
            g.draw(new RoundRectangle2D.Double(bounds.x - grow, bounds.y - grow,
                    bounds.width + grow * 2, bounds.height + grow * 2, r, r));
        }
    }

    private double radius() {
        return style == Style.KEYCAP ? Theme.RADIUS_KEYCAP : Theme.RADIUS_BUTTON;
    }

    private RoundRectangle2D shape(double dy) {
        return new RoundRectangle2D.Double(bounds.x, bounds.y + dy, bounds.width, bounds.height, radius(), radius());
    }

    private void paintPrimary(Graphics2D g, double press) {
        double dy = press;
        // Soft accent bloom that grows on hover.
        for (int i = 4; i >= 1; i--) {
            double grow = i * 2.2;
            g.setColor(Theme.alpha(Theme.ACCENT, (int) ((10 + 14 * hoverAnim) / i)));
            g.fill(new RoundRectangle2D.Double(bounds.x - grow, bounds.y - grow + 2, bounds.width + grow * 2,
                    bounds.height + grow * 2, radius() + grow * 2, radius() + grow * 2));
        }
        Color top = Theme.mix(Theme.ACCENT, Color.WHITE, 0.12 * hoverAnim);
        Color bottom = Theme.mix(Theme.mix(Theme.ACCENT, Theme.ACCENT_DEEP, 0.45), Color.BLACK, 0.18 * press);
        g.setPaint(new GradientPaint(0, (float) bounds.y, top, 0, (float) bounds.getMaxY(), bottom));
        g.fill(shape(dy));
        g.setColor(new Color(255, 255, 255, 70));
        g.setStroke(new BasicStroke(1f));
        g.draw(new RoundRectangle2D.Double(bounds.x + 0.5, bounds.y + dy + 0.5, bounds.width - 1,
                bounds.height - 1, radius(), radius()));
        paintLabelWithShortcut(g, Theme.TEXT_ON_ACCENT, Theme.alpha(Theme.TEXT_ON_ACCENT, 150), dy, true);
    }

    private void paintSecondary(Graphics2D g, double press) {
        double dy = press;
        int fill = (int) (9 + 9 * hoverAnim - 4 * press);
        g.setColor(new Color(255, 255, 255, Math.max(0, fill)));
        g.fill(shape(dy));
        g.setStroke(new BasicStroke(1f));
        g.setColor(new Color(255, 255, 255, (int) (16 + 22 * hoverAnim)));
        g.draw(new RoundRectangle2D.Double(bounds.x + 0.5, bounds.y + dy + 0.5, bounds.width - 1,
                bounds.height - 1, radius(), radius()));
        Color text = Theme.mix(Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, 0.55), Theme.TEXT, hoverAnim);
        paintLabelWithShortcut(g, text, Theme.TEXT_DIM, dy, false);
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
        g.fill(new RoundRectangle2D.Double(bounds.x, bounds.y + depth, bounds.width, bounds.height, radius(), radius()));
        Color top = Theme.mix(new Color(46, 55, 72), Theme.ACCENT_DEEP, 0.55 * press + 0.12 * hoverAnim);
        Color bottom = Theme.mix(new Color(30, 37, 50), Theme.ACCENT_DEEP, 0.35 * press);
        g.setPaint(new GradientPaint(0, (float) bounds.y, top, 0, (float) bounds.getMaxY(), bottom));
        g.fill(shape(dy));
        g.setStroke(new BasicStroke(1f));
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
