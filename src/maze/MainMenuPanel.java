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
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Transparency;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Random;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.Timer;

/**
 * Layar utama (state {@link GameScreen#MENU}) bergaya petualangan cartoon
 * realistis.
 * Latar lorong batu, watermark kompas peta harta karun, obor, kartu kayu-batu,
 * diorama mini
 * petualang-harta karun, serta judul emas 3D seluruhnya di-cache ke
 * {@link BufferedImage} agar ringan.
 */
public final class MainMenuPanel extends JPanel {
    private static final Font HERO_TITLE = Theme.font(Font.BOLD, 60f);
    private static final Font HERO_SUB = Theme.font(Font.PLAIN, 14.5f);
    private static final Font RIBBON_FONT = Theme.tracked(Theme.font(Font.BOLD, 10.5f), 0.10f);
    private static final Font ZONE_FONT = Theme.font(Font.BOLD, 11.5f);
    private static final Font PROG_FONT = Theme.font(Font.BOLD, 12f);
    private static final Font BTN_BIG = Theme.tracked(Theme.font(Font.BOLD, 17f), 0.06f);
    private static final Font BTN_MED = Theme.font(Font.BOLD, 13f);

    private static final Color CREAM_TEXT = new Color(248, 238, 218);
    private static final Color PARCHMENT_MUTED = new Color(216, 198, 170);
    private static final Color GOLD_LINE = new Color(236, 184, 78);
    private static final Color GOLD_DARK = new Color(128, 78, 20);
    private static final Color INK = new Color(26, 14, 8, 235);

    private final LevelProgress progress;
    private final MenuButton startBtn;
    private final MenuButton freePlayBtn;
    private final List<MenuButton> buttons;
    private MenuButton pressedButton;

    // Partikel kunang-kunang / debu emas hangat ringan (memakai 1 sprite cache).
    private final double[][] motes = new double[22][5]; // {xNorm, yNorm, scale, speed, phase}
    private final Timer timer;
    private double time;
    private long lastNanos;

    private BufferedImage backdropCache;
    private BufferedImage torchGlowSprite;
    private BufferedImage moteSprite;
    private double leftTorchX, rightTorchX, torchY;
    private int cacheW = -1, cacheH = -1, cacheScaleKey = -1;
    private int cacheUnlocked = -1, cacheStars = -1;

    private static final int TORCH_GLOW_SIZE = 260;
    private static final int MOTE_SIZE = 20;

    public MainMenuPanel(LevelProgress progress, Runnable onStart, Runnable onFreePlay) {
        this.progress = progress;
        setOpaque(true);
        setFocusable(true);
        setBackground(new Color(14, 11, 10));
        setPreferredSize(new Dimension(1180, 820));

        startBtn = MenuButton.emerald("START", "ENTER", BTN_BIG, onStart);
        freePlayBtn = MenuButton.stone("Mode Bebas", null, BTN_MED, onFreePlay);
        buttons = List.of(startBtn, freePlayBtn);

        Random rng = new Random(42);
        for (int i = 0; i < motes.length; i++) {
            motes[i][0] = 0.08 + rng.nextDouble() * 0.84;
            motes[i][1] = rng.nextDouble();
            motes[i][2] = 0.45 + rng.nextDouble() * 0.72;
            motes[i][3] = 0.011 + rng.nextDouble() * 0.022;
            motes[i][4] = rng.nextDouble() * Math.PI * 2;
        }

        installMouse();
        installKeys(onStart);

        timer = new Timer(16, e -> tick());
        timer.setCoalesce(true);
    }

    public void setActive(boolean active) {
        if (active) {
            lastNanos = 0;
            pressedButton = null;
            for (MenuButton b : buttons) {
                b.resetVisual();
            }
            if (!timer.isRunning())
                timer.start();
            repaint();
        } else {
            timer.stop();
        }
    }

    private void installKeys(Runnable onStart) {
        String[] keys = { "ENTER", "SPACE" };
        for (String key : keys) {
            getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), "menu_start_" + key);
            getActionMap().put("menu_start_" + key, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (isShowing())
                        onStart.run();
                }
            });
        }
    }

    private void installMouse() {
        MouseAdapter adapter = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                updateHover(e.getPoint());
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                updateHover(e.getPoint());
                if (pressedButton != null)
                    pressedButton.pressed = pressedButton.contains(e.getPoint());
            }

            @Override
            public void mousePressed(MouseEvent e) {
                MenuButton b = hit(e.getPoint());
                if (b != null) {
                    pressedButton = b;
                    b.pressed = true;
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                MenuButton b = pressedButton;
                pressedButton = null;
                if (b != null) {
                    b.pressed = false;
                    if (b.contains(e.getPoint()))
                        b.fire();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                for (MenuButton b : buttons) {
                    b.hovered = false;
                    b.pressed = false;
                }
                setCursor(Cursor.getDefaultCursor());
            }
        };
        addMouseListener(adapter);
        addMouseMotionListener(adapter);
    }

    private MenuButton hit(Point2D p) {
        for (MenuButton b : buttons) {
            if (b.contains(p))
                return b;
        }
        return null;
    }

    private void updateHover(Point2D p) {
        MenuButton top = hit(p);
        for (MenuButton b : buttons)
            b.hovered = (b == top);
        setCursor(top != null ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = lastNanos == 0 ? 1 / 60.0 : Math.min(0.05, (now - lastNanos) / 1e9);
        lastNanos = now;
        time += dt;
        for (double[] m : motes) {
            m[1] -= m[3] * dt;
            if (m[1] < -0.04)
                m[1] = 1.04;
        }
        for (MenuButton b : buttons)
            b.update(dt);
        repaint();
    }

    private void ensureCaches(GraphicsConfiguration gc, int w, int h, double scale) {
        int sk = (int) Math.round(scale * 100);
        int unlocked = progress.highestUnlocked();
        int stars = progress.totalStars();
        if (backdropCache != null && w == cacheW && h == cacheH && sk == cacheScaleKey
                && unlocked == cacheUnlocked && stars == cacheStars) {
            return;
        }
        cacheW = w;
        cacheH = h;
        cacheScaleKey = sk;
        cacheUnlocked = unlocked;
        cacheStars = stars;

        double pillarW = Theme.clamp(w * 0.105, 86, 134);
        leftTorchX = pillarW + 18;
        rightTorchX = w - pillarW - 18;
        torchY = h * 0.34;

        double cx = w * 0.5;
        double cy = h * 0.5;
        double cardW = Math.min(690, w - pillarW * 2 - 72);
        double cardH = Math.min(548, h - 76);
        double cardX = cx - cardW * 0.5;
        double cardY = cy - cardH * 0.5;

        double startW = 264;
        double startH = 54;
        startBtn.bounds.setRect(cx - startW * 0.5, cardY + cardH - 156, startW, startH);
        double freeW = 186;
        double freeH = 38;
        freePlayBtn.bounds.setRect(cx - freeW * 0.5, startBtn.bounds.getMaxY() + 13, freeW, freeH);

        // 1. Pre-render seluruh latar petualangan + kartu tengah + diorama + judul emas
        // 3D.
        backdropCache = Theme.compatibleImage(gc, (int) Math.ceil(w * scale), (int) Math.ceil(h * scale),
                Transparency.OPAQUE);
        Graphics2D g = backdropCache.createGraphics();
        Theme.quality(g);
        g.scale(scale, scale);

        paintAdventureBackdrop(g, w, h, true);
        paintWallTorch(g, leftTorchX, torchY, true);
        paintWallTorch(g, rightTorchX, torchY, false);

        paintHeroCard(g, cardX, cardY, cardW, cardH);
        paintAdventureDiorama(g, cx, cardY + 92, Math.min(340, cardW - 110), 102);
        paintRibbon(g, cx, cardY + 168, 304, 24, "EKSPEDISI 4 ZONA · LABIRIN BFS");
        paintAdventureTitle(g, "Maze Escape", HERO_TITLE, cx, cardY + 230, 6.2f, 4.5f);

        g.setFont(HERO_SUB);
        UIButton.drawCentered(g, "Temukan jalur tercepat dari padang rumput menuju peti harta karun.",
                cx, cardY + 278, PARCHMENT_MUTED);

        paintZoneBadges(g, cx, cardY + 328, cardW - 64);

        // Bar ringkasan progres tersimpan di bawah tombol.
        double progY = cardY + cardH - 27;
        String summary = "Progres: Level " + unlocked + " / " + LevelRepository.count()
                + " terbuka   ·   " + stars + " / " + progress.maxStars() + " bintang";
        g.setFont(PROG_FONT);
        FontMetrics pfm = g.getFontMetrics();
        double pw = pfm.stringWidth(summary) + 40;
        RoundRectangle2D progPill = new RoundRectangle2D.Double(cx - pw * 0.5, progY - 12, pw, 24, 24, 24);
        g.setColor(new Color(0, 0, 0, 96));
        g.fill(progPill);
        g.setStroke(Theme.STROKE_1);
        g.setColor(new Color(236, 184, 78, 66));
        g.draw(progPill);
        Path2D star = LevelSelectPanel.starShape(cx - pw * 0.5 + 15, progY, 6.2, 2.8);
        g.setColor(new Color(255, 214, 86));
        g.fill(star);
        g.setColor(new Color(232, 216, 186));
        g.drawString(summary, (float) (cx - pw * 0.5 + 26),
                (float) (progY + (pfm.getAscent() - pfm.getDescent()) * 0.5));
        g.dispose();

        // 2. Sprite cahaya obor hangat & partikel debu emas.
        torchGlowSprite = buildRadialGlow(gc, TORCH_GLOW_SIZE, scale,
                new Color(255, 198, 86, 118), new Color(255, 134, 38, 38));
        moteSprite = buildRadialGlow(gc, MOTE_SIZE, scale,
                new Color(255, 242, 176, 185), new Color(255, 196, 82, 55));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.fastFrame(g);
        int w = getWidth();
        int h = getHeight();
        double scale = Math.max(1.0, g.getTransform().getScaleX());
        ensureCaches(g.getDeviceConfiguration(), w, h, scale);

        g.drawImage(backdropCache, 0, 0, w, h, null);

        // Kedipan hangat halus pada dua obor samping.
        java.awt.Composite oldComp = g.getComposite();
        double flickerL = 0.72 + 0.24 * (0.5 + 0.5 * Math.sin(time * 5.2) * Math.cos(time * 2.1));
        double flickerR = 0.72 + 0.24 * (0.5 + 0.5 * Math.sin(time * 4.7 + 1.4) * Math.cos(time * 2.5));
        int halfT = TORCH_GLOW_SIZE / 2;
        g.setComposite(Theme.alphaComposite(flickerL));
        g.drawImage(torchGlowSprite, (int) Math.round(leftTorchX - halfT), (int) Math.round(torchY - 12 - halfT),
                TORCH_GLOW_SIZE, TORCH_GLOW_SIZE, null);
        g.setComposite(Theme.alphaComposite(flickerR));
        g.drawImage(torchGlowSprite, (int) Math.round(rightTorchX - halfT), (int) Math.round(torchY - 12 - halfT),
                TORCH_GLOW_SIZE, TORCH_GLOW_SIZE, null);

        // Debu cahaya emas mengambang perlahan.
        for (double[] m : motes) {
            double mx = m[0] * w + Math.sin(time * 0.75 + m[4]) * 18;
            double my = m[1] * h;
            double twinkle = 0.24 + 0.52 * (0.5 + 0.5 * Math.sin(time * 1.8 + m[4]));
            int sz = (int) Math.round(MOTE_SIZE * m[2]);
            g.setComposite(Theme.alphaComposite(twinkle));
            g.drawImage(moteSprite, (int) Math.round(mx - sz * 0.5), (int) Math.round(my - sz * 0.5), sz, sz, null);
        }
        g.setComposite(oldComp);

        startBtn.paint(g, scale);
        freePlayBtn.paint(g, scale);
        g.dispose();
    }

    // ================================================================== Hero card
    // & diorama
    private static void paintHeroCard(Graphics2D g, double x, double y, double w, double h) {
        double rad = 30;
        for (int i = 30; i >= 3; i -= 3) {
            double k = 1 - i / 30.0;
            g.setColor(new Color(0, 0, 0, (int) (5 + 16 * k * k)));
            g.fill(new RoundRectangle2D.Double(x - i * 0.65, y - i * 0.2 + i * 0.65,
                    w + i * 1.3, h + i * 0.9, rad + i, rad + i));
        }
        // Bibir 3D batu-perunggu gelap di dasar kartu.
        g.setColor(new Color(22, 13, 8, 250));
        g.fill(new RoundRectangle2D.Double(x - 3, y + 6, w + 6, h + 4, rad + 3, rad + 3));

        // Bingkai luar perunggu-emas tebal bergaya game petualangan.
        RoundRectangle2D outer = new RoundRectangle2D.Double(x - 4, y - 4, w + 8, h + 8, rad + 3, rad + 3);
        g.setPaint(new GradientPaint(0, (float) (y - 4), new Color(188, 138, 62),
                0, (float) (y + h + 4), new Color(84, 52, 22)));
        g.fill(outer);
        g.setStroke(new BasicStroke(2.2f));
        g.setColor(INK);
        g.draw(outer);

        // Badan panel dalam bernuansa batu kayu tua gelap hangat.
        RoundRectangle2D inner = new RoundRectangle2D.Double(x + 2, y + 2, w - 4, h - 4, rad - 2, rad - 2);
        g.setPaint(new GradientPaint(0, (float) y, new Color(46, 35, 29, 246),
                0, (float) (y + h), new Color(22, 16, 14, 250)));
        g.fill(inner);

        Shape oldClip = g.getClip();
        g.clip(inner);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x + w * 0.5, y + 86), (float) (w * 0.62),
                new float[] { 0f, 0.65f, 1f },
                new Color[] { new Color(255, 198, 92, 42), new Color(128, 78, 32, 16), new Color(0, 0, 0, 0) }));
        g.fill(inner);
        // Tekstur papan/batu horizontal amat halus.
        g.setStroke(Theme.STROKE_1);
        g.setColor(new Color(0, 0, 0, 26));
        for (double py = y + 36; py < y + h; py += 38) {
            g.draw(new Line2D.Double(x, py, x + w, py));
        }
        // Highlight kilap lembut di tepi atas kartu.
        g.setPaint(new GradientPaint(0, (float) y, new Color(255, 236, 186, 28),
                0, (float) (y + 74), new Color(255, 236, 186, 0)));
        g.fill(new RoundRectangle2D.Double(x + 10, y + 4, w - 20, 72, rad, rad));
        g.setClip(oldClip);

        g.setStroke(Theme.STROKE_1_5);
        g.setColor(new Color(20, 11, 6, 210));
        g.draw(inner);
        g.setStroke(Theme.STROKE_1);
        g.setColor(new Color(255, 224, 140, 82));
        g.draw(new RoundRectangle2D.Double(x + 4, y + 4, w - 8, h - 8, rad - 3.5, rad - 3.5));

        // 4 paku keling emas di keempat sudut bingkai kartu.
        double inset = 17;
        double[][] studs = {
                { x + inset, y + inset }, { x + w - inset, y + inset },
                { x + inset, y + h - inset }, { x + w - inset, y + h - inset }
        };
        for (double[] s : studs) {
            g.setColor(new Color(0, 0, 0, 140));
            g.fill(new Ellipse2D.Double(s[0] - 5, s[1] - 3.8, 10, 10));
            g.setPaint(new RadialGradientPaint(new Point2D.Double(s[0] - 1.5, s[1] - 1.8), 6f,
                    new float[] { 0f, 1f }, new Color[] { new Color(255, 240, 168), GOLD_DARK }));
            g.fill(new Ellipse2D.Double(s[0] - 4.6, s[1] - 4.6, 9.2, 9.2));
            g.setStroke(Theme.STROKE_1);
            g.setColor(INK);
            g.draw(new Ellipse2D.Double(s[0] - 4.6, s[1] - 4.6, 9.2, 9.2));
        }
    }

    /**
     * Ilustrasi mini cerita game: petualang berjalan mengikuti jalur peta emas
     * menuju peti harta karun.
     */
    private static void paintAdventureDiorama(Graphics2D g, double cx, double cy, double w, double h) {
        double x = cx - w * 0.5;
        double y = cy - h * 0.5;
        RoundRectangle2D frame = new RoundRectangle2D.Double(x, y, w, h, h, h);

        Shape oldClip = g.getClip();
        g.clip(frame);
        // Langit senja hangat + bias emas di sisi peti harta karun.
        g.setPaint(new GradientPaint((float) x, (float) y, new Color(26, 48, 56),
                (float) (x + w), (float) y, new Color(58, 30, 20)));
        g.fill(frame);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x + w * 0.78, cy + 4), 86f,
                new float[] { 0f, 1f }, new Color[] { new Color(255, 214, 86, 128), new Color(255, 164, 42, 0) }));
        g.fill(frame);

        // Bukit rumput di kiri beralih menjadi batuan obsidian hangat di kanan.
        Path2D.Double hill = new Path2D.Double();
        hill.moveTo(x, y + h);
        hill.curveTo(x + w * 0.25, y + h * 0.56, x + w * 0.52, y + h * 0.72, x + w, y + h * 0.52);
        hill.lineTo(x + w, y + h);
        hill.closePath();
        g.setPaint(new GradientPaint((float) x, 0, new Color(68, 114, 48), (float) (x + w), 0, new Color(66, 36, 30)));
        g.fill(hill);

        // Lantai jalur tanah di bagian bawah diorama.
        double groundY = y + h * 0.70;
        g.setPaint(new GradientPaint((float) x, (float) groundY, new Color(102, 72, 46),
                (float) (x + w), (float) (y + h), new Color(52, 26, 20)));
        g.fill(new Rectangle2D.Double(x, groundY, w, h - (groundY - y)));

        // Garis jalur peta putus-putus emas dari petualang ke peti.
        g.setStroke(
                new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[] { 6f, 7f }, 0f));
        g.setColor(new Color(255, 224, 118, 215));
        g.draw(new QuadCurve2D.Double(x + w * 0.31, groundY + 7, cx, groundY - 12, x + w * 0.67, groundY + 6));
        g.setClip(oldClip);

        // Bingkai oval perunggu tipis mengelilingi diorama.
        g.setStroke(new BasicStroke(2.2f));
        g.setColor(new Color(208, 158, 72, 200));
        g.draw(frame);
        g.setStroke(Theme.STROKE_1);
        g.setColor(INK);
        g.draw(new RoundRectangle2D.Double(x - 1, y - 1, w + 2, h + 2, h + 2, h + 2));

        // Karakter petualang asli (menghadap kanan) & peti harta karun tertutup
        // berkilau.
        LevelTheme prevTheme = Theme.activeTheme();
        Theme.apply(LevelTheme.SURFACE);
        Player hero = new Player();
        hero.snapTo(new Cell(1, 1));
        hero.moveTo(new Cell(1, 2));
        hero.update(0.05);
        double spriteCell = 66;
        double hx = x + w * 0.24 - hero.center().x * spriteCell;
        double hy = (groundY - 10) - hero.center().y * spriteCell;
        hero.paint(g, hx, hy, spriteCell);
        Theme.apply(prevTheme);

        MazeRenderer.paintTreasureChest(g, x + w * 0.76, groundY - 6, 70, false);
    }

    private static void paintRibbon(Graphics2D g, double cx, double cy, double w, double h, String text) {
        double x = cx - w * 0.5;
        double y = cy - h * 0.5;
        double wing = 16;
        // Ekor pita bercabang kiri & kanan.
        Path2D.Double leftTail = new Path2D.Double();
        leftTail.moveTo(x + 8, y + 3);
        leftTail.lineTo(x - wing, y + 3);
        leftTail.lineTo(x - wing + 8, cy + 3);
        leftTail.lineTo(x - wing, y + h + 3);
        leftTail.lineTo(x + 8, y + h + 3);
        leftTail.closePath();

        Path2D.Double rightTail = new Path2D.Double();
        rightTail.moveTo(x + w - 8, y + 3);
        rightTail.lineTo(x + w + wing, y + 3);
        rightTail.lineTo(x + w + wing - 8, cy + 3);
        rightTail.lineTo(x + w + wing, y + h + 3);
        rightTail.lineTo(x + w - 8, y + h + 3);
        rightTail.closePath();

        g.setColor(new Color(88, 34, 24));
        g.fill(leftTail);
        g.fill(rightTail);
        g.setStroke(Theme.STROKE_1_25);
        g.setColor(INK);
        g.draw(leftTail);
        g.draw(rightTail);

        RoundRectangle2D body = new RoundRectangle2D.Double(x, y, w, h, 8, 8);
        g.setPaint(new GradientPaint(0, (float) y, new Color(152, 54, 34), 0, (float) (y + h), new Color(102, 34, 22)));
        g.fill(body);
        g.setStroke(Theme.STROKE_1);
        g.setColor(new Color(255, 206, 112, 165));
        g.draw(new RoundRectangle2D.Double(x + 1.2, y + 1.2, w - 2.4, h - 2.4, 7, 7));
        g.setColor(INK);
        g.draw(body);

        g.setFont(RIBBON_FONT);
        UIButton.drawCentered(g, text, cx, cy, new Color(255, 238, 186));
    }

    private static void paintZoneBadges(Graphics2D g, double cx, double cy, double maxW) {
        String[] shortNames = { "Permukaan", "Gua", "Kota Neon", "Zona Lava" };
        LevelTheme[] zones = LevelTheme.values();
        g.setFont(ZONE_FONT);
        FontMetrics fm = g.getFontMetrics();

        double gap = 11;
        double padX = 13;
        double pillH = 29;
        double[] widths = new double[zones.length];
        double total = 0;
        for (int i = 0; i < zones.length; i++) {
            widths[i] = Math.min((maxW - gap * (zones.length - 1)) / zones.length,
                    padX * 2 + 14 + fm.stringWidth(shortNames[i]));
            total += widths[i];
        }
        total += gap * (zones.length - 1);

        double x = cx - total * 0.5;
        for (int i = 0; i < zones.length; i++) {
            LevelTheme z = zones[i];
            double y = cy - pillH * 0.5;
            g.setColor(new Color(0, 0, 0, 120));
            g.fill(new RoundRectangle2D.Double(x, y + 2.5, widths[i], pillH, pillH, pillH));
            RoundRectangle2D pill = new RoundRectangle2D.Double(x, y, widths[i], pillH, pillH, pillH);
            g.setPaint(new GradientPaint(0, (float) y, Theme.mix(z.bannerTop, Color.WHITE, 0.08),
                    0, (float) (y + pillH), z.bannerBottom));
            g.fill(pill);
            g.setStroke(Theme.STROKE_1_1);
            g.setColor(Theme.alpha(z.accent, 165));
            g.draw(pill);

            double dotX = x + padX + 4;
            g.setColor(z.accent);
            g.fill(new Ellipse2D.Double(dotX - 4.2, cy - 4.2, 8.4, 8.4));
            g.setColor(new Color(255, 255, 255, 200));
            g.fill(new Ellipse2D.Double(dotX - 2.2, cy - 2.5, 2.8, 2.1));

            g.setColor(z.text);
            g.drawString(shortNames[i], (float) (dotX + 9.5), (float) (cy + (fm.getAscent() - fm.getDescent()) * 0.5));
            x += widths[i] + gap;
        }
    }

    // ================================================================== Shared
    // adventure styling helpers
    /**
     * Menggambar latar petualangan terpadu (langit senja hangat, watermark kompas &
     * jalur peta harta karun,
     * siluet gerbang labirin jauh, dan pilar batu bertekstur di tepi kiri/kanan).
     * Dipakai ulang di LevelSelectPanel.
     */
    static void paintAdventureBackdrop(Graphics2D g, int w, int h, boolean withArchGlow) {
        // Gradasi atmosfer senja hutan ke dalam gua hangat.
        g.setPaint(new LinearGradientPaint(0, 0, 0, h,
                new float[] { 0f, 0.42f, 0.80f, 1f },
                new Color[] { new Color(22, 34, 42), new Color(27, 25, 31), new Color(31, 19, 17),
                        new Color(18, 10, 9) }));
        g.fillRect(0, 0, w, h);

        // Pendaran hangat emas di tengah & bias bara tipis di dasar layar.
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.5, withArchGlow ? h * 0.40 : h * 0.14),
                (float) (Math.max(w, h) * (withArchGlow ? 0.58 : 0.65)),
                new float[] { 0f, 0.55f, 1f },
                new Color[] { new Color(214, 144, 58, withArchGlow ? 54 : 34), new Color(112, 62, 28, 18),
                        new Color(0, 0, 0, 0) }));
        g.fillRect(0, 0, w, h);

        // Tekstur batu dinding belakang amat lembut (running-bond samar).
        int bw = 68;
        int bh = 34;
        Random rng = new Random(108);
        for (int row = 0; row * bh < h; row++) {
            int shift = (row % 2 == 0) ? 0 : -bw / 2;
            for (int bx = shift; bx < w; bx += bw) {
                int v = rng.nextInt(14) - 7;
                g.setColor(v > 0 ? new Color(255, 232, 196, v) : new Color(0, 0, 0, -v * 2));
                g.fillRect(bx + 1, row * bh + 1, bw - 2, bh - 2);
            }
        }

        // Siluet lorong / lengkung kuil labirin bertingkat di kejauhan.
        double cx = w * 0.5;
        if (withArchGlow) {
            for (int i = 0; i < 3; i++) {
                double aw = w * (0.76 - i * 0.13);
                double ah = h * (0.94 - i * 0.10);
                double ax = cx - aw * 0.5;
                double ay = h - ah + 28;
                g.setStroke(new BasicStroke((float) (18 - i * 4)));
                g.setColor(new Color(10, 8, 10, 56 + i * 20));
                g.draw(new RoundRectangle2D.Double(ax, ay, aw, ah + 80, aw * 0.46, aw * 0.46));
            }
        }

        // Watermark kompas peta harta karun & garis jalur penjelajahan samar.
        paintCompassWatermark(g, w * 0.19, h * 0.72, 128);
        paintCompassWatermark(g, w * 0.83, h * 0.22, 94);
        g.setStroke(
                new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[] { 8f, 12f }, 0f));
        g.setColor(new Color(242, 206, 132, 22));
        g.draw(new QuadCurve2D.Double(w * 0.12, h * 0.84, w * 0.48, h * 0.08, w * 0.88, h * 0.28));

        // Pilar batu pahat berdimensi membingkai sisi kiri & kanan layar.
        double pillarW = withArchGlow ? Theme.clamp(w * 0.105, 86, 134) : Theme.clamp(w * 0.022, 16, 26);
        paintStonePillar(g, 0, h, pillarW, true, withArchGlow);
        paintStonePillar(g, w - pillarW, h, pillarW, false, withArchGlow);

        // Vignette tepi halus agar mata tertuju ke tengah.
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, h * 0.5), (float) (Math.hypot(w, h) * 0.59),
                new float[] { 0f, 0.60f, 1f },
                new Color[] { new Color(0, 0, 0, 0), new Color(0, 0, 0, 0), new Color(4, 3, 4, 158) }));
        g.fillRect(0, 0, w, h);
    }

    private static void paintCompassWatermark(Graphics2D g, double cx, double cy, double r) {
        g.setColor(new Color(246, 214, 144, 18));
        g.setStroke(Theme.STROKE_1_5);
        g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.setStroke(Theme.STROKE_1);
        g.draw(new Ellipse2D.Double(cx - r * 0.78, cy - r * 0.78, r * 1.56, r * 1.56));
        MazeRenderer.paintSparkleStar(g, cx, cy, r * 0.86, new Color(246, 214, 144, 19));
    }

    private static void paintStonePillar(Graphics2D g, double x, int h, double w, boolean leftSide, boolean detailed) {
        Color edgeLight = new Color(84, 72, 68);
        Color edgeDark = new Color(28, 22, 22);
        g.setPaint(new GradientPaint((float) x, 0, leftSide ? edgeDark : edgeLight,
                (float) (x + w), 0, leftSide ? edgeLight : edgeDark));
        g.fill(new Rectangle2D.Double(x, 0, w, h));

        double blockH = detailed ? 54 : 48;
        Random rng = new Random(leftSide ? 11 : 29);
        for (double y = 0; y < h; y += blockH) {
            int shade = rng.nextInt(18) - 9;
            g.setColor(shade > 0 ? new Color(255, 232, 200, shade) : new Color(0, 0, 0, -shade * 2));
            g.fill(new RoundRectangle2D.Double(x + 2, y + 2, w - 4, blockH - 4, 6, 6));
            g.setStroke(Theme.STROKE_1_25);
            g.setColor(new Color(12, 9, 8, 170));
            g.draw(new Line2D.Double(x, y, x + w, y));
            g.setStroke(Theme.STROKE_1);
            g.setColor(new Color(255, 226, 178, 24));
            g.draw(new Line2D.Double(x, y + 1.4, x + w, y + 1.4));
        }
        // Sentuhan lumut lembut di bagian atas pilar.
        if (detailed) {
            g.setColor(new Color(74, 126, 48, 125));
            double mx = leftSide ? x + w - 42 : x - 8;
            g.fill(new Ellipse2D.Double(mx, -14, 52, 42));
            g.fill(new Ellipse2D.Double(mx + (leftSide ? 14 : -4), 16, 32, 22));
        }
        // Garis bevel sisi dalam pilar + bayangan lembut ke dinding belakang.
        double innerX = leftSide ? x + w : x;
        g.setStroke(new BasicStroke(2f));
        g.setColor(new Color(255, 214, 148, 48));
        g.draw(new Line2D.Double(innerX + (leftSide ? -1.5 : 1.5), 0, innerX + (leftSide ? -1.5 : 1.5), h));
        g.setColor(new Color(0, 0, 0, 175));
        g.draw(new Line2D.Double(innerX, 0, innerX, h));
    }

    private static void paintWallTorch(Graphics2D g, double x, double y, boolean onLeftPillar) {
        double dir = onLeftPillar ? -1 : 1;
        // Dudukan besi ke pilar batu.
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(52, 46, 48));
        g.draw(new Line2D.Double(x, y + 14, x + dir * 18, y + 18));
        // Gagang kayu obor.
        Path2D.Double handle = new Path2D.Double();
        handle.moveTo(x - 6, y);
        handle.lineTo(x + 6, y);
        handle.lineTo(x + 3.5, y + 32);
        handle.lineTo(x - 3.5, y + 32);
        handle.closePath();
        g.setPaint(new GradientPaint(0, (float) y, new Color(138, 82, 40), 0, (float) (y + 32), new Color(66, 36, 16)));
        g.fill(handle);
        g.setStroke(Theme.STROKE_1_25);
        g.setColor(INK);
        g.draw(handle);
        // Nyala api berlapis oranye → emas → inti putih hangat.
        Path2D.Double flame = new Path2D.Double();
        flame.moveTo(x, y - 28);
        flame.curveTo(x + 13, y - 14, x + 10, y + 2, x, y + 2);
        flame.curveTo(x - 10, y + 2, x - 13, y - 14, x, y - 28);
        g.setPaint(
                new GradientPaint(0, (float) (y - 28), new Color(255, 114, 28), 0, (float) y, new Color(255, 224, 96)));
        g.fill(flame);
        g.setColor(new Color(255, 250, 220));
        g.fill(new Ellipse2D.Double(x - 3.8, y - 12, 7.6, 11));
    }

    /**
     * Judul tipografi petualangan bergradasi emas hangat dengan drop shadow,
     * ekstrusi 3D perunggu, dan outline gelap.
     */
    static void paintAdventureTitle(Graphics2D g, String text, Font font, double cx, double cy,
            float outlineW, float extrudeY) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        GlyphVector gv = font.createGlyphVector(g.getFontRenderContext(), text);
        Rectangle2D vb = gv.getVisualBounds();
        double tx = cx - vb.getWidth() * 0.5 - vb.getX();
        double ty = cy - vb.getHeight() * 0.5 - vb.getY();
        Shape glyph = gv.getOutline((float) tx, (float) ty);
        Rectangle2D b = glyph.getBounds2D();

        AffineTransform old = g.getTransform();
        g.setStroke(new BasicStroke(outlineW + 2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.translate(0, extrudeY + 3.2);
        g.setColor(new Color(0, 0, 0, 128));
        g.draw(glyph);
        g.fill(glyph);

        g.setTransform(old);
        g.translate(0, extrudeY);
        g.setStroke(new BasicStroke(outlineW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(62, 28, 6));
        g.draw(glyph);
        g.fill(glyph);

        g.setTransform(old);
        g.setStroke(new BasicStroke(outlineW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(34, 15, 4));
        g.draw(glyph);

        g.setPaint(new LinearGradientPaint(0, (float) b.getMinY(), 0, (float) b.getMaxY(),
                new float[] { 0f, 0.36f, 0.72f, 1f },
                new Color[] { new Color(255, 250, 210), new Color(255, 218, 92),
                        new Color(238, 146, 30), new Color(182, 88, 14) }));
        g.fill(glyph);

        // Kilap tipis pada tepi atas huruf.
        g.setStroke(new BasicStroke(0.9f));
        g.setColor(new Color(255, 255, 240, 140));
        g.draw(glyph);
    }

    static BufferedImage buildRadialGlow(GraphicsConfiguration gc, int size, double scale, Color inner, Color mid) {
        int px = (int) Math.ceil(size * scale);
        BufferedImage img = Theme.compatibleImage(gc, px, px, Transparency.TRANSLUCENT);
        Graphics2D g = img.createGraphics();
        Theme.quality(g);
        g.scale(scale, scale);
        float half = size * 0.5f;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(half, half), half,
                new float[] { 0f, 0.46f, 1f },
                new Color[] { inner, mid, Theme.alpha(mid, 0) }));
        g.fill(new Ellipse2D.Double(0, 0, size, size));
        g.dispose();
        return img;
    }

    /**
     * Tombol bergaya game petualangan (bevel 3D tebal, gradasi hangat/zamrud, kilap
     * atas,
     * efek hover lift/scale, dan kompresi saat diklik) dengan cache sprite ketika
     * animasi diam.
     */
    static final class MenuButton {
        private static final int PAD = 14;
        final Rectangle2D.Double bounds = new Rectangle2D.Double();
        private final String label;
        private final String shortcut;
        private final Font font;
        private final Color topCol, botCol, hoverTop, skirtCol, rimCol, textCol, bloomCol;
        private final Runnable action;

        boolean hovered, pressed;
        private double hoverAnim, pressAnim;

        private BufferedImage cache;
        private int cw = -1, ch = -1, cScale = -1, cState = -1;

        private MenuButton(String label, String shortcut, Font font,
                Color topCol, Color botCol, Color hoverTop, Color skirtCol, Color rimCol, Color textCol,
                Color bloomCol, Runnable action) {
            this.label = label;
            this.shortcut = shortcut;
            this.font = font;
            this.topCol = topCol;
            this.botCol = botCol;
            this.hoverTop = hoverTop;
            this.skirtCol = skirtCol;
            this.rimCol = rimCol;
            this.textCol = textCol;
            this.bloomCol = bloomCol;
            this.action = action;
        }

        static MenuButton emerald(String label, String shortcut, Font font, Runnable action) {
            return new MenuButton(label, shortcut, font,
                    new Color(142, 234, 82), new Color(56, 158, 34),
                    new Color(172, 248, 114), new Color(28, 86, 16),
                    new Color(224, 255, 186), new Color(20, 44, 10),
                    new Color(132, 232, 78), action);
        }

        static MenuButton stone(String label, String shortcut, Font font, Runnable action) {
            return new MenuButton(label, shortcut, font,
                    new Color(96, 78, 62), new Color(54, 42, 34),
                    new Color(124, 100, 76), new Color(28, 20, 15),
                    new Color(232, 188, 112), CREAM_TEXT,
                    new Color(242, 188, 84), action);
        }

        void resetVisual() {
            hovered = false;
            pressed = false;
            hoverAnim = 0;
            pressAnim = 0;
        }

        boolean contains(Point2D p) {
            return bounds.contains(p);
        }

        void fire() {
            if (action != null)
                action.run();
        }

        double preferredWidth(Graphics2D g) {
            double w = g.getFontMetrics(font).stringWidth(label) + 34;
            if (shortcut != null) {
                w += 10 + Math.max(22, g.getFontMetrics(Theme.KEYCAP).stringWidth(shortcut) + 12);
            }
            return w;
        }

        void update(double dt) {
            hoverAnim = snap(Theme.approach(hoverAnim, hovered ? 1 : 0, 18, dt));
            pressAnim = snap(Theme.approach(pressAnim, pressed ? 1 : 0, 30, dt));
        }

        private static double snap(double v) {
            return v < 0.004 ? 0 : (v > 0.996 ? 1 : v);
        }

        void paint(Graphics2D g, double scale) {
            if (bounds.width <= 0 || bounds.height <= 0)
                return;
            boolean settled = (hoverAnim == 0 || hoverAnim == 1) && (pressAnim == 0 || pressAnim == 1);
            if (settled) {
                int bw = (int) Math.ceil(bounds.width);
                int bh = (int) Math.ceil(bounds.height);
                int sk = (int) Math.round(scale * 100);
                int st = (hoverAnim == 1 ? 1 : 0) | (pressAnim == 1 ? 2 : 0);
                if (cache == null || bw != cw || bh != ch || sk != cScale || st != cState) {
                    cw = bw;
                    ch = bh;
                    cScale = sk;
                    cState = st;
                    int lw = bw + PAD * 2;
                    int lh = bh + PAD * 2;
                    cache = Theme.compatibleImage(g.getDeviceConfiguration(),
                            (int) Math.ceil(lw * scale), (int) Math.ceil(lh * scale), Transparency.TRANSLUCENT);
                    Graphics2D cg = cache.createGraphics();
                    Theme.quality(cg);
                    cg.scale(scale, scale);
                    cg.translate(PAD - bounds.x, PAD - bounds.y);
                    paintDirect(cg);
                    cg.dispose();
                }
                g.drawImage(cache, (int) Math.round(bounds.x) - PAD, (int) Math.round(bounds.y) - PAD,
                        bw + PAD * 2, bh + PAD * 2, null);
                return;
            }
            paintDirect(g);
        }

        private void paintDirect(Graphics2D g0) {
            Graphics2D g = (Graphics2D) g0.create();
            double s = 1.0 + 0.032 * hoverAnim - 0.030 * pressAnim;
            double cx = bounds.getCenterX();
            double cy = bounds.getCenterY();
            g.translate(cx, cy);
            g.scale(s, s);
            g.translate(-cx, -cy);

            double x = bounds.x;
            double y = bounds.y;
            double w = bounds.width;
            double h = bounds.height;
            double rad = h * 0.44;
            double skirt = h >= 48 ? 5.2 : 3.4;
            double dy = pressAnim * (skirt * 0.78) - hoverAnim * 1.1;

            // Bayangan + bloom hover lembut.
            g.setColor(new Color(0, 0, 0, (int) (135 - 40 * pressAnim)));
            g.fill(new RoundRectangle2D.Double(x, y + skirt + 3.2, w, h, rad, rad));
            if (hoverAnim > 0.01) {
                for (int i = 3; i >= 1; i--) {
                    double grow = i * 2.8;
                    g.setColor(Theme.alpha(bloomCol, (int) ((26 * hoverAnim) / i)));
                    g.fill(new RoundRectangle2D.Double(x - grow, y + dy - grow, w + grow * 2, h + grow * 2,
                            rad + grow, rad + grow));
                }
            }

            // Bibir ekstrusi 3D di bawah tombol.
            RoundRectangle2D base = new RoundRectangle2D.Double(x, y + skirt, w, h, rad, rad);
            g.setColor(skirtCol);
            g.fill(base);
            g.setStroke(new BasicStroke(1.8f));
            g.setColor(INK);
            g.draw(base);

            // Permukaan tombol bergradasi satin.
            RoundRectangle2D face = new RoundRectangle2D.Double(x, y + dy, w, h, rad, rad);
            Color cTop = Theme.mix(topCol, hoverTop, hoverAnim);
            Color cBot = Theme.mix(botCol, topCol, 0.14 * hoverAnim);
            g.setPaint(new GradientPaint(0, (float) (y + dy), cTop, 0, (float) (y + dy + h), cBot));
            g.fill(face);

            // Kilap kaca melengkung di bagian atas tombol.
            Shape old = g.getClip();
            g.clip(face);
            g.setPaint(new GradientPaint(0, (float) (y + dy), new Color(255, 255, 255, (int) (96 + 26 * hoverAnim)),
                    0, (float) (y + dy + h * 0.48), new Color(255, 255, 255, 8)));
            g.fill(new RoundRectangle2D.Double(x + 4, y + dy + 1.5, w - 8, h * 0.46, rad * 0.9, rad * 0.9));
            g.setClip(old);

            // Rim bevel dalam + kontur gelap tegas.
            g.setStroke(Theme.STROKE_1_25);
            g.setColor(Theme.alpha(rimCol, (int) (145 + 75 * hoverAnim)));
            g.draw(new RoundRectangle2D.Double(x + 1.5, y + dy + 1.5, w - 3, h - 3, Math.max(2, rad - 1.5),
                    Math.max(2, rad - 1.5)));
            g.setStroke(new BasicStroke(1.8f));
            g.setColor(INK);
            g.draw(face);

            // Teks + badge shortcut opsional.
            g.setFont(font);
            FontMetrics fm = g.getFontMetrics();
            double lw = fm.stringWidth(label);
            double badgeW = shortcut != null ? Math.max(22, g.getFontMetrics(Theme.KEYCAP).stringWidth(shortcut) + 12)
                    : 0;
            double total = lw + (shortcut != null ? 10 + badgeW : 0);
            double tx = cx - total * 0.5;
            double tcy = cy + dy;
            double baseLine = tcy + (fm.getAscent() - fm.getDescent()) * 0.5;
            boolean darkText = textCol.getRed() + textCol.getGreen() + textCol.getBlue() < 260;
            g.setColor(darkText ? new Color(255, 255, 255, 95) : new Color(0, 0, 0, 140));
            g.drawString(label, (float) tx, (float) (baseLine + 1.3));
            g.setColor(textCol);
            g.drawString(label, (float) tx, (float) baseLine);

            if (shortcut != null) {
                double sx = tx + lw + 10;
                double sh = 20;
                RoundRectangle2D pill = new RoundRectangle2D.Double(sx, tcy - sh * 0.5, badgeW, sh, 7, 7);
                g.setColor(new Color(0, 0, 0, darkText ? 40 : 68));
                g.fill(pill);
                g.setStroke(Theme.STROKE_1);
                g.setColor(new Color(255, 255, 255, darkText ? 55 : 42));
                g.draw(pill);
                g.setFont(Theme.KEYCAP);
                UIButton.drawCentered(g, shortcut, sx + badgeW * 0.5, tcy, Theme.alpha(textCol, 205));
            }
            g.dispose();
        }
    }
}
