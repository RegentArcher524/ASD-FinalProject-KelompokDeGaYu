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
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.Timer;

/**
 * Layar Ending berupa animasi cutscene prosedural (~6,4 detik) di ruang akhir
 * zona lava
 * yang bertransisi halus menuju ucapan selamat dan End Credits (state
 * {@link GameScreen#ENDING}).
 *
 * Seluruh latar ruang lava, sprite berjalan/selebrasi petualang, peti
 * tertutup/terbuka,
 * pancaran sinar emas, koin, kilau, judul emas 3D, dan mask fade di-cache
 * sekali ke
 * {@link BufferedImage}; partikel memakai array pool tetap agar animasi ringan
 * tanpa lag.
 */
public final class EndingPanel extends JPanel {

    // =========================================================================
    // EDIT TEKS SUBTITEL CUTSCENE & END CREDITS DI SINI
    // =========================================================================
    private static final String CAPTION_SCENE_1 = "Setelah melewati empat zona berbahaya, peti harta karun akhirnya terlihat di depan mata...";
    private static final String CAPTION_SCENE_2 = "Peti kuno terbuka! Cahaya emas dan permata empat zona memancar terang!";

    private static final CreditLine[] CREDITS = {
            heading("MAZE ESCAPE"),
            line("Final Project · ES234317 Algorithm and Data Structures"),
            spacer(),
            heading("TIM PENGEMBANG"),
            line("Kelompok DeGaYu"),
            line("Anggota 1 — Pemodelan Peta, Graph & BFS"),
            line("Anggota 2 — Gameplay, State & Sistem Level"),
            line("Anggota 3 — UI/UX, Tema Visual & Audio"),
            spacer(),
            heading("ZONA PETUALANGAN"),
            line("Zona 1 · Permukaan / Tanah (Level 1–2)"),
            line("Zona 2 · Gua Bawah Tanah (Level 3–4)"),
            line("Zona 3 · Kota Bawah Tanah (Level 5–6)"),
            line("Zona 4 · Zona Lava (Level 7–8)"),
            spacer(),
            heading("TEKNOLOGI & ALGORITMA"),
            line("Java 17 · Swing · Java2D Procedural Rendering"),
            line("Breadth-First Search (BFS) Shortest-Route Hint"),
            spacer(),
            heading("UCAPAN TERIMA KASIH"),
            line("Dosen Pengampu & Asisten Laboratorium ES234317"),
            line("Teman-teman yang membantu uji coba & playtesting"),
            line("Terima kasih sudah menaklukkan seluruh labirin!")
    };

    private record CreditLine(int kind, String text) {
    }

    private static final int KIND_HEADING = 0;
    private static final int KIND_LINE = 1;
    private static final int KIND_SPACER = 2;

    private static CreditLine heading(String text) {
        return new CreditLine(KIND_HEADING, text);
    }

    private static CreditLine line(String text) {
        return new CreditLine(KIND_LINE, text);
    }

    private static CreditLine spacer() {
        return new CreditLine(KIND_SPACER, "");
    }

    private enum Phase {
        CUTSCENE, CREDITS_SCROLL, DONE
    }

    // Penanda waktu cutscene (detik).
    private static final double T_WALK_START = 0.15;
    private static final double T_WALK_END = 2.55;
    private static final double T_SHAKE_START = 2.60;
    private static final double T_CHEST_OPEN = 2.95;
    private static final double T_CELEBRATE = 3.25;
    private static final double T_CREDITS_START = 6.40;
    private static final double T_CREDITS_FADE = 0.95;
    private static final double SCROLL_SPEED = 48.0;

    // Ukuran sprite pra-render (piksel logis).
    private static final int HERO_SIZE = 132;
    private static final int CELEB_W = 168;
    private static final int CELEB_H = 180;
    private static final int CHEST_SIZE = 150;
    private static final int BURST_SIZE = 440;
    private static final int COIN_SIZE = 24;
    private static final int SPARK_SIZE = 26;
    private static final int DUST_SIZE = 22;
    private static final int TITLE_W = 460;
    private static final int TITLE_H = 84;
    private static final int FADE_H = 38;

    // Pool partikel tetap agar bebas alokasi GC di loop animasi.
    private static final int MAX_COINS = 28;
    private static final int MAX_SPARKS = 20;
    private static final int MAX_DUST = 16;
    private final double[][] coins = new double[MAX_COINS][7]; // {x, y, vx, vy, size, age, life}
    private final double[][] sparks = new double[MAX_SPARKS][6]; // {x, y, vx, vy, age, life}
    private final double[][] dusts = new double[MAX_DUST][5]; // {x, y, vx, age, life}
    private int dustCursor;

    // Tipografi & warna konstan.
    private static final Font EYEBROW_FONT = Theme.tracked(Theme.font(Font.BOLD, 11f), 0.10f);
    private static final Font TITLE_FONT = Theme.font(Font.BOLD, 46f);
    private static final Font HERO_SUB = Theme.font(Font.PLAIN, 16f);
    private static final Font CAPTION_FONT = Theme.font(Font.ITALIC, 15f);
    private static final Font CREDIT_HEAD = Theme.tracked(Theme.font(Font.BOLD, 12.5f), 0.09f);
    private static final Font CREDIT_BODY = Theme.font(Font.PLAIN, 14f);
    private static final Font SUMMARY_HEAD = Theme.tracked(Theme.font(Font.BOLD, 11f), 0.08f);
    private static final Font SUMMARY_BODY = Theme.font(Font.PLAIN, 12.5f);
    private static final Font BTN_FONT = Theme.font(Font.BOLD, 13f);

    private static final Color GOLD = new Color(255, 210, 82);
    private static final Color GOLD_LIGHT = new Color(255, 242, 168);
    private static final Color TEXT_MAIN = new Color(255, 246, 232);
    private static final Color TEXT_SOFT = new Color(228, 208, 184);
    private static final Color SCRIM_COLOR = new Color(11, 6, 5);
    private static final Color BOX_BG = new Color(22, 12, 10);
    private static final Color STAT_BG = new Color(255, 204, 72, 28);
    private static final Color STAT_BORDER = new Color(255, 214, 98, 125);
    private static final Color DIVIDER_COL = new Color(255, 214, 98, 42);
    private static final Color EMBER_COL = new Color(255, 182, 74);
    private static final Color INK = new Color(34, 21, 14, 235);
    private static final Color FLASH_COL = new Color(255, 246, 205);
    private static final Color SHADOW_COL = new Color(0, 0, 0, 118);
    private static final Color LETTERBOX_COL = new Color(8, 4, 4, 236);
    private static final Color FLAME_OUTER = new Color(255, 118, 28, 225);
    private static final Color FLAME_INNER = new Color(255, 236, 132, 235);
    private static final Color FLOOR_GLOW = new Color(255, 212, 92);

    private final LevelProgress progress;
    private final Runnable onLevelSelect;
    private final MainMenuPanel.MenuButton skipBtn;
    private final MainMenuPanel.MenuButton levelSelectBtn;
    private final MainMenuPanel.MenuButton menuBtn;
    private final List<MainMenuPanel.MenuButton> doneButtons;
    private MainMenuPanel.MenuButton pressedButton;

    private final List<List<CreditLine>> sections = new ArrayList<>();
    private final Rectangle2D.Double creditsBox = new Rectangle2D.Double();
    private final Ellipse2D.Double emberScratch = new Ellipse2D.Double();
    private final Path2D.Double flameScratch = new Path2D.Double();
    private double groundY, pedX, startX, stopX, chestBaseY, brazierLeftX, brazierRightX;

    private Phase phase = Phase.CUTSCENE;
    private boolean chestOpened;
    private double dustAccum;
    private double sparkAccum;
    private double scrollOffset;
    private double totalCreditsHeight;
    private double time;
    private long lastNanos;
    private final Timer timer;
    private final Random rng = new Random();

    private String eyebrowText = "PETUALANGAN TAMAT";
    private String summaryText = "";

    // Buffer cache statis (dibangun ulang hanya saat ukuran jendela atau scale
    // berubah).
    private BufferedImage chamberCache;
    private BufferedImage creditsBoxCache;
    private BufferedImage topFadeMask, botFadeMask;
    private BufferedImage titleSprite;
    private BufferedImage chestClosedSprite, chestOpenSprite, goldBurstSprite;
    private BufferedImage coinSprite, sparkleSprite, dustSprite;
    private final BufferedImage[] walkSprites = new BufferedImage[3];
    private BufferedImage celebrateSprite;
    private int cacheW = -1, cacheH = -1, cacheScaleKey = -1;

    public EndingPanel(LevelProgress progress, Runnable onLevelSelect, Runnable onMainMenu) {
        this.progress = progress;
        this.onLevelSelect = onLevelSelect;
        setOpaque(true);
        setFocusable(true);
        setBackground(SCRIM_COLOR);
        setPreferredSize(new Dimension(1180, 820));

        groupSections();

        skipBtn = MainMenuPanel.MenuButton.stone("Skip / Lewati", "ESC", BTN_FONT, this::skipToEnd);
        levelSelectBtn = MainMenuPanel.MenuButton.stone("Pilih Level", null, BTN_FONT, onLevelSelect);
        menuBtn = MainMenuPanel.MenuButton.emerald("Kembali ke Menu Utama", null, BTN_FONT, onMainMenu);
        doneButtons = List.of(levelSelectBtn, menuBtn);

        installMouse();
        installKeys();

        timer = new Timer(16, e -> tick());
        timer.setCoalesce(true);
    }

    private void groupSections() {
        List<CreditLine> current = null;
        double h = 0;
        for (CreditLine c : CREDITS) {
            if (c.kind == KIND_SPACER) {
                h += 22;
                continue;
            }
            if (c.kind == KIND_HEADING) {
                current = new ArrayList<>();
                sections.add(current);
                h += 30;
            } else {
                if (current == null) {
                    current = new ArrayList<>();
                    sections.add(current);
                }
                h += 24;
            }
            current.add(c);
        }
        totalCreditsHeight = h;
    }

    /**
     * Memulai cutscene penutup dari Adegan 1 untuk level terakhir beserta ringkasan
     * skor.
     */
    public void showEnding(LevelData level, int moves, int optimalMoves, int hintsUsed, int stars) {
        eyebrowText = "PETUALANGAN TAMAT · LEVEL " + level.number() + " SELESAI";
        String opt = optimalMoves >= 0 ? String.valueOf(optimalMoves) : "–";
        summaryText = "Bintang " + stars + "/3  ·  Langkah " + moves + "  ·  Terpendek (BFS) " + opt
                + "  ·  Hint " + hintsUsed + "  ·  Total " + progress.totalStars() + "/" + progress.maxStars();
        phase = Phase.CUTSCENE;
        chestOpened = false;
        time = 0;
        lastNanos = 0;
        dustAccum = 0;
        sparkAccum = 0;
        scrollOffset = -1;
        clearParticles();
        pressedButton = null;
        skipBtn.resetVisual();
        for (MainMenuPanel.MenuButton b : doneButtons)
            b.resetVisual();
        if (!timer.isRunning())
            timer.start();
        repaint();
    }

    public void setActive(boolean active) {
        if (!active) {
            timer.stop();
            pressedButton = null;
            setCursor(Cursor.getDefaultCursor());
        } else {
            lastNanos = 0;
            if (!timer.isRunning())
                timer.start();
            repaint();
        }
    }

    private void skipToEnd() {
        phase = Phase.DONE;
        chestOpened = true;
        if (time < T_CREDITS_START + T_CREDITS_FADE) {
            time = T_CREDITS_START + T_CREDITS_FADE;
        }
        pressedButton = null;
        skipBtn.resetVisual();
        for (MainMenuPanel.MenuButton b : doneButtons)
            b.resetVisual();
        setCursor(Cursor.getDefaultCursor());
        repaint();
    }

    private void clearParticles() {
        for (double[] c : coins)
            c[6] = 0;
        for (double[] s : sparks)
            s[5] = 0;
        for (double[] d : dusts)
            d[4] = 0;
    }

    private void spawnTreasureBurst() {
        double ox = pedX;
        double oy = chestBaseY - 22;
        for (int i = 0; i < MAX_COINS; i++) {
            double angle = -Math.PI * 0.5 + (rng.nextDouble() - 0.5) * 1.45;
            double speed = 220 + rng.nextDouble() * 270;
            coins[i][0] = ox + (rng.nextDouble() - 0.5) * 38;
            coins[i][1] = oy;
            coins[i][2] = Math.cos(angle) * speed;
            coins[i][3] = Math.sin(angle) * speed;
            coins[i][4] = 0.72 + rng.nextDouble() * 0.52;
            coins[i][5] = 0;
            coins[i][6] = 1.9 + rng.nextDouble() * 1.2;
        }
        for (int i = 0; i < MAX_SPARKS; i++) {
            resetSpark(sparks[i], true);
        }
    }

    private void resetSpark(double[] s, boolean burst) {
        s[0] = pedX + (rng.nextDouble() - 0.5) * (burst ? 110 : 170);
        s[1] = chestBaseY - 12 - rng.nextDouble() * (burst ? 50 : 95);
        s[2] = (rng.nextDouble() - 0.5) * (burst ? 120 : 28);
        s[3] = -(burst ? 65 + rng.nextDouble() * 130 : 26 + rng.nextDouble() * 48);
        s[4] = 0;
        s[5] = 0.75 + rng.nextDouble() * 0.95;
    }

    private void spawnDust(double x, double y) {
        double[] d = dusts[dustCursor];
        dustCursor = (dustCursor + 1) % MAX_DUST;
        d[0] = x;
        d[1] = y;
        d[2] = -28 - rng.nextDouble() * 26;
        d[3] = 0;
        d[4] = 0.42;
    }

    private void installKeys() {
        for (String k : new String[] { "SPACE", "ENTER", "ESCAPE" }) {
            getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(k), "ending_" + k);
            getActionMap().put("ending_" + k, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (!isShowing())
                        return;
                    if (phase != Phase.DONE) {
                        skipToEnd();
                    } else if ("ESCAPE".equals(k)) {
                        onLevelSelect.run();
                    }
                }
            });
        }
    }

    private List<MainMenuPanel.MenuButton> activeButtons() {
        return phase == Phase.DONE ? doneButtons : List.of(skipBtn);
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
                MainMenuPanel.MenuButton b = hit(e.getPoint());
                if (b != null) {
                    pressedButton = b;
                    b.pressed = true;
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                MainMenuPanel.MenuButton b = pressedButton;
                pressedButton = null;
                if (b != null) {
                    b.pressed = false;
                    if (b.contains(e.getPoint()))
                        b.fire();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                skipBtn.hovered = false;
                skipBtn.pressed = false;
                for (MainMenuPanel.MenuButton b : doneButtons) {
                    b.hovered = false;
                    b.pressed = false;
                }
                setCursor(Cursor.getDefaultCursor());
            }
        };
        addMouseListener(adapter);
        addMouseMotionListener(adapter);
    }

    private MainMenuPanel.MenuButton hit(Point2D p) {
        for (MainMenuPanel.MenuButton b : activeButtons()) {
            if (b.contains(p))
                return b;
        }
        return null;
    }

    private void updateHover(Point2D p) {
        MainMenuPanel.MenuButton top = hit(p);
        for (MainMenuPanel.MenuButton b : activeButtons())
            b.hovered = (b == top);
        setCursor(top != null ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = lastNanos == 0 ? 1 / 60.0 : Math.min(0.05, (now - lastNanos) / 1e9);
        lastNanos = now;
        time += dt;

        // Debu langkah selama Adegan 1.
        if (phase == Phase.CUTSCENE && time >= T_WALK_START && time <= T_WALK_END && cacheW > 0) {
            dustAccum += dt;
            if (dustAccum >= 0.14) {
                dustAccum = 0;
                double u = (time - T_WALK_START) / (T_WALK_END - T_WALK_START);
                double hx = startX + (stopX - startX) * Theme.easeInOutCubic(u);
                spawnDust(hx - 24, groundY - 4);
            }
        }

        // Momen peti terbuka pada Adegan 2.
        if (!chestOpened && time >= T_CHEST_OPEN && cacheW > 0) {
            chestOpened = true;
            spawnTreasureBurst();
        }

        // Kilau tambahan lembut sementara peti terbuka.
        if (chestOpened) {
            sparkAccum += dt;
            if (sparkAccum >= 0.16) {
                sparkAccum = 0;
                for (double[] s : sparks) {
                    if (s[5] <= 0) {
                        resetSpark(s, false);
                        break;
                    }
                }
            }
        }

        updateParticles(dt);

        // Transisi otomatis dari cutscene ke rolling End Credits lalu selesai.
        if (phase == Phase.CUTSCENE && time >= T_CREDITS_START) {
            phase = Phase.CREDITS_SCROLL;
            scrollOffset = creditsBox.height > 0 ? creditsBox.height + 16 : -1;
        } else if (phase == Phase.CREDITS_SCROLL && creditsBox.height > 0) {
            if (scrollOffset == -1) {
                scrollOffset = creditsBox.height + 16;
            } else {
                scrollOffset -= SCROLL_SPEED * dt;
                if (scrollOffset + totalCreditsHeight < -12) {
                    phase = Phase.DONE;
                }
            }
        }

        for (MainMenuPanel.MenuButton b : activeButtons())
            b.update(dt);
        repaint();
    }

    private void updateParticles(double dt) {
        double floorBounce = groundY - 8;
        for (double[] c : coins) {
            if (c[6] <= 0)
                continue;
            c[5] += dt;
            if (c[5] >= c[6]) {
                c[6] = 0;
                continue;
            }
            c[3] += 620 * dt;
            c[0] += c[2] * dt;
            c[1] += c[3] * dt;
            if (c[1] > floorBounce) {
                c[1] = floorBounce;
                c[3] = -Math.abs(c[3]) * 0.42;
                c[2] *= 0.72;
            }
        }
        for (double[] s : sparks) {
            if (s[5] <= 0)
                continue;
            s[4] += dt;
            if (s[4] >= s[5]) {
                s[5] = 0;
                continue;
            }
            s[0] += s[2] * dt;
            s[1] += s[3] * dt;
            s[2] *= 0.96;
        }
        for (double[] d : dusts) {
            if (d[4] <= 0)
                continue;
            d[3] += dt;
            if (d[3] >= d[4]) {
                d[4] = 0;
                continue;
            }
            d[0] += d[2] * dt;
            d[1] -= 12 * dt;
        }
    }

    // ==================================================================
    // Pre-rendered caches
    private void ensureCaches(GraphicsConfiguration gc, int w, int h, double scale) {
        int sk = (int) Math.round(scale * 100);
        if (chamberCache != null && w == cacheW && h == cacheH && sk == cacheScaleKey)
            return;
        cacheW = w;
        cacheH = h;
        cacheScaleKey = sk;

        double cx = w * 0.5;
        groundY = h * 0.69;
        pedX = cx + 92;
        startX = Math.max(84, cx - 340);
        stopX = pedX - 118;
        chestBaseY = groundY - 62;
        double archW = Math.min(540, w * 0.48);
        brazierLeftX = cx - archW * 0.5 - 32;
        brazierRightX = cx + archW * 0.5 + 32;

        double boxW = Math.min(760, w - 96);
        double boxTop = 192;
        double boxBot = h - 102;
        creditsBox.setRect((w - boxW) * 0.5, boxTop, boxW, Math.max(240, boxBot - boxTop));
        if (scrollOffset == -1)
            scrollOffset = creditsBox.height + 16;

        // 1. Ruang inti zona lava statis.
        chamberCache = Theme.compatibleImage(gc, (int) Math.ceil(w * scale), (int) Math.ceil(h * scale),
                Transparency.OPAQUE);
        Graphics2D cg = chamberCache.createGraphics();
        Theme.quality(cg);
        cg.scale(scale, scale);
        paintLavaSanctuary(cg, w, h, groundY, pedX);
        cg.dispose();

        // 2. Bingkai semi-transparan untuk End Credits.
        int bw = (int) Math.ceil(creditsBox.width);
        int bh = (int) Math.ceil(creditsBox.height);
        creditsBoxCache = Theme.compatibleImage(gc, (int) Math.ceil(bw * scale), (int) Math.ceil(bh * scale),
                Transparency.TRANSLUCENT);
        Graphics2D bg = creditsBoxCache.createGraphics();
        Theme.quality(bg);
        bg.scale(scale, scale);
        double rad = 24;
        RoundRectangle2D box = new RoundRectangle2D.Double(1, 1, bw - 2, bh - 2, rad, rad);
        bg.setColor(new Color(BOX_BG.getRed(), BOX_BG.getGreen(), BOX_BG.getBlue(), 218));
        bg.fill(box);
        bg.setStroke(Theme.STROKE_2);
        bg.setColor(new Color(0, 0, 0, 180));
        bg.draw(box);
        bg.setStroke(Theme.STROKE_1_25);
        bg.setColor(new Color(255, 212, 96, 108));
        bg.draw(new RoundRectangle2D.Double(2.4, 2.4, bw - 4.8, bh - 4.8, rad - 1.5, rad - 1.5));
        bg.dispose();

        // 3. Mask fade atas & bawah scrolling credits.
        int fh = (int) Math.ceil(FADE_H * scale);
        topFadeMask = Theme.compatibleImage(gc, 2, fh, Transparency.TRANSLUCENT);
        Graphics2D tf = topFadeMask.createGraphics();
        tf.scale(1, scale);
        tf.setPaint(new GradientPaint(0, 0, new Color(BOX_BG.getRed(), BOX_BG.getGreen(), BOX_BG.getBlue(), 230),
                0, FADE_H, new Color(BOX_BG.getRed(), BOX_BG.getGreen(), BOX_BG.getBlue(), 0)));
        tf.fillRect(0, 0, 2, FADE_H);
        tf.dispose();

        botFadeMask = Theme.compatibleImage(gc, 2, fh, Transparency.TRANSLUCENT);
        Graphics2D bf = botFadeMask.createGraphics();
        bf.scale(1, scale);
        bf.setPaint(new GradientPaint(0, 0, new Color(BOX_BG.getRed(), BOX_BG.getGreen(), BOX_BG.getBlue(), 0),
                0, FADE_H, new Color(BOX_BG.getRed(), BOX_BG.getGreen(), BOX_BG.getBlue(), 230)));
        bf.fillRect(0, 0, 2, FADE_H);
        bf.dispose();

        // 4. Judul emas 3D "Selamat!".
        titleSprite = Theme.compatibleImage(gc, (int) Math.ceil(TITLE_W * scale), (int) Math.ceil(TITLE_H * scale),
                Transparency.TRANSLUCENT);
        Graphics2D tg = titleSprite.createGraphics();
        Theme.quality(tg);
        tg.scale(scale, scale);
        MainMenuPanel.paintAdventureTitle(tg, "Selamat!", TITLE_FONT, TITLE_W * 0.5, TITLE_H * 0.48, 5.4f, 3.6f);
        tg.dispose();

        // 5. Sprite peti harta karun tertutup & terbuka + pancaran sinar emas.
        chestClosedSprite = renderChestSprite(gc, scale, false);
        chestOpenSprite = renderChestSprite(gc, scale, true);
        goldBurstSprite = renderSunburstSprite(gc, BURST_SIZE, scale);
        coinSprite = renderCoinSprite(gc, COIN_SIZE, scale);

        int spPx = (int) Math.ceil(SPARK_SIZE * scale);
        sparkleSprite = Theme.compatibleImage(gc, spPx, spPx, Transparency.TRANSLUCENT);
        Graphics2D sg = sparkleSprite.createGraphics();
        Theme.quality(sg);
        sg.scale(scale, scale);
        MazeRenderer.paintSparkleStar(sg, SPARK_SIZE * 0.5, SPARK_SIZE * 0.5, SPARK_SIZE * 0.45, GOLD_LIGHT);
        sg.dispose();

        dustSprite = MainMenuPanel.buildRadialGlow(gc, DUST_SIZE, scale,
                new Color(224, 198, 174, 155), new Color(168, 134, 108, 42));

        // 6. Sprite karakter petualang berjalan ke kanan (3 frame) & pose selebrasi
        // mengangkat permata.
        buildHeroSprites(gc, scale);
    }

    private static void paintLavaSanctuary(Graphics2D g, int w, int h, double groundY, double pedX) {
        double cx = w * 0.5;
        // Langit-langit gua vulkanik gelap dengan pendaran merah-oranye di tengah.
        g.setPaint(new LinearGradientPaint(0, 0, 0, h,
                new float[] { 0f, 0.48f, 0.72f, 1f },
                new Color[] { new Color(18, 7, 7), new Color(46, 16, 12), new Color(92, 28, 14),
                        new Color(28, 10, 8) }));
        g.fillRect(0, 0, w, h);

        g.setPaint(new RadialGradientPaint(new Point2D.Double(pedX, groundY - 95), (float) (w * 0.46),
                new float[] { 0f, 0.48f, 1f },
                new Color[] { new Color(255, 138, 46, 118), new Color(186, 48, 18, 48), new Color(0, 0, 0, 0) }));
        g.fillRect(0, 0, w, h);

        // Tekstur dinding batu obsidian belakang.
        Random rng = new Random(88);
        int bw = 72;
        int bh = 36;
        for (int row = 0; row * bh < groundY; row++) {
            int shift = (row % 2 == 0) ? 0 : -bw / 2;
            for (int bx = shift; bx < w; bx += bw) {
                int v = rng.nextInt(14) - 7;
                g.setColor(v > 0 ? new Color(255, 196, 172, v) : new Color(0, 0, 0, -v * 2));
                g.fillRect(bx + 1, row * bh + 1, bw - 2, bh - 2);
            }
        }

        // Gerbang lengkung obsidian megah di belakang ruang harta karun.
        double archW = Math.min(540, w * 0.48);
        double archH = groundY - 102;
        double archX = cx - archW * 0.5;
        double archY = groundY - archH;
        RoundRectangle2D.Double arch = new RoundRectangle2D.Double(archX, archY, archW, archH + 90, archW * 0.5,
                archW * 0.5);
        g.setPaint(new LinearGradientPaint(0, (float) archY, 0, (float) groundY,
                new float[] { 0f, 0.52f, 0.85f, 1f },
                new Color[] { new Color(24, 9, 9), new Color(68, 22, 13), new Color(148, 48, 16),
                        new Color(218, 92, 24) }));
        g.fill(arch);

        // Siluet tebing vulkanik & pendaran kabut hangat di kedalaman gerbang.
        Shape prevClip = g.getClip();
        g.clip(arch);
        Path2D.Double farRidge = new Path2D.Double();
        farRidge.moveTo(archX - 10, groundY);
        farRidge.lineTo(archX + archW * 0.14, groundY - archH * 0.34);
        farRidge.lineTo(archX + archW * 0.28, groundY - archH * 0.22);
        farRidge.lineTo(archX + archW * 0.46, groundY - archH * 0.44);
        farRidge.lineTo(archX + archW * 0.64, groundY - archH * 0.27);
        farRidge.lineTo(archX + archW * 0.82, groundY - archH * 0.39);
        farRidge.lineTo(archX + archW + 10, groundY);
        farRidge.closePath();
        g.setColor(new Color(44, 14, 11, 185));
        g.fill(farRidge);

        Path2D.Double nearRidge = new Path2D.Double();
        nearRidge.moveTo(archX - 10, groundY);
        nearRidge.lineTo(archX + archW * 0.20, groundY - archH * 0.19);
        nearRidge.lineTo(archX + archW * 0.38, groundY - archH * 0.11);
        nearRidge.lineTo(archX + archW * 0.58, groundY - archH * 0.24);
        nearRidge.lineTo(archX + archW * 0.77, groundY - archH * 0.15);
        nearRidge.lineTo(archX + archW + 10, groundY);
        nearRidge.closePath();
        g.setColor(new Color(30, 11, 10, 210));
        g.fill(nearRidge);

        g.setPaint(new GradientPaint(0, (float) (groundY - 120), new Color(255, 132, 42, 0),
                0, (float) groundY, new Color(255, 152, 48, 128)));
        g.fillRect((int) archX, (int) (groundY - 120), (int) archW, 120);
        g.setClip(prevClip);

        g.setStroke(new BasicStroke(22f));
        g.setColor(new Color(22, 12, 14));
        g.draw(arch);
        g.setStroke(new BasicStroke(16f));
        g.setColor(new Color(52, 34, 38));
        g.draw(arch);
        // Sambungan blok batu pada pilar sisi lengkungan.
        g.setStroke(Theme.STROKE_1_5);
        g.setColor(new Color(18, 9, 10, 190));
        for (double sy = groundY - 42; sy > archY + archW * 0.25; sy -= 42) {
            g.draw(new Line2D.Double(archX - 8, sy, archX + 8, sy));
            g.draw(new Line2D.Double(archX + archW - 8, sy, archX + archW + 8, sy));
        }
        g.setStroke(new BasicStroke(2.2f));
        g.setColor(new Color(255, 138, 58, 135));
        g.draw(new RoundRectangle2D.Double(archX + 8, archY + 8, archW - 16, archH + 74, archW * 0.48, archW * 0.48));

        // Air terjun magma menyala simetris beserta kabut percikan di kaki jembatan.
        double[] fallsX = { w * 0.16, w * 0.84 };
        for (double fx : fallsX) {
            g.setPaint(new RadialGradientPaint(new Point2D.Double(fx, groundY * 0.55), 54f,
                    new float[] { 0f, 1f }, new Color[] { new Color(255, 108, 28, 72), new Color(255, 108, 28, 0) }));
            g.fill(new Rectangle2D.Double(fx - 54, 0, 108, groundY));
            g.setPaint(new GradientPaint(0, 0, new Color(255, 92, 22, 165), 0, (float) groundY,
                    new Color(255, 212, 86, 225)));
            g.fill(new Rectangle2D.Double(fx - 15, 0, 30, groundY));
            g.setColor(new Color(255, 168, 52, 135));
            g.fill(new Rectangle2D.Double(fx - 9, 0, 18, groundY));
            g.setColor(new Color(255, 248, 204, 155));
            g.fill(new Rectangle2D.Double(fx - 4, 0, 8, groundY));
            g.setPaint(new RadialGradientPaint(new Point2D.Double(fx, groundY), 48f,
                    new float[] { 0f, 0.55f, 1f },
                    new Color[] { new Color(255, 232, 140, 195), new Color(255, 126, 36, 95),
                            new Color(255, 92, 20, 0) }));
            g.fill(new Ellipse2D.Double(fx - 48, groundY - 34, 96, 60));
        }

        // Sepasang anglo api obsidian di kiri & kanan luar gerbang.
        paintBrazier(g, archX - 32, groundY);
        paintBrazier(g, archX + archW + 32, groundY);

        // Pilar obsidian retak bara mengapit kiri & kanan panggung.
        double colW = Theme.clamp(w * 0.085, 68, 108);
        paintObsidianColumn(g, 0, h, colW, true);
        paintObsidianColumn(g, w - colW, h, colW, false);

        // Stalaktit bergerigi berlapis yang tetap terlihat jelas di bawah bar
        // letterbox.
        paintStalactites(g, w, 18, 92, 146, 0.72, new Color(34, 14, 14, 210), false);
        paintStalactites(g, w, 14, 80, 132, 0.68, new Color(16, 7, 8, 244), true);

        // Kolam lava menyala dengan arus panas & lempeng kerak basal gelap.
        double lavaTop = groundY + 52;
        double lavaH = Math.max(40, h - lavaTop);
        g.setPaint(new LinearGradientPaint(0, (float) lavaTop, 0, h,
                new float[] { 0f, 0.35f, 0.78f, 1f },
                new Color[] { new Color(255, 152, 36), new Color(242, 88, 20), new Color(168, 38, 12),
                        new Color(96, 18, 8) }));
        g.fill(new Rectangle2D.Double(0, lavaTop, w, lavaH));
        for (int i = 0; i < 6; i++) {
            double ry = lavaTop + 16 + i * (lavaH * 0.14);
            double rx = ((i * 211) % Math.max(200, w - 180)) + 24;
            double rw = 120 + (i % 3) * 65;
            g.setColor(new Color(255, 224, 108, i < 3 ? 130 : 75));
            g.fill(new RoundRectangle2D.Double(rx, ry, rw, 7 - (i % 2) * 2, 8, 8));
        }
        for (int i = 0; i < 5; i++) {
            double kx = w * (0.08 + i * 0.20) + ((i % 2 == 0) ? -12 : 18);
            double ky = lavaTop + 26 + (i % 3) * (lavaH * 0.17);
            double kw = 76 + (i % 2) * 38;
            g.setColor(new Color(44, 20, 18, 195));
            g.fill(new RoundRectangle2D.Double(kx, ky, kw, 14, 12, 12));
            g.setStroke(Theme.STROKE_1);
            g.setColor(new Color(255, 178, 66, 130));
            g.draw(new Line2D.Double(kx + 8, ky + 13, kx + kw - 8, ky + 13));
        }

        // Lantai jembatan batu basal berbevel tempat karakter berjalan.
        g.setPaint(new GradientPaint(0, (float) groundY, new Color(76, 54, 58), 0, (float) (groundY + 54),
                new Color(32, 19, 21)));
        g.fill(new Rectangle2D.Double(0, groundY, w, 54));
        g.setPaint(new GradientPaint(0, (float) groundY, new Color(102, 72, 74), 0, (float) (groundY + 12),
                new Color(64, 44, 48)));
        g.fill(new Rectangle2D.Double(0, groundY, w, 12));
        for (int x = 0, idx = 0; x < w; x += 64, idx++) {
            if (idx % 2 == 0) {
                g.setColor(new Color(255, 196, 166, 10));
                g.fillRect(x + 1, (int) groundY + 12, 62, 41);
            }
            g.setStroke(Theme.STROKE_1_5);
            g.setColor(new Color(14, 6, 6, 190));
            g.draw(new Line2D.Double(x, groundY, x, groundY + 54));
        }
        g.setStroke(Theme.STROKE_1_25);
        g.setColor(new Color(16, 7, 8, 165));
        g.draw(new Line2D.Double(0, groundY + 12, w, groundY + 12));
        g.setStroke(new BasicStroke(2.2f));
        g.setColor(new Color(255, 152, 72, 195));
        g.draw(new Line2D.Double(0, groundY, w, groundY));
        g.setStroke(Theme.STROKE_2);
        g.setColor(INK);
        g.draw(new Line2D.Double(0, groundY + 53, w, groundY + 53));
        g.setPaint(new GradientPaint(0, (float) (groundY + 54), new Color(24, 10, 10, 190), 0, (float) (groundY + 80),
                new Color(24, 10, 10, 0)));
        g.fill(new Rectangle2D.Double(0, groundY + 54, w, 26));

        // Bayangan lembut & altar bertingkat obsidian berlapis emas untuk peti harta
        // karun.
        g.setColor(new Color(0, 0, 0, 125));
        g.fill(new Ellipse2D.Double(pedX - 110, groundY - 5, 220, 18));
        paintPedestalStep(g, pedX, groundY - 22, 196, 26);
        paintPedestalStep(g, pedX, groundY - 46, 148, 26);

        // Vignette sinematik lembut di tepi layar.
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, h * 0.5), (float) (Math.hypot(w, h) * 0.58),
                new float[] { 0f, 0.62f, 1f },
                new Color[] { new Color(0, 0, 0, 0), new Color(0, 0, 0, 0), new Color(4, 2, 2, 152) }));
        g.fillRect(0, 0, w, h);
    }

    private static void paintStalactites(Graphics2D g, int w, int teeth, double minDrop, double maxDrop,
            double centerDip, Color fill, boolean rimGlow) {
        Path2D.Double stal = new Path2D.Double();
        stal.moveTo(0, 0);
        double tw = w / (double) teeth;
        double span = maxDrop - minDrop;
        for (int i = 0; i < teeth; i++) {
            double midX = i * tw + tw * 0.5;
            double edgeDist = Math.abs(midX / w - 0.5) * 2.0; // 0 di tengah, 1 di tepi.
            double scale = centerDip + (1.0 - centerDip) * edgeDist * edgeDist;
            double hash = ((i * 37 + teeth * 13) % 100) / 100.0;
            double drop = (minDrop + hash * span) * scale;
            stal.lineTo(midX, drop);
            stal.lineTo((i + 1) * tw, 52 * scale);
        }
        stal.lineTo(w, 0);
        stal.closePath();
        g.setColor(fill);
        g.fill(stal);
        if (rimGlow) {
            g.setStroke(Theme.STROKE_1);
            g.setColor(new Color(255, 112, 42, 62));
            g.draw(stal);
        }
    }

    private static void paintBrazier(Graphics2D g, double cx, double groundY) {
        // Halo cahaya hangat statis di sekitar mangkuk api.
        double bowlY = groundY - 82;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, bowlY - 14), 86f,
                new float[] { 0f, 0.5f, 1f },
                new Color[] { new Color(255, 158, 48, 128), new Color(236, 78, 22, 46), new Color(236, 78, 22, 0) }));
        g.fill(new Ellipse2D.Double(cx - 86, bowlY - 100, 172, 172));
        // Tiang & kaki besi obsidian.
        RoundRectangle2D.Double base = new RoundRectangle2D.Double(cx - 19, groundY - 14, 38, 14, 6, 6);
        RoundRectangle2D.Double stem = new RoundRectangle2D.Double(cx - 7, bowlY + 12, 14, groundY - bowlY - 22, 4, 4);
        Path2D.Double bowl = new Path2D.Double();
        bowl.moveTo(cx - 24, bowlY);
        bowl.lineTo(cx + 24, bowlY);
        bowl.lineTo(cx + 15, bowlY + 18);
        bowl.lineTo(cx - 15, bowlY + 18);
        bowl.closePath();
        GradientPaint iron = new GradientPaint((float) (cx - 24), 0, new Color(82, 58, 62),
                (float) (cx + 24), 0, new Color(30, 18, 20));
        g.setPaint(iron);
        g.fill(stem);
        g.fill(base);
        g.fill(bowl);
        g.setStroke(Theme.STROKE_1_5);
        g.setColor(INK);
        g.draw(stem);
        g.draw(base);
        g.draw(bowl);
        g.setColor(new Color(255, 172, 64, 195));
        g.draw(new Line2D.Double(cx - 21, bowlY + 1, cx + 21, bowlY + 1));
    }

    private static void paintObsidianColumn(Graphics2D g, double x, int h, double w, boolean left) {
        g.setPaint(new GradientPaint((float) x, 0, left ? new Color(20, 12, 14) : new Color(64, 46, 50),
                (float) (x + w), 0, left ? new Color(64, 46, 50) : new Color(20, 12, 14)));
        g.fill(new Rectangle2D.Double(x, 0, w, h));
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(255, 108, 32, 175));
        double cx = x + w * (left ? 0.62 : 0.38);
        Path2D.Double crack = new Path2D.Double();
        crack.moveTo(cx, h * 0.18);
        crack.lineTo(cx + (left ? -14 : 14), h * 0.34);
        crack.lineTo(cx + (left ? 6 : -6), h * 0.48);
        crack.lineTo(cx + (left ? -10 : 10), h * 0.64);
        g.draw(crack);
        double edgeX = left ? x + w : x;
        g.setColor(new Color(255, 142, 68, 95));
        g.draw(new Line2D.Double(edgeX, 0, edgeX, h));
    }

    private static void paintPedestalStep(Graphics2D g, double cx, double y, double w, double h) {
        double x = cx - w * 0.5;
        RoundRectangle2D.Double step = new RoundRectangle2D.Double(x, y, w, h, 8, 8);
        g.setPaint(new GradientPaint(0, (float) y, new Color(86, 62, 66), 0, (float) (y + h), new Color(36, 22, 24)));
        g.fill(step);
        g.setPaint(new GradientPaint(0, (float) y, GOLD_LIGHT, 0, (float) (y + 6), new Color(168, 104, 18)));
        g.fill(new RoundRectangle2D.Double(x + 2, y, w - 4, 6, 4, 4));
        g.setStroke(Theme.STROKE_2);
        g.setColor(INK);
        g.draw(step);
    }

    private static BufferedImage renderChestSprite(GraphicsConfiguration gc, double scale, boolean open) {
        int px = (int) Math.ceil(CHEST_SIZE * scale);
        BufferedImage img = Theme.compatibleImage(gc, px, px, Transparency.TRANSLUCENT);
        Graphics2D g = img.createGraphics();
        Theme.quality(g);
        g.scale(scale, scale);
        MazeRenderer.paintTreasureChest(g, CHEST_SIZE * 0.5, CHEST_SIZE * 0.58, CHEST_SIZE * 0.88, open);
        g.dispose();
        return img;
    }

    private static BufferedImage renderSunburstSprite(GraphicsConfiguration gc, int size, double scale) {
        int px = (int) Math.ceil(size * scale);
        BufferedImage img = Theme.compatibleImage(gc, px, px, Transparency.TRANSLUCENT);
        Graphics2D g = img.createGraphics();
        Theme.quality(g);
        g.scale(scale, scale);
        double c = size * 0.5;
        // Berkas sinar emas lembut memancar menyebar.
        int rays = 12;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(c, c), (float) c,
                new float[] { 0f, 0.55f, 1f },
                new Color[] { new Color(255, 244, 176, 120), new Color(255, 198, 66, 44),
                        new Color(255, 168, 38, 0) }));
        for (int i = 0; i < rays; i++) {
            double a = i * (Math.PI * 2 / rays);
            Path2D.Double ray = new Path2D.Double();
            ray.moveTo(c, c);
            ray.lineTo(c + Math.cos(a - 0.11) * c, c + Math.sin(a - 0.11) * c);
            ray.lineTo(c + Math.cos(a + 0.11) * c, c + Math.sin(a + 0.11) * c);
            ray.closePath();
            g.fill(ray);
        }
        g.setPaint(new RadialGradientPaint(new Point2D.Double(c, c), (float) (c * 0.62),
                new float[] { 0f, 0.45f, 1f },
                new Color[] { new Color(255, 248, 200, 190), new Color(255, 202, 72, 86),
                        new Color(255, 146, 28, 0) }));
        g.fill(new Ellipse2D.Double(c * 0.38, c * 0.38, c * 1.24, c * 1.24));
        g.dispose();
        return img;
    }

    private static BufferedImage renderCoinSprite(GraphicsConfiguration gc, int size, double scale) {
        int px = (int) Math.ceil(size * scale);
        BufferedImage img = Theme.compatibleImage(gc, px, px, Transparency.TRANSLUCENT);
        Graphics2D g = img.createGraphics();
        Theme.quality(g);
        g.scale(scale, scale);
        double r = size * 0.40;
        double c = size * 0.5;
        Ellipse2D.Double coin = new Ellipse2D.Double(c - r, c - r, r * 2, r * 2);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(c - r * 0.3, c - r * 0.3), (float) (r * 1.35),
                new float[] { 0f, 0.58f, 1f },
                new Color[] { GOLD_LIGHT, GOLD, new Color(172, 102, 14) }));
        g.fill(coin);
        g.setStroke(Theme.STROKE_1_5);
        g.setColor(new Color(102, 54, 6));
        g.draw(coin);
        g.setColor(new Color(255, 255, 232, 195));
        g.fill(new Ellipse2D.Double(c - r * 0.5, c - r * 0.56, r * 0.55, r * 0.36));
        g.dispose();
        return img;
    }

    private void buildHeroSprites(GraphicsConfiguration gc, double scale) {
        LevelTheme prev = Theme.activeTheme();
        Theme.apply(LevelTheme.LAVA_ZONE);
        double cell = HERO_SIZE * 0.84;
        int hp = (int) Math.ceil(HERO_SIZE * scale);
        for (int f = 0; f < 3; f++) {
            Player p = new Player();
            p.snapTo(new Cell(1, 1));
            if (f == 0) {
                p.bump(0, 1);
                p.update(1.0);
            } else {
                p.moveTo(new Cell(1, 2));
                if (f == 2) {
                    p.update(1.0);
                    p.moveTo(new Cell(1, 3));
                }
                p.update(0.05);
            }
            BufferedImage img = Theme.compatibleImage(gc, hp, hp, Transparency.TRANSLUCENT);
            Graphics2D g = img.createGraphics();
            Theme.quality(g);
            g.scale(scale, scale);
            double ox = HERO_SIZE * 0.5 - p.center().x * cell;
            double oy = HERO_SIZE * 0.54 - p.center().y * cell;
            p.paint(g, ox, oy, cell);
            g.dispose();
            walkSprites[f] = img;
        }
        Theme.apply(prev);

        // Pose selebrasi petualang: kedua tangan terangkat tinggi membawa permata emas
        // berkilau.
        celebrateSprite = Theme.compatibleImage(gc, (int) Math.ceil(CELEB_W * scale),
                (int) Math.ceil(CELEB_H * scale), Transparency.TRANSLUCENT);
        Graphics2D g = celebrateSprite.createGraphics();
        Theme.quality(g);
        g.scale(scale, scale);
        paintCelebratingExplorer(g, CELEB_W * 0.5, CELEB_H * 0.65, cell);
        g.dispose();
    }

    private static void paintCelebratingExplorer(Graphics2D g, double cx, double cy, double s) {
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        BasicStroke outline = new BasicStroke((float) (s * 0.031), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        Color accent = LevelTheme.LAVA_ZONE.accent;
        Color accentDeep = LevelTheme.LAVA_ZONE.accentDeep;

        // Ujung syal berkibar ceria di kanan-kiri punggung agar serasi dengan sprite
        // jalan.
        for (int side : new int[] { -1, 1 }) {
            Path2D.Double tail = new Path2D.Double();
            tail.moveTo(cx + side * s * 0.14, cy + s * 0.01);
            tail.quadTo(cx + side * s * 0.30, cy + s * 0.06, cx + side * s * 0.33, cy + s * 0.17);
            tail.lineTo(cx + side * s * 0.23, cy + s * 0.20);
            tail.quadTo(cx + side * s * 0.20, cy + s * 0.11, cx + side * s * 0.12, cy + s * 0.07);
            tail.closePath();
            g.setPaint(new GradientPaint(0, (float) (cy + s * 0.01), accent, 0, (float) (cy + s * 0.20), accentDeep));
            g.fill(tail);
            g.setStroke(outline);
            g.setColor(INK);
            g.draw(tail);
        }

        // Sepatu kulit sedikit melebar ceria.
        for (int side : new int[] { -1, 1 }) {
            RoundRectangle2D.Double boot = new RoundRectangle2D.Double(cx + side * s * 0.095 - s * 0.072,
                    cy + s * 0.23, s * 0.144, s * 0.115, s * 0.09, s * 0.09);
            g.setPaint(new GradientPaint(0, (float) boot.y, new Color(92, 58, 36), 0, (float) boot.getMaxY(),
                    new Color(48, 28, 16)));
            g.fill(boot);
            g.setStroke(outline);
            g.setColor(INK);
            g.draw(boot);
        }

        // Lengan kiri & kanan melengkung lebar melewati tepi topi, mengangkat permata
        // di atas kepala.
        for (int side : new int[] { -1, 1 }) {
            QuadCurve2D.Double arm = new QuadCurve2D.Double(
                    cx + side * s * 0.17, cy + s * 0.04,
                    cx + side * s * 0.45, cy - s * 0.17,
                    cx + side * s * 0.22, cy - s * 0.51);
            g.setStroke(new BasicStroke((float) (s * 0.112), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(INK);
            g.draw(arm);
            g.setStroke(new BasicStroke((float) (s * 0.068), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(238, 224, 200));
            g.draw(arm);
        }

        // Jaket krem + sabuk emas.
        RoundRectangle2D.Double torso = new RoundRectangle2D.Double(cx - s * 0.19, cy + s * 0.01, s * 0.38, s * 0.28,
                s * 0.18, s * 0.16);
        g.setPaint(new GradientPaint(0, (float) torso.y, new Color(244, 233, 212), 0, (float) torso.getMaxY(),
                new Color(196, 176, 146)));
        g.fill(torso);
        g.setColor(new Color(92, 56, 32));
        g.fill(new RoundRectangle2D.Double(torso.x + 1, torso.y + torso.height * 0.62, torso.width - 2, s * 0.068, 4,
                4));
        g.setColor(GOLD);
        g.fill(new RoundRectangle2D.Double(cx - s * 0.045, torso.y + torso.height * 0.59, s * 0.09, s * 0.084, 2, 2));
        g.setStroke(outline);
        g.setColor(INK);
        g.draw(torso);

        // Syal aksen zona.
        RoundRectangle2D.Double collar = new RoundRectangle2D.Double(cx - s * 0.20, cy - s * 0.035, s * 0.40, s * 0.115,
                s * 0.11, s * 0.11);
        g.setPaint(new GradientPaint(0, (float) collar.y, Theme.mix(accent, Color.WHITE, 0.22), 0,
                (float) collar.getMaxY(), accentDeep));
        g.fill(collar);
        g.draw(collar);

        // Kepala dengan ekspresi mata melengkung bahagia (^ ^) & senyum lebar.
        double headR = s * 0.195;
        double headY = cy - s * 0.155;
        Ellipse2D.Double head = new Ellipse2D.Double(cx - headR, headY - headR, headR * 2, headR * 1.92);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - headR * 0.25, headY - headR * 0.25),
                (float) (headR * 1.5), new float[] { 0f, 1f },
                new Color[] { new Color(255, 224, 194), new Color(224, 173, 134) }));
        g.fill(head);
        g.setColor(new Color(238, 128, 114, 145));
        g.fill(new Ellipse2D.Double(cx - headR * 0.62, headY + headR * 0.24, headR * 0.34, headR * 0.20));
        g.fill(new Ellipse2D.Double(cx + headR * 0.28, headY + headR * 0.24, headR * 0.34, headR * 0.20));
        g.setStroke(
                new BasicStroke(Math.max(1.8f, (float) (s * 0.025)), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(34, 20, 16));
        g.draw(new Arc2D.Double(cx - headR * 0.56, headY + headR * 0.02, headR * 0.34, headR * 0.24, 15, 150,
                Arc2D.OPEN));
        g.draw(new Arc2D.Double(cx + headR * 0.22, headY + headR * 0.02, headR * 0.34, headR * 0.24, 15, 150,
                Arc2D.OPEN));
        g.draw(new Arc2D.Double(cx - headR * 0.24, headY + headR * 0.22, headR * 0.48, headR * 0.34, 195, 150,
                Arc2D.OPEN));
        g.setStroke(outline);
        g.setColor(INK);
        g.draw(head);

        // Topi petualang.
        double brimY = headY - headR * 0.52;
        Ellipse2D.Double brim = new Ellipse2D.Double(cx - s * 0.31, brimY - s * 0.095, s * 0.62, s * 0.21);
        g.setPaint(new GradientPaint(0, (float) brim.y, new Color(168, 106, 56), 0, (float) brim.getMaxY(),
                new Color(98, 56, 26)));
        g.fill(brim);
        g.draw(brim);
        RoundRectangle2D.Double crown = new RoundRectangle2D.Double(cx - s * 0.195, brimY - s * 0.22, s * 0.39,
                s * 0.25, s * 0.22, s * 0.18);
        g.setPaint(new GradientPaint(0, (float) crown.y, new Color(196, 129, 72), 0, (float) crown.getMaxY(),
                new Color(120, 72, 34)));
        g.fill(crown);
        g.setColor(accent);
        g.fill(new RoundRectangle2D.Double(crown.x + 1, crown.y + crown.height * 0.60, crown.width - 2, s * 0.068, 3,
                3));
        g.setColor(GOLD);
        g.fill(new RoundRectangle2D.Double(cx - s * 0.046, crown.y + crown.height * 0.57, s * 0.092, s * 0.082, 2, 2));
        g.draw(crown);

        // Permata harta karun emas besar yang diangkat tinggi di antara kedua sarung
        // tangan.
        double gy = cy - s * 0.59;
        double gr = s * 0.145;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, gy), (float) (gr * 2.1),
                new float[] { 0f, 1f }, new Color[] { new Color(255, 236, 128, 175), new Color(255, 200, 56, 0) }));
        g.fill(new Ellipse2D.Double(cx - gr * 2.1, gy - gr * 2.1, gr * 4.2, gr * 4.2));
        Path2D.Double gem = new Path2D.Double();
        gem.moveTo(cx, gy - gr);
        gem.lineTo(cx + gr * 0.86, gy);
        gem.lineTo(cx, gy + gr * 0.86);
        gem.lineTo(cx - gr * 0.86, gy);
        gem.closePath();
        g.setPaint(new LinearGradientPaint(0, (float) (gy - gr), 0, (float) (gy + gr),
                new float[] { 0f, 0.5f, 1f }, new Color[] { new Color(255, 254, 224), GOLD, new Color(214, 118, 18) }));
        g.fill(gem);
        g.setStroke(outline);
        g.setColor(INK);
        g.draw(gem);
        // Sarung tangan kulit di depan sisi bawah permata agar jelas terlihat sedang
        // mengangkat harta.
        for (int side : new int[] { -1, 1 }) {
            double gx = cx + side * s * 0.21;
            double ghy = cy - s * 0.52;
            double hr = s * 0.064;
            Ellipse2D.Double glove = new Ellipse2D.Double(gx - hr, ghy - hr, hr * 2, hr * 2);
            g.setPaint(new GradientPaint(0, (float) (ghy - hr), new Color(142, 92, 54), 0, (float) (ghy + hr),
                    new Color(88, 52, 28)));
            g.fill(glove);
            g.setStroke(outline);
            g.setColor(INK);
            g.draw(glove);
        }
    }

    // ================================================================== Per-frame
    // rendering
    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.fastFrame(g);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            g.dispose();
            return;
        }
        double scale = Math.max(1.0, g.getTransform().getScaleX());
        ensureCaches(g.getDeviceConfiguration(), w, h, scale);

        Composite oldComp = g.getComposite();
        g.drawImage(chamberCache, 0, 0, w, h, null);

        // Bara lava ambient naik pelan & lidah api ringan pada kedua anglo.
        paintBrazierFlame(g, brazierLeftX, groundY - 82, 0.0);
        paintBrazierFlame(g, brazierRightX, groundY - 82, 2.1);
        g.setColor(EMBER_COL);
        int drift = (int) (time * 28);
        int span = (int) Math.max(160, groundY);
        for (int i = 0; i < 12; i++) {
            double ex = w * (0.09 + i * 0.075) + Math.sin(time * 1.4 + i) * 14;
            double ey = groundY - ((i * 73 + drift) % span);
            g.setComposite(Theme.alphaComposite(0.28 + 0.35 * (ey / groundY)));
            emberScratch.setFrame(ex - 2.2, ey - 2.2, 4.4, 4.4);
            g.fill(emberScratch);
        }
        g.setComposite(oldComp);

        paintCutsceneActors(g, w, h, oldComp);

        // Bar letterbox sinematik & subtitel selama Adegan 1 & 2.
        double creditsT = phase == Phase.CUTSCENE ? 0
                : (phase == Phase.DONE ? 1.0 : Theme.easeOutCubic((time - T_CREDITS_START) / T_CREDITS_FADE));
        if (creditsT < 0.99) {
            paintLetterboxAndCaptions(g, w, h, 1.0 - creditsT, oldComp);
        }

        // Fade-in singkat dari gelap di awal cutscene.
        if (time < 0.45 && phase == Phase.CUTSCENE) {
            g.setColor(SCRIM_COLOR);
            g.setComposite(Theme.alphaComposite(1.0 - time / 0.45));
            g.fillRect(0, 0, w, h);
            g.setComposite(oldComp);
        }

        // Adegan 3: lapisan redup halus + ucapan selamat + End Credits berjalan /
        // ringkasan akhir.
        if (creditsT > 0.01) {
            paintCreditsOverlay(g, w, creditsT, oldComp);
        }

        // Tombol navigasi: Skip / Lewati di pojok kanan atas selama animasi/kredit
        // berjalan;
        // setelah selesai/di-skip, tampilkan Pilih Level & Kembali ke Menu Utama di
        // bawah.
        if (phase != Phase.DONE) {
            double sw = Math.max(152, skipBtn.preferredWidth(g));
            skipBtn.bounds.setRect(w - 28 - sw, 18, sw, 38);
            skipBtn.paint(g, scale);
        } else {
            double btnH = 44;
            double btnY = h - 70;
            double gap = 14;
            double wLevel = Math.max(156, levelSelectBtn.preferredWidth(g));
            double wMenu = Math.max(226, menuBtn.preferredWidth(g));
            double bx = w * 0.5 - (wLevel + wMenu + gap) * 0.5;
            levelSelectBtn.bounds.setRect(bx, btnY, wLevel, btnH);
            menuBtn.bounds.setRect(bx + wLevel + gap, btnY, wMenu, btnH);
            levelSelectBtn.paint(g, scale);
            menuBtn.paint(g, scale);
        }

        g.dispose();
    }

    private void paintCutsceneActors(Graphics2D g, int w, int h, Composite oldComp) {
        // Sinar emas memancar dari balik peti harta karun.
        double burstScale = chestOpened ? (0.45 + 0.58 * Theme.easeOutCubic((time - T_CHEST_OPEN) / 0.65)) : 0.48;
        double burstAlpha = chestOpened
                ? (0.72 + 0.24 * (0.5 + 0.5 * Math.sin(time * 2.5)))
                : (0.28 + 0.14 * (0.5 + 0.5 * Math.sin(time * 3.2)));
        if (!chestOpened && time >= T_SHAKE_START) {
            burstAlpha += 0.35 * Theme.clamp((time - T_SHAKE_START) / (T_CHEST_OPEN - T_SHAKE_START), 0, 1);
        }
        int bSize = (int) Math.round(BURST_SIZE * burstScale);
        Shape oldClip = g.getClip();
        g.clipRect(0, 0, w, (int) Math.ceil(groundY));
        g.setComposite(Theme.alphaComposite(burstAlpha));
        g.drawImage(goldBurstSprite, (int) Math.round(pedX - bSize * 0.5),
                (int) Math.round(chestBaseY - 24 - bSize * 0.5), bSize, bSize, null);
        g.setClip(oldClip);
        // Pantulan cahaya emas lembut di permukaan atas lantai basal di depan altar.
        g.setColor(FLOOR_GLOW);
        g.setComposite(Theme.alphaComposite(burstAlpha * (chestOpened ? 0.28 : 0.14)));
        int gw = chestOpened ? 320 : 190;
        g.fillOval((int) Math.round(pedX - gw * 0.5), (int) Math.round(groundY - 4), gw, 16);
        g.setComposite(oldComp);

        // Peti harta karun (bergetar singkat sebelum terbuka, lalu pop membesar).
        double chestShakeX = (!chestOpened && time >= T_SHAKE_START)
                ? Math.sin(time * 68) * 4.2
                : 0;
        double chestScale = chestOpened
                ? (0.86 + 0.14 * Theme.easeOutBack((time - T_CHEST_OPEN) / 0.38))
                : 1.0;
        int cs = (int) Math.round(CHEST_SIZE * chestScale);
        BufferedImage chestImg = chestOpened ? chestOpenSprite : chestClosedSprite;
        g.drawImage(chestImg, (int) Math.round(pedX + chestShakeX - cs * 0.5),
                (int) Math.round(chestBaseY - cs * 0.58), cs, cs, null);

        // Debu langkah.
        for (double[] d : dusts) {
            if (d[4] <= 0)
                continue;
            double k = 1.0 - d[3] / d[4];
            int sz = (int) Math.round(DUST_SIZE * (0.65 + 0.75 * (1 - k)));
            g.setComposite(Theme.alphaComposite(0.55 * k * k));
            g.drawImage(dustSprite, (int) Math.round(d[0] - sz * 0.5), (int) Math.round(d[1] - sz * 0.5), sz, sz, null);
        }
        g.setComposite(oldComp);

        // Karakter petualang (berjalan di Adegan 1, berhenti kagum, lalu selebrasi di
        // Adegan 2+).
        if (time >= T_CELEBRATE || phase == Phase.DONE) {
            double ct = Math.max(0, time - T_CELEBRATE);
            double jump = (ct < 1.85 && phase == Phase.CUTSCENE)
                    ? Math.abs(Math.sin(ct * 5.2)) * 22 * (1.0 - ct / 2.2)
                    : Math.sin(time * 2.8) * 2.2;
            // Bayangan di lantai mengecil tipis saat karakter melompat.
            int shW = (int) Math.round(58 - jump * 0.7);
            g.setColor(SHADOW_COL);
            g.fillOval((int) Math.round(stopX - shW * 0.5), (int) Math.round(groundY - 9), shW, 17);
            g.drawImage(celebrateSprite, (int) Math.round(stopX - CELEB_W * 0.5),
                    (int) Math.round(groundY - CELEB_H * 0.86 - jump), CELEB_W, CELEB_H, null);
        } else {
            double u = Theme.clamp((time - T_WALK_START) / (T_WALK_END - T_WALK_START), 0, 1);
            double hx = startX + (stopX - startX) * Theme.easeInOutCubic(u);
            boolean walking = time >= T_WALK_START && time < T_WALK_END;
            int frame = 0;
            double hop = 0;
            if (walking) {
                int step = (int) (time * 7.8) % 4;
                frame = (step == 1) ? 1 : (step == 3 ? 2 : 0);
                hop = Math.abs(Math.sin(time * 7.8 * Math.PI * 0.5)) * 9.0;
            }
            g.drawImage(walkSprites[frame], (int) Math.round(hx - HERO_SIZE * 0.5),
                    (int) Math.round(groundY - HERO_SIZE * 0.78 - hop), HERO_SIZE, HERO_SIZE, null);
        }

        // Semburan partikel koin emas berputar & kilau bintang.
        for (int i = 0; i < MAX_COINS; i++) {
            double[] c = coins[i];
            if (c[6] <= 0)
                continue;
            double k = 1.0 - c[5] / c[6];
            int sz = (int) Math.round(COIN_SIZE * c[4]);
            int spinW = Math.max(4, (int) Math.round(sz * (0.36 + 0.64 * Math.abs(Math.cos(c[5] * 10.5 + i)))));
            g.setComposite(Theme.alphaComposite(Math.min(1.0, k * 2.8)));
            g.drawImage(coinSprite, (int) Math.round(c[0] - spinW * 0.5), (int) Math.round(c[1] - sz * 0.5), spinW, sz,
                    null);
        }
        for (double[] s : sparks) {
            if (s[5] <= 0)
                continue;
            double p = s[4] / s[5];
            double a = p < 0.25 ? p / 0.25 : 1.0 - (p - 0.25) / 0.75;
            int sz = (int) Math.round(SPARK_SIZE * (0.55 + 0.55 * a));
            g.setComposite(Theme.alphaComposite(a));
            g.drawImage(sparkleSprite, (int) Math.round(s[0] - sz * 0.5), (int) Math.round(s[1] - sz * 0.5), sz, sz,
                    null);
        }
        g.setComposite(oldComp);

        // Kilatan emas hangat singkat tepat saat peti terbuka.
        if (chestOpened && time < T_CHEST_OPEN + 0.55 && phase == Phase.CUTSCENE) {
            double flash = 1.0 - (time - T_CHEST_OPEN) / 0.55;
            g.setColor(FLASH_COL);
            g.setComposite(Theme.alphaComposite(0.52 * flash * flash));
            g.fillRect(0, 0, w, h);
            g.setComposite(oldComp);
        }
    }

    private void paintBrazierFlame(Graphics2D g, double cx, double baseY, double phaseOffset) {
        double sway = Math.sin(time * 7.2 + phaseOffset) * 3.8;
        double hOuter = 27 + Math.sin(time * 11.0 + phaseOffset) * 4.0;
        flameScratch.reset();
        flameScratch.moveTo(cx - 12, baseY + 1);
        flameScratch.quadTo(cx - 14, baseY - hOuter * 0.52, cx + sway, baseY - hOuter);
        flameScratch.quadTo(cx + 14, baseY - hOuter * 0.52, cx + 12, baseY + 1);
        flameScratch.closePath();
        g.setColor(FLAME_OUTER);
        g.fill(flameScratch);

        double hInner = hOuter * 0.56;
        flameScratch.reset();
        flameScratch.moveTo(cx - 6, baseY + 1);
        flameScratch.quadTo(cx - 7, baseY - hInner * 0.5, cx + sway * 0.55, baseY - hInner);
        flameScratch.quadTo(cx + 7, baseY - hInner * 0.5, cx + 6, baseY + 1);
        flameScratch.closePath();
        g.setColor(FLAME_INNER);
        g.fill(flameScratch);
    }

    private void paintLetterboxAndCaptions(Graphics2D g, int w, int h, double alpha, Composite oldComp) {
        int barH = 74;
        g.setColor(LETTERBOX_COL);
        g.setComposite(Theme.alphaComposite(alpha));
        g.fillRect(0, 0, w, barH);
        g.fillRect(0, h - barH, w, barH);

        String caption = time < T_CHEST_OPEN ? CAPTION_SCENE_1 : CAPTION_SCENE_2;
        double capAlpha = time < T_CHEST_OPEN
                ? Theme.clamp((time - 0.30) / 0.45, 0, 1) * Theme.clamp((T_CHEST_OPEN - 0.15 - time) / 0.30, 0, 1)
                : Theme.clamp((time - T_CHEST_OPEN - 0.12) / 0.45, 0, 1);
        g.setComposite(Theme.alphaComposite(alpha * capAlpha));
        g.setFont(CAPTION_FONT);
        UIButton.drawCentered(g, caption, w * 0.5, h - barH * 0.5, GOLD_LIGHT);
        g.setComposite(oldComp);
    }

    private void paintCreditsOverlay(Graphics2D g, int w, double alpha, Composite oldComp) {
        double cx = w * 0.5;
        g.setColor(SCRIM_COLOR);
        g.setComposite(Theme.alphaComposite(0.70 * alpha));
        g.fillRect(0, 0, w, getHeight());

        g.setComposite(Theme.alphaComposite(alpha));
        g.setFont(EYEBROW_FONT);
        UIButton.drawCentered(g, eyebrowText, cx, 42, GOLD);
        g.drawImage(titleSprite, (int) Math.round(cx - TITLE_W * 0.5),
                (int) Math.round(86 - TITLE_H * 0.48), TITLE_W, TITLE_H, null);
        g.setFont(HERO_SUB);
        UIButton.drawCentered(g, "Kamu Berhasil Menemukan Harta Karun!", cx, 134, GOLD_LIGHT);

        if (!summaryText.isEmpty()) {
            g.setFont(Theme.META);
            FontMetrics fm = g.getFontMetrics();
            int pw = fm.stringWidth(summaryText) + 30;
            int ph = 26;
            int px = (int) Math.round(cx - pw * 0.5);
            int py = 152;
            g.setColor(STAT_BG);
            g.fillRoundRect(px, py, pw, ph, ph, ph);
            g.setStroke(Theme.STROKE_1);
            g.setColor(STAT_BORDER);
            g.drawRoundRect(px, py, pw, ph, ph, ph);
            UIButton.drawCentered(g, summaryText, cx, py + ph * 0.5, TEXT_MAIN);
        }

        g.drawImage(creditsBoxCache, (int) Math.round(creditsBox.x), (int) Math.round(creditsBox.y),
                (int) Math.ceil(creditsBox.width), (int) Math.ceil(creditsBox.height), null);

        if (phase == Phase.DONE) {
            paintStaticCredits(g);
        } else {
            paintScrollingCredits(g);
        }
        g.setComposite(oldComp);
    }

    private void paintScrollingCredits(Graphics2D g) {
        int clipX = (int) Math.floor(creditsBox.x) + 12;
        int clipY = (int) Math.floor(creditsBox.y) + 8;
        int clipW = Math.max(0, (int) Math.ceil(creditsBox.width) - 24);
        int clipH = Math.max(0, (int) Math.ceil(creditsBox.height) - 16);
        Shape oldClip = g.getClip();
        g.clipRect(clipX, clipY, clipW, clipH);

        double cx = creditsBox.getCenterX();
        double y = creditsBox.y + scrollOffset;
        double minY = clipY - 26;
        double maxY = clipY + clipH + 26;
        for (CreditLine c : CREDITS) {
            if (c.kind == KIND_SPACER) {
                y += 22;
                continue;
            }
            if (c.kind == KIND_HEADING) {
                y += 30;
                if (y >= minY && y <= maxY) {
                    g.setFont(CREDIT_HEAD);
                    UIButton.drawCentered(g, c.text, cx, y - 8, GOLD);
                }
            } else {
                y += 24;
                if (y >= minY && y <= maxY) {
                    g.setFont(CREDIT_BODY);
                    UIButton.drawCentered(g, c.text, cx, y - 6, TEXT_SOFT);
                }
            }
        }

        g.drawImage(topFadeMask, clipX, clipY, clipW, FADE_H, null);
        g.drawImage(botFadeMask, clipX, clipY + clipH - FADE_H, clipW, FADE_H, null);
        g.setClip(oldClip);
    }

    private void paintStaticCredits(Graphics2D g) {
        int split = (sections.size() + 1) / 2;
        double leftCx = creditsBox.x + creditsBox.width * 0.27;
        double rightCx = creditsBox.x + creditsBox.width * 0.73;

        g.setColor(DIVIDER_COL);
        g.setStroke(Theme.STROKE_1);
        int midX = (int) Math.round(creditsBox.getCenterX());
        g.drawLine(midX, (int) creditsBox.y + 30, midX, (int) creditsBox.getMaxY() - 30);

        paintCreditColumn(g, 0, split, leftCx);
        paintCreditColumn(g, split, sections.size(), rightCx);
    }

    private void paintCreditColumn(Graphics2D g, int from, int to, double cx) {
        double colH = 0;
        for (int s = from; s < to; s++) {
            colH += 22 + (sections.get(s).size() - 1) * 20;
            if (s + 1 < to)
                colH += 16;
        }
        double y = creditsBox.getCenterY() - colH * 0.5 + 10;
        for (int s = from; s < to; s++) {
            for (CreditLine c : sections.get(s)) {
                if (c.kind == KIND_HEADING) {
                    g.setFont(SUMMARY_HEAD);
                    UIButton.drawCentered(g, c.text, cx, y, GOLD);
                    y += 22;
                } else {
                    g.setFont(SUMMARY_BODY);
                    UIButton.drawCentered(g, c.text, cx, y, TEXT_SOFT);
                    y += 20;
                }
            }
            y += 16;
        }
    }
}
