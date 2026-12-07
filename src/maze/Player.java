package maze;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

/**
 * Visual-only representation of the player: a glowing orb that eases between cells,
 * breathes while idle, leaves a fading light trail and recoils when it hits a wall.
 * The authoritative position always lives in {@link GameState}.
 */
public final class Player {
    private double fromRow, fromCol, toRow, toCol;
    private double row, col;
    private double moveT = 1;

    private double bumpT = 1;
    private int bumpDr, bumpDc;

    private double time;
    private final Deque<double[]> trail = new ArrayDeque<>(); // {row, col, age}
    private double trailAccumulator;

    public void snapTo(Cell cell) {
        fromRow = toRow = row = cell.row();
        fromCol = toCol = col = cell.col();
        moveT = 1;
        bumpT = 1;
        trail.clear();
    }

    /** Starts an eased slide from the current on-screen position to {@code cell}. */
    public void moveTo(Cell cell) {
        fromRow = row;
        fromCol = col;
        toRow = cell.row();
        toCol = cell.col();
        moveT = 0;
        bumpT = 1;
    }

    public void bump(int dr, int dc) {
        bumpDr = dr;
        bumpDc = dc;
        bumpT = 0;
    }

    public boolean isMoving() {
        return moveT < 1;
    }

    public void update(double dt) {
        time += dt;
        if (moveT < 1) {
            moveT = Math.min(1, moveT + dt / Theme.MOVE_DURATION);
            double e = Theme.easeOutCubic(moveT);
            row = fromRow + (toRow - fromRow) * e;
            col = fromCol + (toCol - fromCol) * e;
            trailAccumulator += dt;
            if (trailAccumulator >= 1 / 120.0) {
                trailAccumulator = 0;
                trail.addLast(new double[] { row, col, 0 });
            }
        } else {
            row = toRow;
            col = toCol;
        }
        if (bumpT < 1) {
            bumpT = Math.min(1, bumpT + dt / Theme.BUMP_DURATION);
        }
        Iterator<double[]> it = trail.iterator();
        while (it.hasNext()) {
            double[] p = it.next();
            p[2] += dt;
            if (p[2] >= Theme.TRAIL_LIFE) it.remove();
        }
    }

    /** Visual centre in cell units (includes the wall-bump recoil). */
    public Point2D.Double center() {
        double recoil = bumpT < 1 ? Math.sin(bumpT * Math.PI) * 0.16 * (1 - bumpT * 0.4) : 0;
        return new Point2D.Double(col + 0.5 + bumpDc * recoil, row + 0.5 + bumpDr * recoil);
    }

    public double bumpStrength() {
        return bumpT < 1 ? 1 - bumpT : 0;
    }

    /** Lantern light cast onto the floor; drawn beneath the walls. */
    public void paintLight(Graphics2D g, double ox, double oy, double cell) {
        Point2D.Double c = center();
        double cx = ox + c.x * cell;
        double cy = oy + c.y * cell;
        float radius = (float) (cell * 2.6);
        double pulse = 0.5 + 0.5 * Math.sin(time * 2.4);
        RadialGradientPaint light = new RadialGradientPaint(
                new Point2D.Double(cx, cy), radius,
                new float[] { 0f, 0.45f, 1f },
                new Color[] {
                    Theme.alpha(Theme.ACCENT, (int) (46 + 12 * pulse)),
                    Theme.alpha(Theme.ACCENT, 14),
                    Theme.alpha(Theme.ACCENT, 0) });
        g.setPaint(light);
        g.fill(new Ellipse2D.Double(cx - radius, cy - radius, radius * 2, radius * 2));
    }

    public void paint(Graphics2D g, double ox, double oy, double cell) {
        // Fading light trail (oldest first so the newest sits on top).
        for (double[] p : trail) {
            double k = 1 - p[2] / Theme.TRAIL_LIFE;
            double r = cell * (0.06 + 0.17 * k);
            double tx = ox + (p[1] + 0.5) * cell;
            double ty = oy + (p[0] + 0.5) * cell;
            g.setColor(Theme.alpha(Theme.ACCENT, (int) (70 * k * k)));
            g.fill(new Ellipse2D.Double(tx - r, ty - r, r * 2, r * 2));
        }

        Point2D.Double c = center();
        double cx = ox + c.x * cell;
        double cy = oy + c.y * cell;
        double breath = Math.sin(time * 3.1);
        double coreR = cell * 0.25 * (1 + 0.045 * breath);

        // Soft outer glow.
        float glowR = (float) (cell * (0.70 + 0.06 * breath));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), glowR,
                new float[] { 0f, 0.35f, 1f },
                new Color[] {
                    Theme.alpha(Theme.ACCENT, 150),
                    Theme.alpha(Theme.ACCENT, (int) (58 + 14 * breath)),
                    Theme.alpha(Theme.ACCENT, 0) }));
        g.fill(new Ellipse2D.Double(cx - glowR, cy - glowR, glowR * 2, glowR * 2));

        // Orb body: hot white core falling off into deep cyan.
        g.setPaint(new RadialGradientPaint(
                new Point2D.Double(cx - coreR * 0.25, cy - coreR * 0.3), (float) (coreR * 1.25),
                new float[] { 0f, 0.38f, 0.82f, 1f },
                new Color[] { Theme.ACCENT_CORE, Theme.ACCENT, Theme.ACCENT_DEEP, Theme.mix(Theme.ACCENT_DEEP, Color.BLACK, 0.3) }));
        g.fill(new Ellipse2D.Double(cx - coreR, cy - coreR, coreR * 2, coreR * 2));

        // Crisp rim and specular highlight.
        g.setStroke(new BasicStroke((float) Math.max(1, cell * 0.022)));
        g.setColor(Theme.alpha(Theme.ACCENT_CORE, 120));
        g.draw(new Ellipse2D.Double(cx - coreR, cy - coreR, coreR * 2, coreR * 2));
        double sr = coreR * 0.34;
        g.setColor(new Color(255, 255, 255, 170));
        g.fill(new Ellipse2D.Double(cx - coreR * 0.48 - sr / 2, cy - coreR * 0.52 - sr / 2, sr * 1.3, sr));
    }
}
