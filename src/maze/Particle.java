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

import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A short-lived visual particle. Positions, sizes and velocities are in CELL
 * units so that
 * particles stay glued to the maze when the window (and therefore the cell
 * size) changes.
 */
public final class Particle {
    public enum Kind {
        GLOW, CONFETTI, SPARK
    }

    private static final Rectangle2D.Double SCRATCH_RECT = new Rectangle2D.Double();
    private static final Ellipse2D.Double SCRATCH_OVAL = new Ellipse2D.Double();

    private double x, y, vx, vy;
    private final double size, life, gravity, drag;
    private double rot, vrot, age;
    private final Color color;
    private final Kind kind;

    public Particle(Kind kind, double x, double y, double vx, double vy,
            double size, double life, double gravity, double drag, Color color) {
        this.kind = kind;
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.size = size;
        this.life = life;
        this.gravity = gravity;
        this.drag = drag;
        this.color = color;
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        this.rot = rng.nextDouble(Math.PI * 2);
        this.vrot = rng.nextDouble(-9, 9);
    }

    /** Confetti burst fired upward out of a cell centre. */
    public static Particle confetti(double cx, double cy, Color color) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double angle = -Math.PI / 2 + rng.nextDouble(-1.25, 1.25);
        double speed = rng.nextDouble(2.5, 7.5);
        return new Particle(Kind.CONFETTI, cx, cy, Math.cos(angle) * speed, Math.sin(angle) * speed,
                rng.nextDouble(0.10, 0.18), rng.nextDouble(1.3, 2.3), 7.5, 1.6, color);
    }

    /** Soft round glow mote radiating in all directions. */
    public static Particle glow(double cx, double cy, Color color, double maxSpeed) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double angle = rng.nextDouble(Math.PI * 2);
        double speed = rng.nextDouble(0.3, maxSpeed);
        return new Particle(Kind.GLOW, cx, cy, Math.cos(angle) * speed, Math.sin(angle) * speed,
                rng.nextDouble(0.06, 0.13), rng.nextDouble(0.45, 0.95), 0, 3.2, color);
    }

    /** Tiny spark kicked back from a wall in direction (dx, dy). */
    public static Particle spark(double cx, double cy, double dx, double dy, Color color) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double angle = Math.atan2(-dy, -dx) + rng.nextDouble(-1.1, 1.1);
        double speed = rng.nextDouble(1.0, 2.6);
        return new Particle(Kind.SPARK, cx, cy, Math.cos(angle) * speed, Math.sin(angle) * speed,
                rng.nextDouble(0.03, 0.06), rng.nextDouble(0.18, 0.32), 0, 6.0, color);
    }

    /** Advances the simulation; returns false once the particle has expired. */
    public boolean update(double dt) {
        age += dt;
        double damping = Math.exp(-drag * dt);
        vx *= damping;
        vy = vy * damping + gravity * dt;
        x += vx * dt;
        y += vy * dt;
        rot += vrot * dt;
        return age < life;
    }

    public void paint(Graphics2D g, double ox, double oy, double cell) {
        double k = 1 - age / life;
        if (k <= 0)
            return;
        double px = ox + x * cell;
        double py = oy + y * cell;
        double s = size * cell;
        Composite oldComp = g.getComposite();
        g.setColor(color);
        switch (kind) {
            case CONFETTI -> {
                double fade = Math.min(1, k * 2.5);
                AffineTransform old = g.getTransform();
                g.translate(px, py);
                g.rotate(rot);
                // Fake 3D flutter: squash one axis with the spin.
                g.scale(1, 0.35 + 0.65 * Math.abs(Math.cos(rot * 1.7)));
                g.setComposite(Theme.alphaComposite(0.92 * fade));
                SCRATCH_RECT.setFrame(-s * 0.5, -s * 0.3, s, s * 0.6);
                g.fill(SCRATCH_RECT);
                g.setTransform(old);
            }
            case GLOW -> {
                double r = s * (0.5 + 0.5 * k);
                g.setComposite(Theme.alphaComposite(0.22 * k));
                SCRATCH_OVAL.setFrame(px - r * 2, py - r * 2, r * 4, r * 4);
                g.fill(SCRATCH_OVAL);
                g.setComposite(Theme.alphaComposite(0.86 * k));
                SCRATCH_OVAL.setFrame(px - r * 0.5, py - r * 0.5, r, r);
                g.fill(SCRATCH_OVAL);
            }
            case SPARK -> {
                double r = s * k;
                g.setComposite(Theme.alphaComposite(0.90 * k));
                SCRATCH_OVAL.setFrame(px - r, py - r, r * 2, r * 2);
                g.fill(SCRATCH_OVAL);
            }
        }
        g.setComposite(oldComp);
    }
}
