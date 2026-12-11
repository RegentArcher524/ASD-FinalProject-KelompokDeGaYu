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
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Random;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.Timer;

/**
 * Adegan cerita pembuka 4 babak & early credits (state
 * {@link GameScreen#INTRO}) dengan
 * transisi zoom-in halus dari gulungan peta kuno langsung menuju
 * {@link LevelSelectPanel}.
 *
 * Seluruh panorama latar, bingkai narasi, judul emas 3D, dasar gulungan peta,
 * sprite berjalan
 * dan pose tekad petualang, glow, debu, serta kilau di-cache sekali ke
 * {@link BufferedImage}.
 */
public final class OpeningScenePanel extends JPanel {

    /**
     * Penyedia snapshot satu frame penuh layar peta untuk transisi zoom-in yang
     * menyatu.
     */
    @FunctionalInterface
    interface MapSnapshotProvider {
        BufferedImage capture(GraphicsConfiguration gc, int w, int h, double scale, Rectangle2D.Double outMapRect);
    }

    // =========================================================================
    // EDIT TEKS EARLY CREDITS & NARASI 4 ADEGAN PEMBUKA DI SINI
    // =========================================================================
    private static final String PRESENT_LINE = "KELOMPOK DEGAYU MEMPERSEMBAHKAN";
    private static final String OPENING_TITLE = "Maze Escape";
    private static final String CREDIT_SUBLINE = "Prolog · Kisah Peta Harta Karun Kuno  ·  ES234317";
    private static final String CREDIT_ROLE_LINE = "Petualangan Empat Zona Labirin";

    private record SceneBeat(String tag, String line1, String line2, double duration) {
    }

    private static final SceneBeat[] SCENES = {
            new SceneBeat(
                    "ADEGAN 1 / 4  ·  AWAL PERJALANAN",
                    "Di bawah langit senja yang tenang, sang penjelajah menyusuri reruntuhan tua di tepi padang rumput.",
                    "Legenda tentang harta karun kuno di balik empat labirin misterius selalu menuntun langkahnya.",
                    4.8),
            new SceneBeat(
                    "ADEGAN 2 / 4  ·  PENEMUAN",
                    "Dekat altar batu berlumut, seberkas kilau keemasan tiba-tiba berkedip dari sebuah gulungan tua.",
                    "Penasaran, sang penjelajah berhenti sejenak lalu segera menghampiri benda mencurigakan itu.",
                    4.6),
            new SceneBeat(
                    "ADEGAN 3 / 4  ·  MEMBUKA PETA",
                    "Saat pita merah dilepas dan perkamen terbentang, cahaya hangat menyinari jalur rahasia kuno.",
                    "Peta itu menuntun menembus Gua Bawah Tanah dan Kota Neon menuju inti Zona Lava!",
                    5.4),
            new SceneBeat(
                    "ADEGAN 4 / 4  ·  TEKAD & AWAL PETUALANGAN",
                    "Dengan peta di tangan dan tekad yang bulat, sang penjelajah bersiap menaklukkan labirin pertama.",
                    "Perjalanan menuju peti harta karun legendaris dimulai sekarang!",
                    5.0)
    };

    private enum Phase {
        STORY, ZOOM_TO_MAP
    }

    private static final double ZOOM_DURATION = 1.15;
    private static final double PAN_RANGE = 230.0;
    private static final int ROLLER_W = 22;
    private static final int HERO_SIZE = 128;
    private static final int READY_W = 158;
    private static final int READY_H = 166;
    private static final int GLOW_SIZE = 390;
    private static final int SPARKLE_SIZE = 26;
    private static final int DUST_SIZE = 22;
    private static final int TITLE_W = 480;
    private static final int TITLE_H = 88;
    private static final int MAX_DUST = 16;

    // Koordinat relatif jalur peta mini di dalam gulungan (selaras dengan
    // LevelSelectPanel).
    private static final double[][] MINI_ROUTE = {
            { 0.14, 0.68 }, // Tanah
            { 0.25, 0.42 },
            { 0.39, 0.46 }, // Gua Bawah Tanah
            { 0.48, 0.70 },
            { 0.61, 0.69 }, // Kota Neon
            { 0.69, 0.41 },
            { 0.82, 0.65 } // Zona Lava (X)
    };

    private static final Color[] MINI_NODE_COLORS = {
            new Color(98, 198, 72),
            new Color(88, 182, 242),
            new Color(74, 224, 232),
            new Color(248, 110, 44)
    };
    private static final int[] MINI_BEACON_IDX = { 0, 2, 4, 6 };

    // Posisi relatif kilau emas di sekitar gulungan terbuka: {fx, fy, scale, speed,
    // phase}
    private static final double[][] SPARKLES = {
            { -0.49, -0.44, 0.88, 2.7, 0.0 },
            { -0.15, -0.56, 0.64, 3.3, 1.4 },
            { 0.20, -0.55, 0.92, 2.5, 2.2 },
            { 0.50, -0.38, 0.76, 3.1, 0.9 },
            { 0.46, 0.46, 0.68, 3.6, 3.5 },
            { -0.43, 0.45, 0.62, 2.9, 4.7 }
    };

    // Tipografi & palet konstan (tanpa alokasi warna berulang di loop render).
    private static final Font TOP_TAG_FONT = Theme.tracked(Theme.font(Font.BOLD, 10.8f), 0.12f);
    private static final Font EYEBROW_FONT = Theme.tracked(Theme.font(Font.BOLD, 11.5f), 0.13f);
    private static final Font TITLE_FONT = Theme.font(Font.BOLD, 46f);
    private static final Font CREDIT_FONT = Theme.font(Font.ITALIC, 13.8f);
    private static final Font ROLE_FONT = Theme.tracked(Theme.font(Font.BOLD, 10.5f), 0.11f);
    private static final Font STORY_TAG = Theme.tracked(Theme.font(Font.BOLD, 10.4f), 0.10f);
    private static final Font STORY_FONT = Theme.font(Font.PLAIN, 14.5f);
    private static final Font HINT_FONT = Theme.font(Font.PLAIN, 11.4f);
    private static final Font BTN_FONT = Theme.font(Font.BOLD, 13f);
    private static final Font ALERT_FONT = Theme.font(Font.BOLD, 22f);

    private static final Color BG_DARK = new Color(14, 11, 10);
    private static final Color GOLD = new Color(255, 214, 92);
    private static final Color GOLD_SOFT = new Color(246, 224, 174);
    private static final Color GOLD_FLASH = new Color(255, 248, 210);
    private static final Color STORY_TEXT = new Color(252, 242, 222);
    private static final Color HINT_TEXT = new Color(196, 176, 148, 200);
    private static final Color INK = new Color(32, 18, 10, 236);
    private static final Color SHADOW_COL = new Color(0, 0, 0, 108);
    private static final Color FIREFLY_COL = new Color(255, 236, 142);
    private static final Color SKY_SCRIM = new Color(12, 10, 14);
    private static final Color DESK_DARK = new Color(26, 17, 11);
    private static final Color TRAIL_CRIMSON = new Color(146, 42, 24, 228);
    private static final Color X_CRIMSON = new Color(204, 38, 28);
    private static final Color SEAL_RED = new Color(192, 42, 34);
    private static final Color SEAL_DARK = new Color(118, 20, 16);
    private static final Color RING_GOLD = new Color(255, 226, 118);
    private static final Color PILL_BG = new Color(255, 224, 152, 46);
    private static final Color PILL_DONE = new Color(244, 194, 78, 195);
    private static final Color PILL_ACTIVE = new Color(255, 226, 118);
    private static final Color BADGE_BG = new Color(255, 246, 214);
    private static final Color PARCHMENT_FALLBACK = new Color(234, 206, 152);
    private static final Color WOOD_LIGHT = new Color(168, 104, 48);
    private static final Color WOOD_DARK = new Color(76, 42, 16);
    private static final Color BRASS_LIGHT = new Color(255, 234, 142);
    private static final Color BRASS_DARK = new Color(148, 92, 20);
    private static final Color FRAME_GOLD = new Color(194, 142, 64);

    private static final BasicStroke TRAIL_STROKE = new BasicStroke(
            3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[] { 7.5f, 7f }, 0f);
    private static final BasicStroke X_STROKE = new BasicStroke(4.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final BasicStroke RING_STROKE = new BasicStroke(2.4f);
    private static final BasicStroke FRAME_STROKE = new BasicStroke(3.2f);
    private static final BasicStroke ZOOM_RIM_STROKE = new BasicStroke(4.0f);

    private final Runnable onFinish;
    private final MapSnapshotProvider snapshotProvider;
    private final MainMenuPanel.MenuButton skipBtn;
    private final MainMenuPanel.MenuButton nextBtn;
    private final MainMenuPanel.MenuButton startMapBtn;
    private MainMenuPanel.MenuButton pressedButton;
    private int hoveredDot = -1;

    private final Rectangle2D.Double stageRect = new Rectangle2D.Double();
    private final Rectangle2D.Double narrationRect = new Rectangle2D.Double();
    private final Rectangle2D.Double[] dotBounds = new Rectangle2D.Double[SCENES.length];
    private final Rectangle2D.Double targetMapRect = new Rectangle2D.Double();
    private final Ellipse2D.Double speckScratch = new Ellipse2D.Double();
    private final Path2D.Double routeScratch = new Path2D.Double();
    private final double[][] dusts = new double[MAX_DUST][5]; // {worldX, localY, vx, age, life}
    private int dustCursor;
    private final Random rng = new Random(7);

    // Geometri turunan hasil layout di ensureCaches.
    private int worldW;
    private int scrollFullW, scrollH;
    private double horizonLocalY, walkLocalY, altarWorldX, scrollRestLocalY, scrollOpenLocalY;
    private double heroStartX, heroS1EndX, heroPauseX, heroAltarX;
    private final double[] routeSegLen = new double[MINI_ROUTE.length - 1];
    private double routeTotalLen;

    private Phase phase = Phase.STORY;
    private int sceneIndex;
    private double sceneTime;
    private double totalTime;
    private double zoomTime;
    private double dustAccum;
    private boolean finished;
    private boolean pendingSnapshot;
    private long lastNanos;
    private final Timer timer;

    // Aset pra-render statis.
    private BufferedImage outerBackdropCache;
    private BufferedImage stageWorldCache;
    private BufferedImage skyScrimMask;
    private BufferedImage scrollMapCache;
    private BufferedImage rolledScrollSprite;
    private BufferedImage rollerSprite;
    private BufferedImage titleSprite;
    private BufferedImage glowSprite;
    private BufferedImage sparkleSprite;
    private BufferedImage dustSprite;
    private final BufferedImage[] walkSprites = new BufferedImage[3];
    private BufferedImage readySprite;
    private BufferedImage mapSnapshot;
    private double mapSnapshotScale = 1.0;
    private int cacheW = -1, cacheH = -1, cacheScaleKey = -1;

    public OpeningScenePanel(Runnable onFinish) {
        this(onFinish, null);
    }

    OpeningScenePanel(Runnable onFinish, MapSnapshotProvider snapshotProvider) {
        this.onFinish = onFinish;
        this.snapshotProvider = snapshotProvider;
        for (int i = 0; i < dotBounds.length; i++) {
            dotBounds[i] = new Rectangle2D.Double();
        }
        setOpaque(true);
        setFocusable(true);
        setBackground(BG_DARK);
        setPreferredSize(new Dimension(1180, 820));

        skipBtn = MainMenuPanel.MenuButton.stone("Skip / Lewati", "ESC", BTN_FONT, this::finishNow);
        nextBtn = MainMenuPanel.MenuButton.emerald("Lanjut →", "SPACE", BTN_FONT, this::advanceScene);
        startMapBtn = MainMenuPanel.MenuButton.emerald("Buka Peta →", "SPACE", BTN_FONT, this::startZoomTransition);

        installMouse();
        installKeys();

        timer = new Timer(16, e -> tick());
        timer.setCoalesce(true);
    }

    public void setActive(boolean active) {
        if (active) {
            phase = Phase.STORY;
            sceneIndex = 0;
            sceneTime = 0;
            totalTime = 0;
            zoomTime = 0;
            dustAccum = 0;
            finished = false;
            pendingSnapshot = false;
            mapSnapshot = null;
            lastNanos = 0;
            pressedButton = null;
            hoveredDot = -1;
            clearDust();
            skipBtn.resetVisual();
            nextBtn.resetVisual();
            startMapBtn.resetVisual();
            setCursor(Cursor.getDefaultCursor());
            if (!timer.isRunning())
                timer.start();
            repaint();
        } else {
            timer.stop();
            mapSnapshot = null;
            pendingSnapshot = false;
            pressedButton = null;
            setCursor(Cursor.getDefaultCursor());
        }
    }

    private void clearDust() {
        for (double[] d : dusts)
            d[4] = 0;
    }

    private void spawnDust(double wx, double ly) {
        double[] d = dusts[dustCursor];
        dustCursor = (dustCursor + 1) % MAX_DUST;
        d[0] = wx;
        d[1] = ly;
        d[2] = -24 - rng.nextDouble() * 22;
        d[3] = 0;
        d[4] = 0.42;
    }

    private MainMenuPanel.MenuButton primaryButton() {
        return sceneIndex >= SCENES.length - 1 ? startMapBtn : nextBtn;
    }

    private void advanceScene() {
        if (finished)
            return;
        if (phase == Phase.ZOOM_TO_MAP) {
            finishNow();
            return;
        }
        if (sceneIndex + 1 < SCENES.length) {
            jumpToScene(sceneIndex + 1);
        } else {
            startZoomTransition();
        }
    }

    private void jumpToScene(int idx) {
        sceneIndex = Theme.clamp(idx, 0, SCENES.length - 1);
        sceneTime = 0;
        dustAccum = 0;
        clearDust();
        nextBtn.resetVisual();
        startMapBtn.resetVisual();
        repaint();
    }

    private void startZoomTransition() {
        if (finished || phase == Phase.ZOOM_TO_MAP)
            return;
        phase = Phase.ZOOM_TO_MAP;
        zoomTime = 0;
        pendingSnapshot = (snapshotProvider != null);
        pressedButton = null;
        hoveredDot = -1;
        setCursor(Cursor.getDefaultCursor());
        repaint();
    }

    private void finishNow() {
        if (finished)
            return;
        finished = true;
        timer.stop();
        mapSnapshot = null;
        pendingSnapshot = false;
        onFinish.run();
    }

    private void installKeys() {
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "intro_skip");
        getActionMap().put("intro_skip", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (isShowing())
                    finishNow();
            }
        });
        for (String key : new String[] { "SPACE", "ENTER", "RIGHT" }) {
            getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), "intro_next_" + key);
            getActionMap().put("intro_next_" + key, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (isShowing())
                        advanceScene();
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
                MainMenuPanel.MenuButton b = hitButton(e.getPoint());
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
                    return;
                }
                if (phase == Phase.STORY) {
                    int dot = hitDot(e.getPoint());
                    if (dot >= 0) {
                        jumpToScene(dot);
                        return;
                    }
                    if (stageRect.contains(e.getPoint()) || narrationRect.contains(e.getPoint())) {
                        advanceScene();
                    }
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                skipBtn.hovered = false;
                skipBtn.pressed = false;
                nextBtn.hovered = false;
                nextBtn.pressed = false;
                startMapBtn.hovered = false;
                startMapBtn.pressed = false;
                hoveredDot = -1;
                setCursor(Cursor.getDefaultCursor());
            }
        };
        addMouseListener(adapter);
        addMouseMotionListener(adapter);
    }

    private MainMenuPanel.MenuButton hitButton(Point2D p) {
        if (skipBtn.contains(p))
            return skipBtn;
        if (phase == Phase.STORY) {
            MainMenuPanel.MenuButton primary = primaryButton();
            if (primary.contains(p))
                return primary;
        }
        return null;
    }

    private int hitDot(Point2D p) {
        for (int i = 0; i < dotBounds.length; i++) {
            if (dotBounds[i].contains(p))
                return i;
        }
        return -1;
    }

    private void updateHover(Point2D p) {
        MainMenuPanel.MenuButton top = hitButton(p);
        MainMenuPanel.MenuButton primary = primaryButton();
        skipBtn.hovered = (top == skipBtn);
        nextBtn.hovered = (phase == Phase.STORY && primary == nextBtn && top == nextBtn);
        startMapBtn.hovered = (phase == Phase.STORY && primary == startMapBtn && top == startMapBtn);
        hoveredDot = (phase == Phase.STORY && top == null) ? hitDot(p) : -1;
        boolean hand = top != null || hoveredDot >= 0
                || (phase == Phase.STORY && (stageRect.contains(p) || narrationRect.contains(p)));
        setCursor(hand ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = lastNanos == 0 ? 1 / 60.0 : Math.min(0.05, (now - lastNanos) / 1e9);
        lastNanos = now;
        totalTime += dt;

        if (phase == Phase.STORY) {
            sceneTime += dt;
            double dur = SCENES[sceneIndex].duration;
            // Debu langkah lembut saat karakter sedang berjalan di Adegan 1 & 2.
            if (cacheW > 0 && isHeroWalking()) {
                dustAccum += dt;
                if (dustAccum >= 0.17) {
                    dustAccum = 0;
                    spawnDust(currentHeroWorldX() - 22, walkLocalY - 3);
                }
            }
            updateDust(dt);
            if (sceneTime >= dur) {
                if (sceneIndex + 1 < SCENES.length) {
                    sceneIndex++;
                    sceneTime = 0;
                    dustAccum = 0;
                } else {
                    startZoomTransition();
                }
            }
            skipBtn.update(dt);
            primaryButton().update(dt);
        } else {
            zoomTime += dt;
            skipBtn.update(dt);
            if (zoomTime >= ZOOM_DURATION) {
                finishNow();
                return;
            }
        }
        repaint();
    }

    private void updateDust(double dt) {
        for (double[] d : dusts) {
            if (d[4] <= 0)
                continue;
            d[3] += dt;
            if (d[3] >= d[4]) {
                d[4] = 0;
                continue;
            }
            d[0] += d[2] * dt;
            d[1] -= 10 * dt;
        }
    }

    private double currentCamX() {
        if (phase == Phase.ZOOM_TO_MAP || sceneIndex >= 2)
            return PAN_RANGE;
        double u = Theme.clamp(sceneTime / SCENES[sceneIndex].duration, 0, 1);
        if (sceneIndex == 0) {
            return PAN_RANGE * 0.42 * Theme.easeInOutCubic(u);
        }
        return PAN_RANGE * (0.42 + 0.58 * Theme.easeInOutCubic(Theme.clamp(u / 0.82, 0, 1)));
    }

    private boolean isHeroWalking() {
        if (phase != Phase.STORY)
            return false;
        if (sceneIndex == 0)
            return true;
        if (sceneIndex == 1) {
            double u = sceneTime / SCENES[1].duration;
            return u < 0.24 || (u >= 0.50 && u < 0.94);
        }
        return false;
    }

    private double currentHeroWorldX() {
        if (phase == Phase.ZOOM_TO_MAP || sceneIndex >= 2)
            return heroAltarX;
        double u = Theme.clamp(sceneTime / SCENES[sceneIndex].duration, 0, 1);
        if (sceneIndex == 0) {
            return heroStartX + (heroS1EndX - heroStartX) * u;
        }
        if (u < 0.24) {
            return heroS1EndX + (heroPauseX - heroS1EndX) * Theme.easeOutCubic(u / 0.24);
        }
        if (u < 0.50) {
            return heroPauseX;
        }
        return heroPauseX + (heroAltarX - heroPauseX) * Theme.easeInOutCubic(Theme.clamp((u - 0.50) / 0.44, 0, 1));
    }

    // ==================================================================
    // Pre-rendered caches
    private void ensureCaches(GraphicsConfiguration gc, int w, int h, double scale) {
        int sk = (int) Math.round(scale * 100);
        if (outerBackdropCache != null && w == cacheW && h == cacheH && sk == cacheScaleKey)
            return;
        cacheW = w;
        cacheH = h;
        cacheScaleKey = sk;
        if (phase == Phase.ZOOM_TO_MAP && snapshotProvider != null) {
            pendingSnapshot = true;
        }

        double frameW = Math.min(1040, w - 68);
        double frameX = (w - frameW) * 0.5;
        double stageTop = 66;
        double btnY = h - 56;
        double narrationH = 108;
        double narrationY = btnY - 14 - narrationH;
        double stageH = Math.max(280, narrationY - stageTop - 14);
        stageRect.setRect(frameX, stageTop, frameW, stageH);
        narrationRect.setRect(frameX, narrationY, frameW, narrationH);

        worldW = (int) Math.ceil(frameW + PAN_RANGE);
        scrollFullW = (int) Theme.clamp(Math.round(frameW * 0.37), 316, 386);
        scrollH = (int) Math.round(scrollFullW * 0.59);
        horizonLocalY = stageH * 0.67;
        walkLocalY = horizonLocalY + stageH * 0.13;
        altarWorldX = PAN_RANGE + frameW * 0.59;
        scrollRestLocalY = walkLocalY - 16;
        scrollOpenLocalY = stageH * 0.635;

        double openLeftWorldX = altarWorldX - scrollFullW * 0.5;
        heroAltarX = openLeftWorldX - 88;
        heroStartX = Math.max(82, heroAltarX - frameW * 0.46);
        heroS1EndX = heroAltarX - frameW * 0.21;
        heroPauseX = heroAltarX - frameW * 0.15;

        routeTotalLen = 0;
        for (int i = 0; i < MINI_ROUTE.length - 1; i++) {
            double dx = (MINI_ROUTE[i + 1][0] - MINI_ROUTE[i][0]) * scrollFullW;
            double dy = (MINI_ROUTE[i + 1][1] - MINI_ROUTE[i][1]) * scrollH;
            routeSegLen[i] = Math.hypot(dx, dy);
            routeTotalLen += routeSegLen[i];
        }

        // 1. Latar dinding batu petualangan + bingkai kotak narasi.
        outerBackdropCache = Theme.compatibleImage(gc, (int) Math.ceil(w * scale),
                (int) Math.ceil(h * scale), Transparency.OPAQUE);
        Graphics2D og = outerBackdropCache.createGraphics();
        Theme.quality(og);
        og.scale(scale, scale);
        MainMenuPanel.paintAdventureBackdrop(og, w, h, false);
        paintStageDropShadow(og, stageRect);
        paintNarrationFrame(og, narrationRect);
        og.dispose();

        // 2. Panorama padang rumput & reruntuhan tua yang di-pan halus antar adegan.
        stageWorldCache = Theme.compatibleImage(gc, (int) Math.ceil(worldW * scale),
                (int) Math.ceil(stageH * scale), Transparency.OPAQUE);
        Graphics2D wg = stageWorldCache.createGraphics();
        Theme.quality(wg);
        wg.scale(scale, scale);
        paintPanoramicWorld(wg, worldW, stageH, horizonLocalY, walkLocalY, altarWorldX);
        wg.dispose();

        // Mask gradasi langit halus untuk keterbacaan early credits di Adegan 4.
        int scrimH = Math.max(120, (int) Math.round(stageH * 0.56));
        skyScrimMask = Theme.compatibleImage(gc, 2, (int) Math.ceil(scrimH * scale), Transparency.TRANSLUCENT);
        Graphics2D smg = skyScrimMask.createGraphics();
        smg.scale(1, scale);
        smg.setPaint(
                new GradientPaint(0, 0, new Color(SKY_SCRIM.getRed(), SKY_SCRIM.getGreen(), SKY_SCRIM.getBlue(), 138),
                        0, scrimH, new Color(SKY_SCRIM.getRed(), SKY_SCRIM.getGreen(), SKY_SCRIM.getBlue(), 0)));
        smg.fillRect(0, 0, 2, scrimH);
        smg.dispose();

        // 3. Dasar perkamen & landmark 4 zona di dalam gulungan peta kuno.
        scrollMapCache = Theme.compatibleImage(gc, (int) Math.ceil(scrollFullW * scale),
                (int) Math.ceil(scrollH * scale), Transparency.TRANSLUCENT);
        Graphics2D mg = scrollMapCache.createGraphics();
        Theme.quality(mg);
        mg.scale(scale, scale);
        paintScrollBase(mg, scrollFullW, scrollH);
        mg.dispose();

        // 4. Sprite gulungan tertutup terikat pita merah (Adegan 1, 2, awal 3) & roller
        // kayu.
        rolledScrollSprite = renderRolledScrollSprite(gc, scale);
        rollerSprite = renderRollerSprite(gc, scrollH - 12, scale);

        // 5. Judul emas 3D untuk early credits (Adegan 4).
        titleSprite = Theme.compatibleImage(gc, (int) Math.ceil(TITLE_W * scale),
                (int) Math.ceil(TITLE_H * scale), Transparency.TRANSLUCENT);
        Graphics2D tg = titleSprite.createGraphics();
        Theme.quality(tg);
        tg.scale(scale, scale);
        MainMenuPanel.paintAdventureTitle(tg, OPENING_TITLE, TITLE_FONT, TITLE_W * 0.5, TITLE_H * 0.48, 5.2f, 3.6f);
        tg.dispose();

        // 6. Glow emas, kilau bintang, & debu langkah.
        glowSprite = MainMenuPanel.buildRadialGlow(gc, GLOW_SIZE, scale,
                new Color(255, 232, 132, 155), new Color(255, 178, 56, 48));
        int spPx = (int) Math.ceil(SPARKLE_SIZE * scale);
        sparkleSprite = Theme.compatibleImage(gc, spPx, spPx, Transparency.TRANSLUCENT);
        Graphics2D sg = sparkleSprite.createGraphics();
        Theme.quality(sg);
        sg.scale(scale, scale);
        MazeRenderer.paintSparkleStar(sg, SPARKLE_SIZE * 0.5, SPARKLE_SIZE * 0.5, SPARKLE_SIZE * 0.44, GOLD_FLASH);
        sg.dispose();
        dustSprite = MainMenuPanel.buildRadialGlow(gc, DUST_SIZE, scale,
                new Color(230, 212, 180, 150), new Color(172, 142, 102, 40));

        // 7. Sprite karakter berjalan (3 frame tema SURFACE) & pose tekad (Adegan 4).
        buildHeroSprites(gc, scale);
    }

    private static void paintStageDropShadow(Graphics2D g, Rectangle2D.Double r) {
        double rad = 24;
        g.setColor(new Color(0, 0, 0, 135));
        g.fill(new RoundRectangle2D.Double(r.x - 2, r.y + 7, r.width + 4, r.height + 2, rad + 2, rad + 2));
    }

    private static void paintPanoramicWorld(Graphics2D g, double w, double h,
            double horizonY, double walkY, double altarX) {
        // Langit senja berbintang dengan pendaran merah hangat gunung lava di ufuk
        // kanan.
        g.setPaint(new LinearGradientPaint(0, 0, 0, (float) h,
                new float[] { 0f, 0.44f, 0.68f, 1f },
                new Color[] { new Color(16, 30, 48), new Color(34, 52, 72), new Color(72, 54, 42),
                        new Color(40, 62, 28) }));
        g.fill(new Rectangle2D.Double(0, 0, w, h));

        // Bulan sabit pucat bersih (Area subtraction agar halo tetap tembus rapi di
        // cekungannya).
        double moonX = w * 0.21;
        double moonY = h * 0.21;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(moonX, moonY), 84f,
                new float[] { 0f, 1f }, new Color[] { new Color(255, 246, 206, 90), new Color(255, 246, 206, 0) }));
        g.fill(new Ellipse2D.Double(moonX - 84, moonY - 84, 168, 168));
        Area crescent = new Area(new Ellipse2D.Double(moonX - 24, moonY - 24, 48, 48));
        crescent.subtract(new Area(new Ellipse2D.Double(moonX - 9, moonY - 30, 44, 44)));
        g.setColor(new Color(255, 247, 214, 236));
        g.fill(crescent);

        // Pendaran samar gunung lava di ujung timur (memberi isyarat tujuan akhir).
        double volcX = w * 0.87;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(volcX, horizonY - 56), 240f,
                new float[] { 0f, 0.55f, 1f },
                new Color[] { new Color(255, 114, 42, 92), new Color(204, 66, 24, 34), new Color(204, 66, 24, 0) }));
        g.fill(new Rectangle2D.Double(volcX - 240, 0, 480, horizonY + 80));

        // Bintang senja lembut.
        Random rng = new Random(23);
        for (int i = 0; i < 58; i++) {
            double sx = rng.nextDouble() * w;
            double sy = rng.nextDouble() * (horizonY - 58);
            double sr = 0.8 + rng.nextDouble() * 1.45;
            g.setColor(new Color(255, 248, 224, 68 + rng.nextInt(135)));
            g.fill(new Ellipse2D.Double(sx, sy, sr * 2, sr * 2));
        }

        // Jajaran pegunungan gua jauh & puncak kawah gunung lava.
        Path2D.Double farMt = new Path2D.Double();
        farMt.moveTo(0, horizonY);
        farMt.lineTo(w * 0.11, horizonY - 68);
        farMt.lineTo(w * 0.24, horizonY - 30);
        farMt.lineTo(w * 0.39, horizonY - 92);
        farMt.lineTo(w * 0.53, horizonY - 40);
        farMt.lineTo(w * 0.67, horizonY - 82);
        farMt.lineTo(w * 0.77, horizonY - 36);
        farMt.lineTo(volcX - 22, horizonY - 114);
        farMt.lineTo(volcX + 22, horizonY - 114);
        farMt.lineTo(w * 0.96, horizonY - 34);
        farMt.lineTo(w, horizonY - 46);
        farMt.lineTo(w, h);
        farMt.lineTo(0, h);
        farMt.closePath();
        g.setPaint(new GradientPaint(0, (float) (horizonY - 114), new Color(40, 46, 62),
                0, (float) horizonY, new Color(25, 29, 38)));
        g.fill(farMt);

        // Kilau tipis mulut kawah mengikuti kemiringan gunung.
        Shape mtClip = g.getClip();
        g.clip(farMt);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(volcX, horizonY - 114), 34f,
                new float[] { 0f, 0.55f, 1f },
                new Color[] { new Color(255, 186, 68, 195), new Color(255, 98, 26, 85), new Color(255, 92, 24, 0) }));
        g.fill(new Ellipse2D.Double(volcX - 34, horizonY - 140, 68, 56));
        g.setClip(mtClip);

        // Perbukitan hijau belakang untuk efek kedalaman.
        Path2D.Double midHill = new Path2D.Double();
        midHill.moveTo(0, horizonY - 6);
        midHill.curveTo(w * 0.22, horizonY - 42, w * 0.44, horizonY + 12, w * 0.66, horizonY - 26);
        midHill.curveTo(w * 0.82, horizonY - 46, w * 0.93, horizonY - 8, w, horizonY - 18);
        midHill.lineTo(w, h);
        midHill.lineTo(0, h);
        midHill.closePath();
        g.setPaint(new GradientPaint(0, (float) (horizonY - 42), new Color(62, 106, 48),
                0, (float) (horizonY + 46), new Color(39, 68, 30)));
        g.fill(midHill);

        // Gerbang reruntuhan batu kuno di area kiri (latar Adegan 1).
        paintRuinedArch(g, w * 0.14, horizonY + 8);
        paintRuinPillar(g, w * 0.36, horizonY + 12, 46, 78);
        paintRuinPillar(g, altarX - 188, horizonY + 10, 42, 66);
        paintRuinPillar(g, altarX + 168, horizonY + 14, 52, 92);

        // Pepohonan cartoon di sepanjang garis cakrawala.
        paintTree(g, w * 0.05, horizonY + 6, 1.04);
        paintTree(g, w * 0.24, horizonY + 4, 0.84);
        paintTree(g, w * 0.43, horizonY + 6, 0.78);
        paintTree(g, altarX - 242, horizonY + 8, 0.94);
        paintTree(g, altarX + 235, horizonY + 10, 0.88);
        paintTree(g, w * 0.96, horizonY + 8, 0.74);

        // Padang rumput latar depan tempat karakter melangkah.
        Path2D.Double meadow = new Path2D.Double();
        meadow.moveTo(0, horizonY + 14);
        meadow.curveTo(w * 0.28, horizonY - 12, w * 0.60, horizonY + 24, w, horizonY + 2);
        meadow.lineTo(w, h);
        meadow.lineTo(0, h);
        meadow.closePath();
        g.setPaint(new GradientPaint(0, (float) horizonY, new Color(88, 144, 58),
                0, (float) h, new Color(40, 68, 28)));
        g.fill(meadow);

        // Jalur setapak tanah hangat tepat di bawah pijakan kaki karakter menuju altar
        // & terus ke timur.
        Path2D.Double trail = new Path2D.Double();
        trail.moveTo(0, walkY - 16);
        trail.curveTo(w * 0.26, walkY - 28, w * 0.56, walkY - 6, w, walkY - 16);
        trail.lineTo(w, walkY + 34);
        trail.curveTo(w * 0.56, walkY + 46, w * 0.24, walkY + 22, 0, walkY + 34);
        trail.closePath();
        g.setPaint(new GradientPaint(0, (float) (walkY - 28), new Color(128, 90, 56),
                0, (float) (walkY + 46), new Color(72, 48, 28)));
        g.fill(trail);

        // Lentera kayu kecil bernyala lembut tepat di tepi belakang jalur (Adegan 1).
        paintLanternPost(g, w * 0.27, walkY - 20);

        // Rerumputan kecil & kerikil tersebar agar permukaan terasa hidup.
        g.setColor(new Color(118, 182, 74, 150));
        for (int i = 0; i < 18; i++) {
            double gx = 36 + i * (w - 72) / 17.0 + ((i % 3) - 1) * 14;
            double gy = horizonY + 28 + (i % 4) * 11;
            g.fill(new Ellipse2D.Double(gx, gy, 16, 7));
        }
        g.setColor(new Color(148, 128, 102, 130));
        for (int i = 0; i < 12; i++) {
            double px = 60 + ((i * 113) % (int) Math.max(200, w - 120));
            double py = walkY + 14 + (i % 3) * 10;
            g.fill(new Ellipse2D.Double(px, py, 9 + (i % 3) * 3, 4.5));
        }

        // Batu altar berlumut tempat gulungan peta kuno ditemukan.
        double pedY = walkY + 12;
        g.setColor(new Color(0, 0, 0, 105));
        g.fill(new Ellipse2D.Double(altarX - 86, pedY - 2, 172, 26));
        RoundRectangle2D.Double pedBase = new RoundRectangle2D.Double(altarX - 72, pedY - 12, 144, 22, 10, 10);
        RoundRectangle2D.Double pedTop = new RoundRectangle2D.Double(altarX - 58, pedY - 26, 116, 18, 8, 8);
        GradientPaint stone = new GradientPaint(0, (float) (pedY - 26), new Color(152, 148, 136),
                0, (float) (pedY + 10), new Color(68, 66, 60));
        g.setPaint(stone);
        g.fill(pedBase);
        g.fill(pedTop);
        g.setColor(new Color(102, 168, 68, 195));
        g.fill(new RoundRectangle2D.Double(altarX - 56, pedY - 26, 32, 6, 4, 4));
        g.fill(new RoundRectangle2D.Double(altarX + 26, pedY - 12, 34, 5, 4, 4));
        g.setStroke(Theme.STROKE_1_5);
        g.setColor(INK);
        g.draw(pedBase);
        g.draw(pedTop);
        // Ukiran rune samar pada sisi altar.
        g.setColor(new Color(255, 214, 96, 125));
        g.draw(new Line2D.Double(altarX - 24, pedY - 17, altarX + 24, pedY - 17));
    }

    private static void paintRuinedArch(Graphics2D g, double cx, double baseY) {
        double h = 112;
        double span = 96;
        paintRuinPillar(g, cx - span * 0.5 - 24, baseY, 32, h);
        paintRuinPillar(g, cx + span * 0.5 - 8, baseY, 32, h * 0.86);
        RoundRectangle2D.Double lintel = new RoundRectangle2D.Double(cx - span * 0.5 - 32, baseY - h - 10, span * 0.82,
                24, 8, 8);
        g.setPaint(new GradientPaint(0, (float) lintel.y, new Color(138, 142, 134),
                0, (float) lintel.getMaxY(), new Color(72, 74, 70)));
        g.fill(lintel);
        g.setColor(new Color(104, 168, 68, 210));
        g.fill(new RoundRectangle2D.Double(lintel.x + 6, lintel.y, lintel.width * 0.52, 7, 5, 5));
        g.setStroke(Theme.STROKE_1_5);
        g.setColor(INK);
        g.draw(lintel);
    }

    private static void paintRuinPillar(Graphics2D g, double x, double baseY, double w, double h) {
        double y = baseY - h;
        RoundRectangle2D.Double pillar = new RoundRectangle2D.Double(x, y, w, h, 9, 9);
        g.setPaint(new GradientPaint((float) x, 0, new Color(134, 138, 130),
                (float) (x + w), 0, new Color(66, 70, 66)));
        g.fill(pillar);
        Shape old = g.getClip();
        g.clip(pillar);
        g.setColor(new Color(104, 172, 68, 210));
        g.fill(new Ellipse2D.Double(x - 6, y - 6, w * 0.82, 18));
        g.setStroke(Theme.STROKE_1_25);
        g.setColor(new Color(44, 48, 46, 140));
        g.draw(new Line2D.Double(x + 4, y + h * 0.36, x + w * 0.62, y + h * 0.36));
        g.draw(new Line2D.Double(x + w * 0.38, y + h * 0.68, x + w - 4, y + h * 0.68));
        g.setClip(old);
        g.setStroke(Theme.STROKE_1_5);
        g.setColor(INK);
        g.draw(pillar);
    }

    private static void paintLanternPost(Graphics2D g, double x, double baseY) {
        double topY = baseY - 76;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x + 16, topY + 14), 56f,
                new float[] { 0f, 1f }, new Color[] { new Color(255, 214, 96, 118), new Color(255, 168, 48, 0) }));
        g.fill(new Ellipse2D.Double(x - 40, topY - 42, 112, 112));
        g.setColor(WOOD_DARK);
        g.fill(new RoundRectangle2D.Double(x - 4, topY, 8, 78, 3, 3));
        g.fill(new RoundRectangle2D.Double(x - 2, topY, 22, 6, 3, 3));
        RoundRectangle2D.Double lamp = new RoundRectangle2D.Double(x + 10, topY + 6, 12, 16, 4, 4);
        g.setColor(new Color(255, 230, 128));
        g.fill(lamp);
        g.setStroke(Theme.STROKE_1_25);
        g.setColor(INK);
        g.draw(lamp);
    }

    private static void paintTree(Graphics2D g, double cx, double baseY, double s) {
        g.setColor(new Color(86, 52, 28));
        g.fill(new RoundRectangle2D.Double(cx - 7 * s, baseY - 34 * s, 14 * s, 36 * s, 4, 4));
        g.setColor(new Color(48, 92, 36));
        g.fill(new Ellipse2D.Double(cx - 28 * s, baseY - 68 * s, 56 * s, 46 * s));
        g.setColor(new Color(84, 146, 56));
        g.fill(new Ellipse2D.Double(cx - 22 * s, baseY - 82 * s, 44 * s, 38 * s));
        g.setColor(new Color(142, 206, 86, 150));
        g.fill(new Ellipse2D.Double(cx - 14 * s, baseY - 78 * s, 22 * s, 14 * s));
    }

    private static void paintScrollBase(Graphics2D g, int w, int h) {
        RoundRectangle2D.Double sheet = new RoundRectangle2D.Double(0, 6, w, h - 12, 8, 8);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.5, h * 0.5), w * 0.62f,
                new float[] { 0f, 0.72f, 1f },
                new Color[] { new Color(248, 232, 190), new Color(228, 198, 140), new Color(186, 146, 86) }));
        g.fill(sheet);
        g.setStroke(Theme.STROKE_1_25);
        g.setColor(new Color(110, 72, 34, 148));
        g.draw(new Rectangle2D.Double(10, 15, w - 20, h - 30));

        // Sapuan cat air 4 zona yang selaras dengan tata letak LevelSelectPanel.
        paintMiniWash(g, w * 0.17, h * 0.54, w * 0.17f, new Color(118, 178, 76, 108));
        paintMiniWash(g, w * 0.40, h * 0.50, w * 0.16f, new Color(96, 128, 162, 104));
        paintMiniWash(g, w * 0.62, h * 0.54, w * 0.16f, new Color(114, 86, 164, 104));
        paintMiniWash(g, w * 0.83, h * 0.52, w * 0.17f, new Color(214, 92, 42, 114));

        // Ikon mini penanda 4 zona (bukit, gua, kota neon, gunung lava).
        g.setColor(new Color(78, 128, 52, 165));
        g.fill(new Arc2D.Double(w * 0.08, h * 0.25, 42, 28, 0, 180, Arc2D.CHORD));
        Path2D.Double cave = new Path2D.Double();
        cave.moveTo(w * 0.34, h * 0.36);
        cave.lineTo(w * 0.40, h * 0.20);
        cave.lineTo(w * 0.46, h * 0.36);
        cave.closePath();
        g.setColor(new Color(74, 82, 98, 175));
        g.fill(cave);
        g.setColor(new Color(28, 30, 38, 195));
        g.fill(new Arc2D.Double(w * 0.382, h * 0.28, 14, 16, 0, 180, Arc2D.CHORD));
        g.setColor(new Color(84, 62, 126, 175));
        g.fillRect((int) (w * 0.57), (int) (h * 0.24), 10, 22);
        g.fillRect((int) (w * 0.60), (int) (h * 0.19), 12, 27);
        g.fillRect((int) (w * 0.635), (int) (h * 0.25), 10, 21);
        g.setColor(new Color(92, 232, 242, 195));
        g.fillRect((int) (w * 0.604), (int) (h * 0.23), 3, 14);
        Path2D.Double volc = new Path2D.Double();
        volc.moveTo(w * 0.77, h * 0.37);
        volc.lineTo(w * 0.81, h * 0.19);
        volc.lineTo(w * 0.85, h * 0.19);
        volc.lineTo(w * 0.89, h * 0.37);
        volc.closePath();
        g.setColor(new Color(62, 34, 30, 190));
        g.fill(volc);
        g.setColor(new Color(255, 138, 38, 215));
        g.fillRect((int) (w * 0.813), (int) (h * 0.195), (int) (w * 0.034), 11);

        // Kompas kecil di sudut kiri bawah (selaras posisi LevelSelectPanel).
        double compX = w * 0.10;
        double compY = h * 0.81;
        g.setColor(new Color(110, 72, 34, 125));
        g.setStroke(Theme.STROKE_1);
        g.draw(new Ellipse2D.Double(compX - 11, compY - 11, 22, 22));
        MazeRenderer.paintSparkleStar(g, compX, compY, 9.5, new Color(164, 58, 34, 195));

        g.setStroke(Theme.STROKE_2);
        g.setColor(INK);
        g.draw(sheet);
    }

    private static void paintMiniWash(Graphics2D g, double cx, double cy, float r, Color col) {
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), r,
                new float[] { 0f, 1f }, new Color[] { col, Theme.alpha(col, 0) }));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
    }

    private static BufferedImage renderRolledScrollSprite(GraphicsConfiguration gc, double scale) {
        int sw = 92, sh = 42;
        BufferedImage img = Theme.compatibleImage(gc, (int) Math.ceil(sw * scale),
                (int) Math.ceil(sh * scale), Transparency.TRANSLUCENT);
        Graphics2D g = img.createGraphics();
        Theme.quality(g);
        g.scale(scale, scale);
        RoundRectangle2D.Double body = new RoundRectangle2D.Double(14, 10, 64, 22, 9, 9);
        g.setPaint(new GradientPaint(0, 10, new Color(250, 234, 192), 0, 32, new Color(182, 140, 80)));
        g.fill(body);
        g.setStroke(Theme.STROKE_1_5);
        g.setColor(INK);
        g.draw(body);
        // Kenop kuningan di ujung kiri & kanan gulungan.
        for (double kx : new double[] { 6, 76 }) {
            RoundRectangle2D.Double knob = new RoundRectangle2D.Double(kx, 12, 10, 18, 5, 5);
            g.setPaint(new GradientPaint(0, 12, BRASS_LIGHT, 0, 30, BRASS_DARK));
            g.fill(knob);
            g.draw(knob);
        }
        // Pita merah & segel lilin emas di tengah gulungan.
        RoundRectangle2D.Double band = new RoundRectangle2D.Double(40, 9, 12, 24, 3, 3);
        g.setPaint(new GradientPaint(0, 9, SEAL_RED, 0, 33, SEAL_DARK));
        g.fill(band);
        g.draw(band);
        Ellipse2D.Double seal = new Ellipse2D.Double(40, 15, 12, 12);
        g.setColor(GOLD);
        g.fill(seal);
        g.draw(seal);
        g.dispose();
        return img;
    }

    private static BufferedImage renderRollerSprite(GraphicsConfiguration gc, int h, double scale) {
        int padX = 8;
        int rw = ROLLER_W + padX * 2;
        int rh = h + 38;
        BufferedImage img = Theme.compatibleImage(gc, (int) Math.ceil(rw * scale),
                (int) Math.ceil(rh * scale), Transparency.TRANSLUCENT);
        Graphics2D g = img.createGraphics();
        Theme.quality(g);
        g.scale(scale, scale);
        double x = padX;
        double y = 11;
        double sh = h + 16;
        g.setColor(new Color(0, 0, 0, 92));
        g.fill(new RoundRectangle2D.Double(x + 2, y + 4, ROLLER_W, sh, 10, 10));
        RoundRectangle2D.Double shaft = new RoundRectangle2D.Double(x, y, ROLLER_W, sh, 10, 10);
        g.setPaint(new GradientPaint((float) x, 0, WOOD_LIGHT, (float) (x + ROLLER_W), 0, WOOD_DARK));
        g.fill(shaft);
        g.setStroke(Theme.STROKE_1_5);
        g.setColor(INK);
        g.draw(shaft);
        for (double capY : new double[] { y - 7, y + sh - 9 }) {
            RoundRectangle2D.Double cap = new RoundRectangle2D.Double(x - 3, capY, ROLLER_W + 6, 16, 8, 8);
            g.setPaint(new GradientPaint((float) (x - 3), 0, BRASS_LIGHT, (float) (x + ROLLER_W + 3), 0, BRASS_DARK));
            g.fill(cap);
            g.draw(cap);
        }
        g.dispose();
        return img;
    }

    private void buildHeroSprites(GraphicsConfiguration gc, double scale) {
        LevelTheme prev = Theme.activeTheme();
        Theme.apply(LevelTheme.SURFACE);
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

        readySprite = Theme.compatibleImage(gc, (int) Math.ceil(READY_W * scale),
                (int) Math.ceil(READY_H * scale), Transparency.TRANSLUCENT);
        Graphics2D rg = readySprite.createGraphics();
        Theme.quality(rg);
        rg.scale(scale, scale);
        paintDeterminedExplorer(rg, READY_W * 0.48, READY_H * 0.62, cell);
        rg.dispose();
    }

    /**
     * Pose penuh tekad pada Adegan 4: tangan kiri mengepal ke atas, tangan kanan
     * menunjuk/menyangga peta.
     */
    private static void paintDeterminedExplorer(Graphics2D g, double cx, double cy, double s) {
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        BasicStroke outline = new BasicStroke((float) (s * 0.031), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        Color accent = LevelTheme.SURFACE.accent;
        Color accentDeep = LevelTheme.SURFACE.accentDeep;

        // Ujung syal hijau berkibar ditiup angin senja.
        Path2D.Double tail = new Path2D.Double();
        tail.moveTo(cx - s * 0.14, cy + s * 0.01);
        tail.quadTo(cx - s * 0.37, cy + s * 0.04, cx - s * 0.44, cy + s * 0.19);
        tail.lineTo(cx - s * 0.31, cy + s * 0.23);
        tail.quadTo(cx - s * 0.24, cy + s * 0.12, cx - s * 0.12, cy + s * 0.08);
        tail.closePath();
        g.setPaint(new GradientPaint(0, (float) (cy + s * 0.01), accent, 0, (float) (cy + s * 0.23), accentDeep));
        g.fill(tail);
        g.setStroke(outline);
        g.setColor(INK);
        g.draw(tail);

        // Sepatu kulit kokoh.
        for (int side : new int[] { -1, 1 }) {
            RoundRectangle2D.Double boot = new RoundRectangle2D.Double(cx + side * s * 0.095 - s * 0.072,
                    cy + s * 0.23, s * 0.144, s * 0.115, s * 0.09, s * 0.09);
            g.setPaint(new GradientPaint(0, (float) boot.y, new Color(92, 58, 36),
                    0, (float) boot.getMaxY(), new Color(48, 28, 16)));
            g.fill(boot);
            g.setStroke(outline);
            g.setColor(INK);
            g.draw(boot);
        }

        // Lengan kiri terangkat mengepal jelas di luar tepi topi.
        QuadCurve2D.Double leftArm = new QuadCurve2D.Double(
                cx - s * 0.17, cy + s * 0.05,
                cx - s * 0.44, cy - s * 0.08,
                cx - s * 0.37, cy - s * 0.38);
        drawSleeveWithGlove(g, leftArm, cx - s * 0.37, cy - s * 0.40, s, outline);

        // Lengan kanan terulur hangat ke arah gulungan peta terbuka.
        QuadCurve2D.Double rightArm = new QuadCurve2D.Double(
                cx + s * 0.17, cy + s * 0.06,
                cx + s * 0.36, cy + s * 0.04,
                cx + s * 0.46, cy - s * 0.08);
        drawSleeveWithGlove(g, rightArm, cx + s * 0.48, cy - s * 0.09, s, outline);

        // Jaket krem + sabuk emas.
        RoundRectangle2D.Double torso = new RoundRectangle2D.Double(cx - s * 0.19, cy + s * 0.01,
                s * 0.38, s * 0.28, s * 0.18, s * 0.16);
        g.setPaint(new GradientPaint(0, (float) torso.y, new Color(244, 233, 212),
                0, (float) torso.getMaxY(), new Color(196, 176, 146)));
        g.fill(torso);
        g.setColor(new Color(92, 56, 32));
        g.fill(new RoundRectangle2D.Double(torso.x + 1, torso.y + torso.height * 0.62, torso.width - 2, s * 0.068, 4,
                4));
        g.setColor(GOLD);
        g.fill(new RoundRectangle2D.Double(cx - s * 0.045, torso.y + torso.height * 0.59, s * 0.09, s * 0.084, 2, 2));
        g.setStroke(outline);
        g.setColor(INK);
        g.draw(torso);

        // Syal aksen tema permukaan (hijau).
        RoundRectangle2D.Double collar = new RoundRectangle2D.Double(cx - s * 0.20, cy - s * 0.035,
                s * 0.40, s * 0.115, s * 0.11, s * 0.11);
        g.setPaint(new GradientPaint(0, (float) collar.y, Theme.mix(accent, Color.WHITE, 0.22),
                0, (float) collar.getMaxY(), accentDeep));
        g.fill(collar);
        g.draw(collar);

        // Kepala dengan tatapan mantap & senyum percaya diri.
        double headR = s * 0.195;
        double headY = cy - s * 0.155;
        Ellipse2D.Double head = new Ellipse2D.Double(cx - headR, headY - headR, headR * 2, headR * 1.92);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - headR * 0.25, headY - headR * 0.25),
                (float) (headR * 1.5), new float[] { 0f, 1f },
                new Color[] { new Color(255, 224, 194), new Color(224, 173, 134) }));
        g.fill(head);
        g.setColor(new Color(238, 128, 114, 120));
        g.fill(new Ellipse2D.Double(cx - headR * 0.54, headY + headR * 0.24, headR * 0.30, headR * 0.18));
        g.fill(new Ellipse2D.Double(cx + headR * 0.34, headY + headR * 0.24, headR * 0.30, headR * 0.18));
        g.setColor(new Color(34, 20, 16));
        for (double ex : new double[] { cx - headR * 0.28, cx + headR * 0.34 }) {
            g.fill(new Ellipse2D.Double(ex - s * 0.027, headY + headR * 0.02, s * 0.054, s * 0.068));
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(ex - s * 0.012, headY + headR * 0.04, s * 0.022, s * 0.022));
            g.setColor(new Color(34, 20, 16));
        }
        g.setStroke(
                new BasicStroke(Math.max(1.8f, (float) (s * 0.023)), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(cx - headR * 0.14, headY + headR * 0.24, headR * 0.42, headR * 0.28, 200, 145,
                Arc2D.OPEN));
        g.setStroke(outline);
        g.setColor(INK);
        g.draw(head);

        // Topi petualang dengan pita hijau & gesper emas.
        double brimY = headY - headR * 0.52;
        Ellipse2D.Double brim = new Ellipse2D.Double(cx - s * 0.31, brimY - s * 0.095, s * 0.62, s * 0.21);
        g.setPaint(new GradientPaint(0, (float) brim.y, new Color(168, 106, 56),
                0, (float) brim.getMaxY(), new Color(98, 56, 26)));
        g.fill(brim);
        g.draw(brim);
        RoundRectangle2D.Double crown = new RoundRectangle2D.Double(cx - s * 0.195, brimY - s * 0.22,
                s * 0.39, s * 0.25, s * 0.22, s * 0.18);
        g.setPaint(new GradientPaint(0, (float) crown.y, new Color(196, 129, 72),
                0, (float) crown.getMaxY(), new Color(120, 72, 34)));
        g.fill(crown);
        g.setColor(accent);
        g.fill(new RoundRectangle2D.Double(crown.x + 1, crown.y + crown.height * 0.60, crown.width - 2, s * 0.068, 3,
                3));
        g.setColor(GOLD);
        g.fill(new RoundRectangle2D.Double(cx - s * 0.046, crown.y + crown.height * 0.57, s * 0.092, s * 0.082, 2, 2));
        g.draw(crown);
    }

    private static void drawSleeveWithGlove(Graphics2D g, QuadCurve2D.Double arm,
            double gx, double gy, double s, BasicStroke outline) {
        g.setStroke(new BasicStroke((float) (s * 0.11), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(INK);
        g.draw(arm);
        g.setStroke(new BasicStroke((float) (s * 0.068), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(238, 224, 200));
        g.draw(arm);
        double hr = s * 0.065;
        Ellipse2D.Double glove = new Ellipse2D.Double(gx - hr, gy - hr, hr * 2, hr * 2);
        g.setPaint(new GradientPaint(0, (float) (gy - hr), new Color(142, 92, 54),
                0, (float) (gy + hr), new Color(88, 52, 28)));
        g.fill(glove);
        g.setStroke(outline);
        g.setColor(INK);
        g.draw(glove);
    }

    private static void paintNarrationFrame(Graphics2D g, Rectangle2D.Double r) {
        double rad = 20;
        g.setColor(new Color(0, 0, 0, 130));
        g.fill(new RoundRectangle2D.Double(r.x, r.y + 5, r.width, r.height, rad, rad));
        RoundRectangle2D.Double box = new RoundRectangle2D.Double(r.x, r.y, r.width, r.height, rad, rad);
        g.setPaint(new GradientPaint(0, (float) r.y, new Color(46, 34, 26, 242),
                0, (float) r.getMaxY(), new Color(24, 17, 14, 248)));
        g.fill(box);
        g.setStroke(Theme.STROKE_2);
        g.setColor(INK);
        g.draw(box);
        g.setStroke(Theme.STROKE_1_1);
        g.setColor(new Color(236, 184, 78, 128));
        g.draw(new RoundRectangle2D.Double(r.x + 1.5, r.y + 1.5, r.width - 3, r.height - 3, rad - 1.5, rad - 1.5));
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

        if (pendingSnapshot && snapshotProvider != null) {
            pendingSnapshot = false;
            mapSnapshotScale = scale;
            mapSnapshot = snapshotProvider.capture(g.getDeviceConfiguration(), w, h, scale, targetMapRect);
        }

        Composite oldComp = g.getComposite();
        if (phase == Phase.ZOOM_TO_MAP) {
            paintZoomTransition(g, w, h, scale, oldComp);
        } else {
            paintStoryFrame(g, w, h, scale, 1.0, true, oldComp);
        }

        // Tombol Skip / Lewati tetap berada di pojok kanan atas selama intro
        // berlangsung.
        double sw = Math.max(152, skipBtn.preferredWidth(g));
        skipBtn.bounds.setRect(w - 28 - sw, 14, sw, 38);
        if (phase == Phase.ZOOM_TO_MAP) {
            double aSkip = 1.0 - Theme.easeOutCubic(zoomTime / (ZOOM_DURATION * 0.45));
            if (aSkip > 0.02) {
                g.setComposite(Theme.alphaComposite(aSkip));
                skipBtn.paint(g, scale);
                g.setComposite(oldComp);
            }
        } else {
            skipBtn.paint(g, scale);
        }

        g.dispose();
    }

    private void paintStoryFrame(Graphics2D g, int w, int h, double scale,
            double chromeAlpha, boolean drawScroll, Composite oldComp) {
        g.drawImage(outerBackdropCache, 0, 0, w, h, null);

        // Label kecil prolog di pojok kiri atas (rapi sejajar tombol Skip).
        if (chromeAlpha > 0.01) {
            g.setComposite(Theme.alphaComposite(chromeAlpha * 0.88));
            g.setFont(TOP_TAG_FONT);
            g.setColor(GOLD_SOFT);
            g.drawString("PROLOG  ·  " + OPENING_TITLE.toUpperCase(), (float) stageRect.x + 4, 38f);
            g.setComposite(oldComp);
        }

        double camX = currentCamX();
        int sx = (int) Math.round(stageRect.x);
        int sy = (int) Math.round(stageRect.y);
        int sw = (int) Math.round(stageRect.width);
        int sh = (int) Math.round(stageRect.height);

        Shape oldClip = g.getClip();
        g.clipRect(sx, sy, sw, sh);
        g.drawImage(stageWorldCache, sx, sy, sx + sw, sy + sh,
                (int) Math.round(camX * scale), 0,
                (int) Math.round((camX + sw) * scale), stageWorldCache.getHeight(), null);

        // Kunang-kunang emas melayang tenang di padang rumput senja.
        g.setColor(FIREFLY_COL);
        for (int i = 0; i < 12; i++) {
            double fx = sx
                    + ((i * 137.0 + totalTime * (12 + (i % 3) * 4) - camX * 0.65) % (sw + 40) + sw + 40) % (sw + 40)
                    - 20;
            double fy = sy + sh * (0.28 + (i % 5) * 0.12) + Math.sin(totalTime * 1.9 + i * 1.3) * 12;
            double fa = 0.25 + 0.55 * (0.5 + 0.5 * Math.sin(totalTime * 2.8 + i * 1.7));
            g.setComposite(Theme.alphaComposite(fa));
            speckScratch.setFrame(fx - 2.3, fy - 2.3, 4.6, 4.6);
            g.fill(speckScratch);
        }
        g.setComposite(oldComp);

        // Debu langkah petualang.
        for (double[] d : dusts) {
            if (d[4] <= 0)
                continue;
            double k = 1.0 - d[3] / d[4];
            int sz = (int) Math.round(DUST_SIZE * (0.62 + 0.78 * (1 - k)));
            g.setComposite(Theme.alphaComposite(0.54 * k * k));
            g.drawImage(dustSprite, (int) Math.round(sx + d[0] - camX - sz * 0.5),
                    (int) Math.round(sy + d[1] - sz * 0.5), sz, sz, null);
        }
        g.setComposite(oldComp);

        // Gulungan peta kuno (tertutup berkilau di Adegan 1–2, terangkat & terbuka di
        // Adegan 3–4).
        double altarSx = sx + altarWorldX - camX;
        if (drawScroll) {
            paintStageScroll(g, altarSx, sy, oldComp);
        }

        // Karakter petualang utama (berjalan/mengamati di Adegan 1–3, pose tekad di
        // Adegan 4).
        paintStageHero(g, sx + currentHeroWorldX() - camX, sy + walkLocalY);

        // Early credits & judul emas 3D muncul halus di ruang langit atas pada Adegan
        // 4.
        if (sceneIndex == 3 && chromeAlpha > 0.01) {
            paintEarlyCredits(g, sx, sy, sw, chromeAlpha, oldComp);
        }

        // Fade-in singkat dari gelap saat cerita pembuka baru dimulai.
        if (totalTime < 0.45 && sceneIndex == 0 && phase == Phase.STORY) {
            g.setColor(BG_DARK);
            g.setComposite(Theme.alphaComposite(1.0 - totalTime / 0.45));
            g.fillRect(sx, sy, sw, sh);
            g.setComposite(oldComp);
        }
        g.setClip(oldClip);

        // Bingkai perunggu-emas mengelilingi panggung adegan.
        g.setStroke(FRAME_STROKE);
        g.setColor(FRAME_GOLD);
        g.drawRect(sx, sy, sw, sh);
        g.setStroke(Theme.STROKE_1_5);
        g.setColor(INK);
        g.drawRect(sx - 1, sy - 1, sw + 2, sh + 2);

        if (chromeAlpha > 0.01) {
            paintNarrationAndControls(g, w, h, scale, chromeAlpha, oldComp);
        }
    }

    private void paintStageScroll(Graphics2D g, double cx, int stageY, Composite oldComp) {
        if (sceneIndex <= 1) {
            double ry = stageY + scrollRestLocalY;
            boolean discovery = (sceneIndex == 1);
            double pulse = 0.5 + 0.5 * Math.sin(totalTime * (discovery ? 4.4 : 2.6));
            int gSz = discovery ? (int) (176 + pulse * 36) : (int) (108 + pulse * 20);
            g.setComposite(Theme.alphaComposite(discovery ? (0.48 + 0.34 * pulse) : (0.22 + 0.16 * pulse)));
            g.drawImage(glowSprite, (int) Math.round(cx - gSz * 0.5), (int) Math.round(ry - gSz * 0.5), gSz, gSz, null);

            if (discovery) {
                double ringP = (sceneTime * 0.78) % 1.0;
                double rr = 22 + ringP * 68;
                g.setColor(RING_GOLD);
                g.setStroke(RING_STROKE);
                g.setComposite(Theme.alphaComposite((1.0 - ringP) * 0.72));
                g.drawOval((int) Math.round(cx - rr), (int) Math.round(ry - rr * 0.62),
                        (int) Math.round(rr * 2), (int) Math.round(rr * 1.24));
            }
            g.setComposite(oldComp);
            g.drawImage(rolledScrollSprite, (int) Math.round(cx - 46), (int) Math.round(ry - 21), 92, 42, null);

            // Kilau kecil memancing perhatian pemain.
            int spSz = (int) Math.round((discovery ? 26 : 18) * (0.65 + 0.45 * pulse));
            g.setComposite(Theme.alphaComposite(discovery ? (0.55 + 0.45 * pulse) : (0.35 + 0.45 * pulse)));
            g.drawImage(sparkleSprite, (int) Math.round(cx + 18 - spSz * 0.5),
                    (int) Math.round(ry - 16 - spSz * 0.5), spSz, spSz, null);
            if (discovery) {
                int sp2 = (int) Math.round(19 * (1.05 - 0.35 * pulse));
                g.drawImage(sparkleSprite, (int) Math.round(cx - 26 - sp2 * 0.5),
                        (int) Math.round(ry - 12 - sp2 * 0.5), sp2, sp2, null);
            }
            g.setComposite(oldComp);
            return;
        }

        // Adegan 3: terangkat dari altar, kilatan buka segel, terbentang, lalu
        // menggambar jalur 4 zona.
        double u3 = sceneIndex == 2 ? Theme.clamp(sceneTime / SCENES[2].duration, 0, 1) : 1.0;
        double liftT = Theme.easeOutCubic(Theme.clamp(u3 / 0.25, 0, 1));
        double openT = Theme.easeOutCubic(Theme.clamp((u3 - 0.23) / 0.36, 0, 1));
        double routeT = Theme.easeInOutCubic(Theme.clamp((u3 - 0.42) / 0.46, 0, 1));

        double hover = Math.sin(totalTime * 2.2) * 4.2 * liftT;
        double cy = stageY + scrollRestLocalY + (scrollOpenLocalY - scrollRestLocalY) * liftT + hover;

        double glowAlpha = (0.38 + 0.52 * openT) * (0.84 + 0.16 * Math.sin(totalTime * 2.8));
        int gSz = (int) Math.round(GLOW_SIZE * (0.48 + 0.56 * openT));
        g.setComposite(Theme.alphaComposite(glowAlpha));
        g.drawImage(glowSprite, (int) Math.round(cx - gSz * 0.5), (int) Math.round(cy - gSz * 0.5), gSz, gSz, null);
        g.setComposite(oldComp);

        if (u3 < 0.23) {
            double wiggle = u3 > 0.16 ? Math.sin(totalTime * 52) * 2.4 : 0;
            g.drawImage(rolledScrollSprite, (int) Math.round(cx + wiggle - 46), (int) Math.round(cy - 21), 92, 42,
                    null);
            return;
        }

        paintOpenScroll(g, cx, cy, scrollFullW, scrollH, openT, routeT, 1.0, oldComp);

        // Kilatan emas singkat tepat saat segel terbuka.
        if (sceneIndex == 2 && u3 >= 0.23 && u3 < 0.37) {
            double f = 1.0 - (u3 - 0.23) / 0.14;
            int fSz = (int) Math.round(280 + (1 - f) * 140);
            g.setColor(GOLD_FLASH);
            g.setComposite(Theme.alphaComposite(0.55 * f * f));
            g.fillOval((int) Math.round(cx - fSz * 0.5), (int) Math.round(cy - fSz * 0.38), fSz, (int) (fSz * 0.76));
            g.setComposite(oldComp);
        }

        // Bintang kilau lembut mengelilingi peta yang sudah terbuka.
        if (openT > 0.25) {
            for (double[] sp : SPARKLES) {
                double tw = (0.22 + 0.78 * (0.5 + 0.5 * Math.sin(totalTime * sp[3] + sp[4]))) * openT;
                int sz = (int) Math.round(SPARKLE_SIZE * sp[2] * (0.76 + 0.24 * tw));
                g.setComposite(Theme.alphaComposite(tw));
                g.drawImage(sparkleSprite, (int) Math.round(cx + sp[0] * scrollFullW * openT - sz * 0.5),
                        (int) Math.round(cy + sp[1] * scrollH - sz * 0.5), sz, sz, null);
            }
            g.setComposite(oldComp);
        }
    }

    private void paintOpenScroll(Graphics2D g, double cx, double cy, double w, double h,
            double openT, double routeT, double rollerAlpha, Composite oldComp) {
        double revealW = 14 + (w - 14) * openT;
        int rx = (int) Math.round(cx - revealW * 0.5);
        int ry = (int) Math.round(cy - h * 0.5);
        int rw = Math.max(0, (int) Math.round(revealW));
        int rh = Math.max(0, (int) Math.round(h));
        double leftX = cx - w * 0.5;
        double topY = cy - h * 0.5;

        Shape oldClip = g.getClip();
        g.clipRect(rx, ry, rw, rh);
        g.drawImage(scrollMapCache, (int) Math.round(leftX), (int) Math.round(topY),
                (int) Math.round(w), (int) Math.round(h), null);

        // Gambar jalur putus-putus merah secara progresif melintasi 4 zona.
        if (routeT > 0.01 && routeTotalLen > 0) {
            double target = routeTotalLen * routeT;
            double acc = 0;
            double sx = w / scrollFullW;
            double sy = h / scrollH;
            routeScratch.reset();
            routeScratch.moveTo(leftX + MINI_ROUTE[0][0] * w, topY + MINI_ROUTE[0][1] * h);
            for (int i = 0; i < routeSegLen.length; i++) {
                double seg = routeSegLen[i];
                double x1 = leftX + MINI_ROUTE[i][0] * w;
                double y1 = topY + MINI_ROUTE[i][1] * h;
                double x2 = leftX + MINI_ROUTE[i + 1][0] * w;
                double y2 = topY + MINI_ROUTE[i + 1][1] * h;
                if (acc + seg <= target) {
                    routeScratch.lineTo(x2, y2);
                    acc += seg;
                } else {
                    double frac = Math.max(0, (target - acc) / seg);
                    routeScratch.lineTo(x1 + (x2 - x1) * frac, y1 + (y2 - y1) * frac);
                    break;
                }
            }
            g.setStroke(TRAIL_STROKE);
            g.setColor(TRAIL_CRIMSON);
            g.draw(routeScratch);

            double nr = 6.4 * Math.min(sx, sy);
            for (int b = 0; b < MINI_BEACON_IDX.length; b++) {
                double thresh = b / (double) (MINI_BEACON_IDX.length - 1);
                if (routeT + 0.02 < thresh)
                    continue;
                int idx = MINI_BEACON_IDX[b];
                double nx = leftX + MINI_ROUTE[idx][0] * w;
                double ny = topY + MINI_ROUTE[idx][1] * h;
                if (b < MINI_BEACON_IDX.length - 1) {
                    g.setColor(MINI_NODE_COLORS[b]);
                    g.fillOval((int) Math.round(nx - nr), (int) Math.round(ny - nr),
                            (int) Math.round(nr * 2), (int) Math.round(nr * 2));
                    g.setStroke(Theme.STROKE_1_5);
                    g.setColor(INK);
                    g.drawOval((int) Math.round(nx - nr), (int) Math.round(ny - nr),
                            (int) Math.round(nr * 2), (int) Math.round(nr * 2));
                } else {
                    double pop = Theme.easeOutBack(Theme.clamp((routeT - 0.90) / 0.10, 0, 1));
                    double xr = 11.5 * pop * Math.min(sx, sy);
                    g.setStroke(X_STROKE);
                    g.setColor(X_CRIMSON);
                    g.drawLine((int) Math.round(nx - xr), (int) Math.round(ny - xr),
                            (int) Math.round(nx + xr), (int) Math.round(ny + xr));
                    g.drawLine((int) Math.round(nx + xr), (int) Math.round(ny - xr),
                            (int) Math.round(nx - xr), (int) Math.round(ny + xr));
                }
            }
        }
        g.setClip(oldClip);

        if (rollerAlpha > 0.01) {
            g.setComposite(Theme.alphaComposite(rollerAlpha));
            double rScale = h / scrollH;
            int drw = (int) Math.round((ROLLER_W + 16) * rScale);
            int drh = (int) Math.round((scrollH + 26) * rScale);
            g.drawImage(rollerSprite, (int) Math.round(cx - revealW * 0.5 - drw * 0.5),
                    (int) Math.round(cy - drh * 0.5), drw, drh, null);
            g.drawImage(rollerSprite, (int) Math.round(cx + revealW * 0.5 - drw * 0.5),
                    (int) Math.round(cy - drh * 0.5), drw, drh, null);
            g.setComposite(oldComp);
        }
    }

    private void paintStageHero(Graphics2D g, double hx, double footY) {
        if (sceneIndex >= 3) {
            double bob = Math.sin(totalTime * 2.8) * 2.4;
            g.setColor(SHADOW_COL);
            g.fillOval((int) Math.round(hx - 29), (int) Math.round(footY - 8), 58, 16);
            g.drawImage(readySprite, (int) Math.round(hx - READY_W * 0.48),
                    (int) Math.round(footY - READY_H * 0.85 - bob), READY_W, READY_H, null);
            return;
        }
        boolean walking = isHeroWalking();
        int frame = 0;
        double hop = 0;
        if (walking) {
            double rate = sceneIndex == 1 && sceneTime > SCENES[1].duration * 0.5 ? 9.2 : 7.0;
            int step = (int) (totalTime * rate) % 4;
            frame = (step == 1) ? 1 : (step == 3 ? 2 : 0);
            hop = Math.abs(Math.sin(totalTime * rate * Math.PI * 0.5)) * 7.5;
        } else if (sceneIndex == 2 && sceneTime > SCENES[2].duration * 0.23 && sceneTime < SCENES[2].duration * 0.36) {
            double jt = (sceneTime - SCENES[2].duration * 0.23) / (SCENES[2].duration * 0.13);
            hop = Math.sin(jt * Math.PI) * 11.0;
        }
        g.drawImage(walkSprites[frame], (int) Math.round(hx - HERO_SIZE * 0.5),
                (int) Math.round(footY - HERO_SIZE * 0.77 - hop), HERO_SIZE, HERO_SIZE, null);

        // Balon tanda seru "!" singkat saat menyadari kilau gulungan di Adegan 2.
        if (sceneIndex == 1) {
            double u = sceneTime / SCENES[1].duration;
            if (u >= 0.23 && u < 0.54) {
                double pop = u < 0.32 ? Theme.easeOutBack((u - 0.23) / 0.09)
                        : (u > 0.46 ? 1.0 - (u - 0.46) / 0.08 : 1.0);
                int r = (int) Math.round(18 * pop);
                if (r > 2) {
                    int bx = (int) Math.round(hx + 6);
                    int by = (int) Math.round(footY - 104 - (1 - pop) * 8);
                    g.setColor(BADGE_BG);
                    g.fillOval(bx - r, by - r, r * 2, r * 2);
                    g.setStroke(Theme.STROKE_2);
                    g.setColor(INK);
                    g.drawOval(bx - r, by - r, r * 2, r * 2);
                    if (pop > 0.55) {
                        g.setFont(ALERT_FONT);
                        UIButton.drawCentered(g, "!", bx, by + 1, X_CRIMSON);
                    }
                }
            }
        }
    }

    private void paintEarlyCredits(Graphics2D g, int sx, int sy, int sw, double chromeAlpha, Composite oldComp) {
        double cx = sx + sw * 0.5;
        double aPresent = Theme.easeOutCubic(sceneTime / 0.55) * chromeAlpha;
        double aTitle = Theme.easeOutCubic((sceneTime - 0.22) / 0.72) * chromeAlpha;
        double aSub = Theme.easeOutCubic((sceneTime - 0.56) / 0.65) * chromeAlpha;
        double aRole = Theme.easeOutCubic((sceneTime - 0.85) / 0.65) * chromeAlpha;

        // Redup gradasi halus di bagian langit atas agar tipografi judul emas jelas
        // tanpa garis batas.
        int scrimH = Math.max(120, (int) Math.round(stageRect.height * 0.56));
        g.setComposite(Theme.alphaComposite(aPresent));
        g.drawImage(skyScrimMask, sx, sy, sw, scrimH, null);

        double skyH = Math.max(145, scrollOpenLocalY - scrollH * 0.5);
        double baseY = sy + Math.max(14, (skyH - 146) * 0.45);
        double titleScale = skyH < 168 ? 0.86 : 1.0;

        if (aPresent > 0.01) {
            g.setComposite(Theme.alphaComposite(aPresent));
            g.setFont(EYEBROW_FONT);
            UIButton.drawCentered(g, PRESENT_LINE, cx, baseY + 14, GOLD);
        }
        if (aTitle > 0.01) {
            g.setComposite(Theme.alphaComposite(aTitle));
            double lift = (1 - aTitle) * 12;
            int tw = (int) Math.round(TITLE_W * titleScale);
            int th = (int) Math.round(TITLE_H * titleScale);
            g.drawImage(titleSprite, (int) Math.round(cx - tw * 0.5),
                    (int) Math.round(baseY + 62 - th * 0.48 + lift), tw, th, null);
        }
        if (aSub > 0.01) {
            g.setComposite(Theme.alphaComposite(aSub));
            g.setFont(CREDIT_FONT);
            UIButton.drawCentered(g, CREDIT_SUBLINE, cx, baseY + 108, GOLD_SOFT);
        }
        if (aRole > 0.01) {
            g.setComposite(Theme.alphaComposite(aRole * 0.86));
            g.setFont(ROLE_FONT);
            UIButton.drawCentered(g, CREDIT_ROLE_LINE, cx, baseY + 130, STORY_TEXT);
        }
        g.setComposite(oldComp);
    }

    private void paintNarrationAndControls(Graphics2D g, int w, int h, double scale,
            double chromeAlpha, Composite oldComp) {
        SceneBeat beat = SCENES[sceneIndex];
        double textIn = Theme.easeOutCubic(sceneTime / 0.42) * chromeAlpha;
        double cx = w * 0.5;
        double ncy = narrationRect.getCenterY();

        g.setComposite(Theme.alphaComposite(textIn));
        g.setFont(STORY_TAG);
        UIButton.drawCentered(g, beat.tag, cx, ncy - 30, GOLD);
        g.setFont(STORY_FONT);
        UIButton.drawCentered(g, beat.line1, cx, ncy - 1, STORY_TEXT);
        UIButton.drawCentered(g, beat.line2, cx, ncy + 23, GOLD_SOFT);
        g.setComposite(oldComp);

        // Baris bawah: indikator progres 4 adegan (klik langsung untuk lompat) + tombol
        // Lanjut / Buka Peta.
        g.setComposite(Theme.alphaComposite(chromeAlpha));
        double barY = h - 35;
        double dotGap = 10;
        double dotH = 8;
        double totalDotW = 0;
        for (int i = 0; i < SCENES.length; i++) {
            totalDotW += (i == sceneIndex ? 52 : 18);
            if (i + 1 < SCENES.length)
                totalDotW += dotGap;
        }
        double dx = stageRect.x + 6;
        for (int i = 0; i < SCENES.length; i++) {
            double dw = (i == sceneIndex) ? 52 : 18;
            dotBounds[i].setRect(dx - 4, barY - 12, dw + 8, 24);
            int ix = (int) Math.round(dx);
            int iy = (int) Math.round(barY - dotH * 0.5);
            int iw = (int) Math.round(dw);
            int ih = (int) dotH;
            if (i < sceneIndex) {
                g.setColor(PILL_DONE);
                g.fillRoundRect(ix, iy, iw, ih, ih, ih);
            } else if (i == sceneIndex) {
                g.setColor(PILL_BG);
                g.fillRoundRect(ix, iy, iw, ih, ih, ih);
                int fillW = Math.max(ih, (int) Math.round(iw * Theme.clamp(sceneTime / beat.duration, 0, 1)));
                g.setColor(PILL_ACTIVE);
                g.fillRoundRect(ix, iy, fillW, ih, ih, ih);
            } else {
                g.setColor(i == hoveredDot ? PILL_DONE : PILL_BG);
                g.fillRoundRect(ix, iy, iw, ih, ih, ih);
            }
            dx += dw + dotGap;
        }

        g.setFont(HINT_FONT);
        g.setColor(HINT_TEXT);
        String hint = sceneIndex < SCENES.length - 1
                ? "Klik layar / Spasi untuk adegan berikutnya"
                : "Klik layar / Spasi untuk masuk ke peta";
        g.drawString(hint, (float) (stageRect.x + 6 + totalDotW + 16), (float) (barY + 4));

        MainMenuPanel.MenuButton primary = primaryButton();
        double btnH = 40;
        double btnW = Math.max(182, primary.preferredWidth(g));
        primary.bounds.setRect(stageRect.getMaxX() - btnW, barY - btnH * 0.5, btnW, btnH);
        primary.paint(g, scale);
        g.setComposite(oldComp);
    }

    /**
     * Transisi zoom-in mulus dari gulungan peta kuno yang terbuka tepat memenuhi
     * area
     * perkamen pada {@link LevelSelectPanel} hingga menyatu tanpa jeda visual.
     */
    private void paintZoomTransition(Graphics2D g, int w, int h, double scale, Composite oldComp) {
        double u = Theme.easeInOutCubic(Theme.clamp(zoomTime / ZOOM_DURATION, 0, 1));
        double chromeAlpha = 1.0 - Theme.easeOutCubic(Theme.clamp(u / 0.36, 0, 1));
        double startCx = stageRect.x + altarWorldX - PAN_RANGE;
        double startCy = stageRect.y + scrollOpenLocalY + Math.sin(totalTime * 2.2) * 4.2 * (1.0 - u);
        double startX = startCx - scrollFullW * 0.5;
        double startY = startCy - scrollH * 0.5;

        double endX = mapSnapshot != null ? targetMapRect.x : 0;
        double endY = mapSnapshot != null ? targetMapRect.y : 0;
        double endW = mapSnapshot != null ? targetMapRect.width : w;
        double endH = mapSnapshot != null ? targetMapRect.height : h;

        double curX = startX + (endX - startX) * u;
        double curY = startY + (endY - startY) * u;
        double curW = scrollFullW + (endW - scrollFullW) * u;
        double curH = scrollH + (endH - scrollH) * u;

        // 1. Adegan 4 di belakang (tanpa gulungan statis) tetap terlihat lalu meredup
        // halus.
        paintStoryFrame(g, w, h, scale, chromeAlpha, false, oldComp);

        // 2. Redupkan latar prolog ke nuansa meja kayu, lalu tampilkan hanya tepi luar
        // & header peta
        // (tanpa menggambar ulang isi perkamen di belakang agar tidak muncul bayangan
        // ganda).
        double deskFade = Theme.easeInOutCubic(Theme.clamp((u - 0.12) / 0.62, 0, 1));
        g.setColor(mapSnapshot != null ? DESK_DARK : PARCHMENT_FALLBACK);
        g.setComposite(Theme.alphaComposite(deskFade * (mapSnapshot != null ? 0.92 : 1.0)));
        g.fillRect(0, 0, w, h);
        g.setComposite(oldComp);

        if (mapSnapshot != null) {
            double outerAlpha = Theme.easeInOutCubic(Theme.clamp((u - 0.42) / 0.54, 0, 1));
            if (outerAlpha > 0.01) {
                int ix1 = Math.max(0, (int) Math.round(endX));
                int iy1 = Math.max(0, (int) Math.round(endY));
                int ix2 = Math.min(w, (int) Math.round(endX + endW));
                int iy2 = Math.min(h, (int) Math.round(endY + endH));
                g.setComposite(Theme.alphaComposite(outerAlpha));
                blitSnapshotRegion(g, 0, 0, w, iy1); // Header atas "Peta Petualangan"
                blitSnapshotRegion(g, 0, iy2, w, h); // Tepi meja bawah
                blitSnapshotRegion(g, 0, iy1, ix1, iy2); // Tepi meja kiri
                blitSnapshotRegion(g, ix2, iy1, w, iy2); // Tepi meja kanan
                g.setComposite(oldComp);
            }
        }

        // 3. Gulungan peta membesar halus sambil cross-fade tepat ke perkamen asli
        // LevelSelectPanel.
        double curCx = curX + curW * 0.5;
        double curCy = curY + curH * 0.5;
        double rollerAlpha = 1.0 - Theme.easeOutCubic(Theme.clamp((u - 0.26) / 0.58, 0, 1));
        double mapReveal = mapSnapshot != null ? Theme.easeInOutCubic(Theme.clamp((u - 0.14) / 0.56, 0, 1)) : 0.0;

        if (mapReveal < 0.99) {
            g.setComposite(Theme.alphaComposite(1.0 - mapReveal * 0.85));
            paintOpenScroll(g, curCx, curCy, curW, curH, 1.0, 1.0, 0.0, oldComp);
            g.setComposite(oldComp);
        }
        if (mapSnapshot != null && mapReveal > 0.01) {
            int sx1 = Math.max(0, (int) Math.round(endX * mapSnapshotScale));
            int sy1 = Math.max(0, (int) Math.round(endY * mapSnapshotScale));
            int sx2 = Math.min(mapSnapshot.getWidth(), (int) Math.round((endX + endW) * mapSnapshotScale));
            int sy2 = Math.min(mapSnapshot.getHeight(), (int) Math.round((endY + endH) * mapSnapshotScale));
            g.setComposite(Theme.alphaComposite(mapReveal));
            g.drawImage(mapSnapshot,
                    (int) Math.round(curX), (int) Math.round(curY),
                    (int) Math.round(curX + curW), (int) Math.round(curY + curH),
                    sx1, sy1, sx2, sy2, null);
            g.setComposite(oldComp);
        }

        // Kilau tepi emas singkat selama lembaran membentang.
        double rimGlow = Math.sin(u * Math.PI);
        if (rimGlow > 0.02) {
            g.setStroke(ZOOM_RIM_STROKE);
            g.setColor(RING_GOLD);
            g.setComposite(Theme.alphaComposite(rimGlow * 0.62));
            g.drawRoundRect((int) Math.round(curX), (int) Math.round(curY),
                    (int) Math.round(curW), (int) Math.round(curH), 18, 18);
            g.setComposite(oldComp);
        }

        // Kedua kayu gulungan bergeser keluar tepi sambil menghilang.
        if (rollerAlpha > 0.01) {
            g.setComposite(Theme.alphaComposite(rollerAlpha));
            double rScale = Math.min(2.1, curH / scrollH);
            int drw = (int) Math.round((ROLLER_W + 16) * rScale);
            int drh = (int) Math.round((scrollH + 26) * rScale);
            g.drawImage(rollerSprite, (int) Math.round(curX - drw * 0.5),
                    (int) Math.round(curCy - drh * 0.5), drw, drh, null);
            g.drawImage(rollerSprite, (int) Math.round(curX + curW - drw * 0.5),
                    (int) Math.round(curCy - drh * 0.5), drw, drh, null);
            g.setComposite(oldComp);
        }
    }

    private void blitSnapshotRegion(Graphics2D g, int x1, int y1, int x2, int y2) {
        if (x2 <= x1 || y2 <= y1 || mapSnapshot == null)
            return;
        int sx1 = Math.max(0, (int) Math.round(x1 * mapSnapshotScale));
        int sy1 = Math.max(0, (int) Math.round(y1 * mapSnapshotScale));
        int sx2 = Math.min(mapSnapshot.getWidth(), (int) Math.round(x2 * mapSnapshotScale));
        int sy2 = Math.min(mapSnapshot.getHeight(), (int) Math.round(y2 * mapSnapshotScale));
        g.drawImage(mapSnapshot, x1, y1, x2, y2, sx1, sy1, sx2, sy2, null);
    }
}
