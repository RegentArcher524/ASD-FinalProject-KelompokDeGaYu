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
import java.awt.Composite;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

/**
 * Representasi visual karakter petualang bergaya cartoon realistis dengan 4
 * arah hadap
 * (atas, bawah, kiri, kanan), animasi langkah, napas idle ringan, ransel, dan
 * topi penjelajah.
 * Seluruh frame sprite (4 arah x 3 pose langkah) dan halo cahaya di-cache ke
 * {@link BufferedImage}
 * sehingga render per frame hanya berupa blit gambar tanpa alokasi objek
 * berulang.
 */
public final class Player {
    private static final int DIR_DOWN = 0;
    private static final int DIR_UP = 1;
    private static final int DIR_LEFT = 2;
    private static final int DIR_RIGHT = 3;

    // Palet warna konstan karakter petualang (syal & pita topi mengikuti
    // Theme.ACCENT).
    private static final Color OUTLINE = new Color(34, 21, 14, 232);
    private static final Color SHADOW = new Color(0, 0, 0, 108);
    private static final Color SKIN_LIGHT = new Color(255, 224, 194);
    private static final Color SKIN_DARK = new Color(224, 173, 134);
    private static final Color CHEEK = new Color(235, 132, 118, 125);
    private static final Color HAIR = new Color(84, 52, 32);
    private static final Color TUNIC_LIGHT = new Color(244, 233, 212);
    private static final Color TUNIC_DARK = new Color(196, 176, 146);
    private static final Color BELT = new Color(92, 56, 32);
    private static final Color BUCKLE = new Color(255, 216, 98);
    private static final Color PACK_LIGHT = new Color(188, 126, 68);
    private static final Color PACK_DARK = new Color(122, 76, 38);
    private static final Color BEDROLL = new Color(148, 174, 132);
    private static final Color HAT_BRIM_LIGHT = new Color(168, 106, 56);
    private static final Color HAT_BRIM_DARK = new Color(98, 56, 26);
    private static final Color HAT_CROWN_LIGHT = new Color(196, 129, 72);
    private static final Color HAT_CROWN_DARK = new Color(120, 72, 34);
    private static final Color BOOT_LIGHT = new Color(92, 58, 36);
    private static final Color BOOT_DARK = new Color(48, 28, 16);
    private static final Color GLOVE = new Color(118, 74, 44);
    private static final Color EYE = new Color(28, 20, 18);
    private static final Color LANTERN_GLOW = new Color(255, 224, 128);
    private static final Color DUST_COLOR = new Color(228, 216, 196);

    private double fromRow, fromCol, toRow, toCol;
    private double row, col;
    private double moveT = 1;
    private int facing = DIR_DOWN;
    private int strideCount;

    private double bumpT = 1;
    private int bumpDr, bumpDc;

    private double time;
    private final Deque<double[]> dust = new ArrayDeque<>(); // {row, col, age}
    private double dustAccumulator;

    // Reusable scratch objects agar bebas alokasi pada paint().
    private final Point2D.Double centerBuf = new Point2D.Double();
    private final Ellipse2D.Double ovalBuf = new Ellipse2D.Double();

    // Cache sprite petualang [4 arah][3 pose: idle, langkah kiri, langkah kanan] +
    // cahaya lentera.
    private final BufferedImage[][] sprites = new BufferedImage[4][3];
    private BufferedImage lightSprite;
    private int cachedCell = -1;
    private int cachedScaleKey = -1;
    private int cachedThemeVersion = -1;
    private int spriteSize;
    private int lightSize;

    public void snapTo(Cell cell) {
        fromRow = toRow = row = cell.row();
        fromCol = toCol = col = cell.col();
        moveT = 1;
        bumpT = 1;
        facing = DIR_DOWN;
        dust.clear();
    }

    /**
     * Memulai gerak halus ke {@code cell} sekaligus mengarahkan hadap petualang.
     */
    public void moveTo(Cell cell) {
        updateFacing(cell.row() - (int) Math.round(toRow), cell.col() - (int) Math.round(toCol));
        fromRow = row;
        fromCol = col;
        toRow = cell.row();
        toCol = cell.col();
        moveT = 0;
        bumpT = 1;
        strideCount++;
    }

    public void bump(int dr, int dc) {
        updateFacing(dr, dc);
        bumpDr = dr;
        bumpDc = dc;
        bumpT = 0;
    }

    private void updateFacing(int dr, int dc) {
        if (dr < 0)
            facing = DIR_UP;
        else if (dr > 0)
            facing = DIR_DOWN;
        else if (dc < 0)
            facing = DIR_LEFT;
        else if (dc > 0)
            facing = DIR_RIGHT;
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
            dustAccumulator += dt;
            if (dustAccumulator >= 0.042) {
                dustAccumulator = 0;
                dust.addLast(new double[] { row + 0.28, col, 0 });
            }
        } else {
            row = toRow;
            col = toCol;
        }
        if (bumpT < 1) {
            bumpT = Math.min(1, bumpT + dt / Theme.BUMP_DURATION);
        }
        Iterator<double[]> it = dust.iterator();
        while (it.hasNext()) {
            double[] p = it.next();
            p[2] += dt;
            if (p[2] >= 0.30)
                it.remove();
        }
    }

    /** Pusat visual dalam satuan sel (termasuk pantulan saat menabrak dinding). */
    public Point2D.Double center() {
        double recoil = bumpT < 1 ? Math.sin(bumpT * Math.PI) * 0.16 * (1 - bumpT * 0.4) : 0;
        centerBuf.setLocation(col + 0.5 + bumpDc * recoil, row + 0.5 + bumpDr * recoil);
        return centerBuf;
    }

    public double bumpStrength() {
        return bumpT < 1 ? 1 - bumpT : 0;
    }

    /**
     * Memancarkan cahaya lentera lembut dari sprite yang sudah di-cache (di bawah
     * dinding).
     */
    public void paintLight(Graphics2D g, double ox, double oy, double cell) {
        int c = Math.max(8, (int) Math.round(cell));
        double scale = Math.max(1.0, g.getTransform().getScaleX());
        ensureCache(g.getDeviceConfiguration(), c, scale);
        Point2D.Double pt = center();
        int dx = (int) Math.round(ox + pt.x * cell - lightSize * 0.5);
        int dy = (int) Math.round(oy + pt.y * cell - lightSize * 0.5);
        double pulse = 0.84 + 0.16 * Math.sin(time * 2.4);
        Composite old = g.getComposite();
        g.setComposite(Theme.alphaComposite(pulse));
        g.drawImage(lightSprite, dx, dy, lightSize, lightSize, null);
        g.setComposite(old);
    }

    /**
     * Menggambar jejak debu langkah ringan + sprite petualang sesuai arah gerak &
     * pose.
     */
    public void paint(Graphics2D g, double ox, double oy, double cell) {
        int c = Math.max(8, (int) Math.round(cell));
        double scale = Math.max(1.0, g.getTransform().getScaleX());
        ensureCache(g.getDeviceConfiguration(), c, scale);

        if (!dust.isEmpty()) {
            Composite old = g.getComposite();
            g.setColor(DUST_COLOR);
            for (double[] p : dust) {
                double k = 1 - p[2] / 0.30;
                double r = cell * (0.05 + 0.08 * (1 - k));
                double tx = ox + (p[1] + 0.5) * cell;
                double ty = oy + (p[0] + 0.5) * cell;
                g.setComposite(Theme.alphaComposite(0.32 * k * k));
                ovalBuf.setFrame(tx - r, ty - r * 0.72, r * 2, r * 1.44);
                g.fill(ovalBuf);
            }
            g.setComposite(old);
        }

        int frame = 0;
        double hop = 0;
        if (moveT < 0.88) {
            frame = (strideCount % 2 == 0) ? 1 : 2;
            hop = -Math.sin(moveT * Math.PI) * cell * 0.11;
        }
        double breath = moveT >= 1 ? Math.sin(time * 3.1) * cell * 0.018 : 0;

        Point2D.Double pt = center();
        int dw = spriteSize;
        int dh = spriteSize;
        int dx = (int) Math.round(ox + pt.x * cell - dw * 0.5);
        int dy = (int) Math.round(oy + pt.y * cell - dh * 0.54 + hop - breath);
        g.drawImage(sprites[facing][frame], dx, dy, dw, dh, null);
    }

    // ================================================================== sprite
    // cache
    private void ensureCache(GraphicsConfiguration gc, int cell, double scale) {
        int scaleKey = (int) Math.round(scale * 100);
        if (cell == cachedCell && scaleKey == cachedScaleKey
                && cachedThemeVersion == Theme.themeVersion() && lightSprite != null) {
            return;
        }
        cachedCell = cell;
        cachedScaleKey = scaleKey;
        cachedThemeVersion = Theme.themeVersion();
        spriteSize = Math.max(16, (int) Math.ceil(cell * 1.16));
        lightSize = Math.max(32, (int) Math.ceil(cell * 4.4));

        // 1. Cache halo cahaya lentera hangat + aksen zona.
        int lw = (int) Math.ceil(lightSize * scale);
        lightSprite = Theme.compatibleImage(gc, lw, lw, Transparency.TRANSLUCENT);
        Graphics2D lg = lightSprite.createGraphics();
        Theme.quality(lg);
        lg.scale(scale, scale);
        float halfL = lightSize * 0.5f;
        Color warm = Theme.mix(Theme.ACCENT, LANTERN_GLOW, 0.35);
        lg.setPaint(new RadialGradientPaint(new Point2D.Double(halfL, halfL), halfL,
                new float[] { 0f, 0.42f, 1f },
                new Color[] { Theme.alpha(warm, 62), Theme.alpha(warm, 18), Theme.alpha(warm, 0) }));
        lg.fill(new Ellipse2D.Double(0, 0, lightSize, lightSize));
        lg.dispose();

        // 2. Cache 4 arah hadap x 3 pose langkah pada resolusi penuh.
        int sw = (int) Math.ceil(spriteSize * scale);
        for (int dir = 0; dir < 4; dir++) {
            for (int frame = 0; frame < 3; frame++) {
                BufferedImage img = Theme.compatibleImage(gc, sw, sw, Transparency.TRANSLUCENT);
                Graphics2D sg = img.createGraphics();
                Theme.quality(sg);
                sg.scale(scale, scale);
                double stride = frame == 0 ? 0 : (frame == 1 ? 1.0 : -1.0);
                paintExplorer(sg, spriteSize * 0.5, spriteSize * 0.54, cell, dir, stride);
                sg.dispose();
                sprites[dir][frame] = img;
            }
        }
    }

    private static void paintExplorer(Graphics2D g, double cx, double cy, double s, int dir, double stride) {
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        float strokeW = (float) Theme.clamp(s * 0.032, 1.0, 2.1);
        BasicStroke outline = new BasicStroke(strokeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        Color accent = Theme.ACCENT;
        Color accentDeep = Theme.ACCENT_DEEP;

        // Bayangan lembut di lantai tepat di bawah sepatu.
        g.setColor(SHADOW);
        g.fill(new Ellipse2D.Double(cx - s * 0.25, cy + s * 0.26, s * 0.50, s * 0.16));

        boolean side = dir == DIR_LEFT || dir == DIR_RIGHT;
        double flip = dir == DIR_LEFT ? -1.0 : 1.0;

        // Ransel di belakang tubuh (tampil di samping belakang saat menghadap
        // kiri/kanan).
        if (side) {
            drawSideBackpack(g, cx, cy, s, flip, outline);
        } else if (dir == DIR_DOWN) {
            drawShoulderPackPeek(g, cx, cy, s, outline);
        }

        // Sepatu kulit dengan ayunan langkah bergantian.
        drawBoots(g, cx, cy, s, side, flip, stride, outline);

        // Ekor syal berkibar pelan di sisi belakang arah hadap.
        drawScarfTail(g, cx, cy, s, dir, flip, stride, accent, accentDeep, outline);

        // Badan jaket petualang + ikat pinggang berkepala emas.
        double bodyW = side ? s * 0.31 : s * 0.38;
        double bodyH = s * 0.29;
        double bodyX = cx - bodyW * 0.5;
        double bodyY = cy + s * 0.01;
        RoundRectangle2D.Double torso = new RoundRectangle2D.Double(bodyX, bodyY, bodyW, bodyH, bodyW * 0.48,
                bodyW * 0.42);
        g.setPaint(new GradientPaint(0, (float) bodyY, TUNIC_LIGHT, 0, (float) (bodyY + bodyH), TUNIC_DARK));
        g.fill(torso);

        // Sabuk kulit & gesper emas.
        double beltY = bodyY + bodyH * 0.62;
        double beltH = s * 0.068;
        g.setColor(BELT);
        g.fill(new RoundRectangle2D.Double(bodyX + 0.5, beltY, bodyW - 1.0, beltH, beltH * 0.5, beltH * 0.5));
        if (dir != DIR_UP) {
            double bx = side ? cx + flip * bodyW * 0.24 - s * 0.04 : cx - s * 0.045;
            g.setColor(BUCKLE);
            g.fill(new RoundRectangle2D.Double(bx, beltY - s * 0.008, s * 0.09, beltH + s * 0.016, 2, 2));
        }
        g.setStroke(outline);
        g.setColor(OUTLINE);
        g.draw(torso);

        // Lengan & sarung tangan mengayun berlawanan arah langkah kaki.
        drawArms(g, cx, cy, s, side, flip, stride, outline);

        // Ransel penuh di depan layer punggung saat menghadap atas.
        if (dir == DIR_UP) {
            drawBackBackpack(g, cx, cy, s, outline);
        }

        // Kerah syal berwarna aksen tema agar karakter selalu menonjol di tiap zona.
        double collarW = side ? s * 0.34 : s * 0.40;
        double collarH = s * 0.115;
        RoundRectangle2D.Double collar = new RoundRectangle2D.Double(
                cx - collarW * 0.5, cy - s * 0.035, collarW, collarH, collarH, collarH);
        g.setPaint(new GradientPaint(0, (float) collar.y, Theme.mix(accent, Color.WHITE, 0.2),
                0, (float) collar.getMaxY(), accentDeep));
        g.fill(collar);
        g.setStroke(outline);
        g.setColor(OUTLINE);
        g.draw(collar);

        // Kepala bulat bergradasi lembut.
        double headR = s * 0.195;
        double headY = cy - s * 0.155;
        Ellipse2D.Double head = new Ellipse2D.Double(cx - headR, headY - headR, headR * 2, headR * 1.92);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - headR * 0.25, headY - headR * 0.25),
                (float) (headR * 1.5), new float[] { 0f, 1f }, new Color[] { SKIN_LIGHT, SKIN_DARK }));
        g.fill(head);
        if (dir == DIR_UP) {
            g.setColor(HAIR);
            g.fill(new Arc2D.Double(cx - headR, headY - headR, headR * 2, headR * 1.92, -38, 256, Arc2D.CHORD));
        } else {
            drawFace(g, cx, headY, headR, side, flip, strokeW);
        }
        g.setStroke(outline);
        g.setColor(OUTLINE);
        g.draw(head);

        // Topi petualang bertepi lebar dengan pita warna aksen tema & gesper emas.
        drawExplorerHat(g, cx, headY - headR * 0.52, s, dir, flip, accent, accentDeep, outline);
    }

    private static void drawBoots(Graphics2D g, double cx, double cy, double s, boolean side, double flip,
            double stride, BasicStroke outline) {
        double bw = side ? s * 0.145 : s * 0.135;
        double bh = s * 0.115;
        double baseY = cy + s * 0.24;
        if (side) {
            double shift = stride * s * 0.085;
            drawSingleBoot(g, cx - shift - bw * 0.5, baseY - Math.max(0, stride) * s * 0.02, bw, bh, outline);
            drawSingleBoot(g, cx + shift - bw * 0.5 + flip * s * 0.02, baseY - Math.max(0, -stride) * s * 0.02, bw, bh,
                    outline);
        } else {
            double leftDy = stride * s * 0.04;
            double rightDy = -stride * s * 0.04;
            drawSingleBoot(g, cx - s * 0.145, baseY + leftDy, bw, bh, outline);
            drawSingleBoot(g, cx + s * 0.01, baseY + rightDy, bw, bh, outline);
        }
    }

    private static void drawSingleBoot(Graphics2D g, double x, double y, double w, double h, BasicStroke outline) {
        RoundRectangle2D.Double boot = new RoundRectangle2D.Double(x, y, w, h, h * 0.78, h * 0.78);
        g.setPaint(new GradientPaint(0, (float) y, BOOT_LIGHT, 0, (float) (y + h), BOOT_DARK));
        g.fill(boot);
        g.setStroke(outline);
        g.setColor(OUTLINE);
        g.draw(boot);
    }

    private static void drawArms(Graphics2D g, double cx, double cy, double s, boolean side, double flip,
            double stride, BasicStroke outline) {
        double hr = s * 0.068;
        if (side) {
            double hx = cx + flip * s * 0.05 - stride * s * 0.085;
            double hy = cy + s * 0.15;
            Ellipse2D.Double hand = new Ellipse2D.Double(hx - hr, hy - hr, hr * 2, hr * 2);
            g.setColor(GLOVE);
            g.fill(hand);
            g.setStroke(outline);
            g.setColor(OUTLINE);
            g.draw(hand);
        } else {
            double ly = cy + s * 0.145 - stride * s * 0.045;
            double ry = cy + s * 0.145 + stride * s * 0.045;
            Ellipse2D.Double left = new Ellipse2D.Double(cx - s * 0.22 - hr, ly - hr, hr * 2, hr * 2);
            Ellipse2D.Double right = new Ellipse2D.Double(cx + s * 0.22 - hr, ry - hr, hr * 2, hr * 2);
            g.setColor(GLOVE);
            g.fill(left);
            g.fill(right);
            g.setStroke(outline);
            g.setColor(OUTLINE);
            g.draw(left);
            g.draw(right);
        }
    }

    private static void drawShoulderPackPeek(Graphics2D g, double cx, double cy, double s, BasicStroke outline) {
        RoundRectangle2D.Double peek = new RoundRectangle2D.Double(cx - s * 0.245, cy - s * 0.01, s * 0.49, s * 0.21,
                s * 0.12, s * 0.12);
        g.setPaint(new GradientPaint(0, (float) peek.y, PACK_LIGHT, 0, (float) peek.getMaxY(), PACK_DARK));
        g.fill(peek);
        g.setStroke(outline);
        g.setColor(OUTLINE);
        g.draw(peek);
    }

    private static void drawBackBackpack(Graphics2D g, double cx, double cy, double s, BasicStroke outline) {
        // Gulungan alas tidur di atas ransel.
        RoundRectangle2D.Double roll = new RoundRectangle2D.Double(cx - s * 0.19, cy - s * 0.03, s * 0.38, s * 0.095,
                s * 0.08, s * 0.08);
        g.setColor(BEDROLL);
        g.fill(roll);
        g.setStroke(outline);
        g.setColor(OUTLINE);
        g.draw(roll);

        RoundRectangle2D.Double pack = new RoundRectangle2D.Double(cx - s * 0.20, cy + s * 0.025, s * 0.40, s * 0.24,
                s * 0.10, s * 0.10);
        g.setPaint(new GradientPaint(0, (float) pack.y, PACK_LIGHT, 0, (float) pack.getMaxY(), PACK_DARK));
        g.fill(pack);
        g.draw(pack);

        // Tutup ransel + kancing emas + lentera kecil.
        RoundRectangle2D.Double flap = new RoundRectangle2D.Double(cx - s * 0.19, cy + s * 0.025, s * 0.38, s * 0.11,
                s * 0.08, s * 0.08);
        g.setColor(Theme.mix(PACK_LIGHT, Color.WHITE, 0.12));
        g.fill(flap);
        g.draw(flap);
        g.setColor(BUCKLE);
        g.fill(new RoundRectangle2D.Double(cx - s * 0.038, cy + s * 0.11, s * 0.076, s * 0.055, 2, 2));

        double lx = cx + s * 0.17;
        double ly = cy + s * 0.19;
        g.setColor(LANTERN_GLOW);
        g.fill(new Ellipse2D.Double(lx - s * 0.048, ly - s * 0.048, s * 0.096, s * 0.096));
    }

    private static void drawSideBackpack(Graphics2D g, double cx, double cy, double s, double flip,
            BasicStroke outline) {
        double pw = s * 0.18;
        double ph = s * 0.24;
        double px = flip > 0 ? cx - s * 0.275 : cx + s * 0.095;
        double py = cy + s * 0.015;
        Ellipse2D.Double roll = new Ellipse2D.Double(px + pw * 0.1, py - s * 0.045, pw * 0.85, s * 0.095);
        g.setColor(BEDROLL);
        g.fill(roll);
        g.setStroke(outline);
        g.setColor(OUTLINE);
        g.draw(roll);

        RoundRectangle2D.Double pack = new RoundRectangle2D.Double(px, py, pw, ph, s * 0.09, s * 0.09);
        g.setPaint(new GradientPaint(0, (float) py, PACK_LIGHT, 0, (float) (py + ph), PACK_DARK));
        g.fill(pack);
        g.draw(pack);

        // Lentera mungil tergantung di sisi belakang ransel.
        double lx = flip > 0 ? px + s * 0.01 : px + pw - s * 0.01;
        double ly = py + ph * 0.72;
        g.setColor(LANTERN_GLOW);
        g.fill(new Ellipse2D.Double(lx - s * 0.046, ly - s * 0.046, s * 0.092, s * 0.092));
        g.draw(new Ellipse2D.Double(lx - s * 0.046, ly - s * 0.046, s * 0.092, s * 0.092));
    }

    private static void drawScarfTail(Graphics2D g, double cx, double cy, double s, int dir, double flip,
            double stride, Color accent, Color accentDeep, BasicStroke outline) {
        if (dir != DIR_LEFT && dir != DIR_RIGHT)
            return;
        double sway = stride * s * 0.03;
        Path2D.Double tail = new Path2D.Double();
        double sx = cx - flip * s * 0.10;
        double sy = cy + s * 0.02;
        tail.moveTo(sx, sy - s * 0.03);
        tail.quadTo(sx - flip * s * 0.17, sy + sway, sx - flip * s * 0.25, sy + s * 0.11 + sway);
        tail.lineTo(sx - flip * s * 0.16, sy + s * 0.14 + sway);
        tail.quadTo(sx - flip * s * 0.10, sy + s * 0.06, sx, sy + s * 0.04);
        tail.closePath();
        g.setPaint(new GradientPaint(0, (float) sy, accent, 0, (float) (sy + s * 0.14), accentDeep));
        g.fill(tail);
        g.setStroke(outline);
        g.setColor(OUTLINE);
        g.draw(tail);
    }

    private static void drawFace(Graphics2D g, double cx, double headY, double headR, boolean side,
            double flip, float strokeW) {
        double eyeY = headY + headR * 0.15;
        double er = Math.max(1.2, headR * 0.165);
        if (side) {
            double ex = cx + flip * headR * 0.44;
            g.setColor(CHEEK);
            g.fill(new Ellipse2D.Double(ex - flip * headR * 0.22 - er * 1.1, eyeY + headR * 0.22, er * 2.2, er * 1.3));
            g.setColor(EYE);
            g.fill(new Ellipse2D.Double(ex - er * 0.85, eyeY - er, er * 1.7, er * 2.15));
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(ex - er * 0.35 + flip * er * 0.15, eyeY - er * 0.65, er * 0.65, er * 0.65));
        } else {
            double offset = headR * 0.38;
            g.setColor(CHEEK);
            g.fill(new Ellipse2D.Double(cx - offset - er * 1.4, eyeY + headR * 0.22, er * 2.1, er * 1.2));
            g.fill(new Ellipse2D.Double(cx + offset - er * 0.7, eyeY + headR * 0.22, er * 2.1, er * 1.2));
            for (int sideSign : new int[] { -1, 1 }) {
                double ex = cx + sideSign * offset;
                g.setColor(EYE);
                g.fill(new Ellipse2D.Double(ex - er * 0.85, eyeY - er, er * 1.7, er * 2.15));
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Double(ex - er * 0.42, eyeY - er * 0.65, er * 0.66, er * 0.66));
            }
            if (headR >= 9) {
                g.setStroke(
                        new BasicStroke(Math.max(0.9f, strokeW * 0.7f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(HAIR);
                g.draw(new Arc2D.Double(cx - headR * 0.19, eyeY + headR * 0.18, headR * 0.38, headR * 0.26, 200, 140,
                        Arc2D.OPEN));
            }
        }
    }

    private static void drawExplorerHat(Graphics2D g, double cx, double brimY, double s, int dir, double flip,
            Color accent, Color accentDeep, BasicStroke outline) {
        double brimW = s * 0.62;
        double brimH = s * 0.21;
        Ellipse2D.Double brim = new Ellipse2D.Double(cx - brimW * 0.5, brimY - brimH * 0.45, brimW, brimH);
        g.setPaint(new GradientPaint(0, (float) brim.y, HAT_BRIM_LIGHT, 0, (float) brim.getMaxY(), HAT_BRIM_DARK));
        g.fill(brim);
        g.setStroke(outline);
        g.setColor(OUTLINE);
        g.draw(brim);

        double crownW = s * 0.39;
        double crownH = s * 0.25;
        double crownX = cx - crownW * 0.5;
        double crownY = brimY - crownH * 0.88;
        RoundRectangle2D.Double crown = new RoundRectangle2D.Double(crownX, crownY, crownW, crownH, crownW * 0.58,
                crownH * 0.72);
        g.setPaint(new GradientPaint((float) crownX, (float) crownY, HAT_CROWN_LIGHT,
                (float) (crownX + crownW), (float) (crownY + crownH), HAT_CROWN_DARK));
        g.fill(crown);

        // Pita topi sesuai aksen tema + gesper emas kecil di sisi depan.
        double bandY = crownY + crownH * 0.60;
        double bandH = s * 0.068;
        g.setPaint(new GradientPaint(0, (float) bandY, Theme.mix(accent, Color.WHITE, 0.18),
                0, (float) (bandY + bandH), accentDeep));
        g.fill(new RoundRectangle2D.Double(crownX + 0.6, bandY, crownW - 1.2, bandH, bandH * 0.45, bandH * 0.45));
        if (dir != DIR_UP) {
            double bx = (dir == DIR_LEFT || dir == DIR_RIGHT) ? cx + flip * crownW * 0.28 - s * 0.04 : cx - s * 0.048;
            g.setColor(BUCKLE);
            g.fill(new RoundRectangle2D.Double(bx, bandY - s * 0.008, s * 0.092, bandH + s * 0.016, 2, 2));
        }

        // Highlight kilap lembut di puncak topi.
        g.setColor(new Color(255, 240, 214, 92));
        g.fill(new Ellipse2D.Double(crownX + crownW * 0.18, crownY + crownH * 0.14, crownW * 0.40, crownH * 0.24));

        g.setStroke(outline);
        g.setColor(OUTLINE);
        g.draw(crown);
    }
}
