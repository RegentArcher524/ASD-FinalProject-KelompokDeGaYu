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
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.Transparency;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.Timer;

/**
 * Layar pemilihan level (state {@link GameScreen#LEVEL_SELECT}) berbentuk peta
 * harta karun
 * perkamen kuno bergaya cartoon realistis. Jalur putus-putus berkelok melewati
 * 4 zona
 * (Tanah → Gua Bawah Tanah → Kota Bawah Tanah → Zona Lava), diakhiri tanda
 * silang merah "X"
 * serta peti harta karun mini, dan menampilkan avatar petualang kecil pada
 * level aktif terbaru.
 * Seluruh latar peta statis di-cache ke {@link BufferedImage} agar rendering
 * per frame tetap ringan.
 */
public final class LevelSelectPanel extends JPanel {
    private static final Font PAGE_TITLE = Theme.font(Font.BOLD, 33f);
    private static final Font PAGE_SUB = Theme.font(Font.PLAIN, 12.2f);
    private static final Font BTN_FONT = Theme.font(Font.BOLD, 12.2f);
    private static final Font ZONE_BANNER = Theme.tracked(Theme.font(Font.BOLD, 10.2f), 0.08f);
    private static final Font COMPASS_FONT = Theme.font(Font.BOLD, 10f);
    private static final Font NODE_NUM = Theme.font(Font.BOLD, 22f);
    private static final Font NODE_LABEL = Theme.font(Font.BOLD, 11.4f);
    private static final Font NODE_SUB = Theme.font(Font.PLAIN, 10f);

    private static final Color INK = new Color(40, 22, 10, 236);
    private static final Color SEPIA = new Color(96, 62, 30);
    private static final Color PARCHMENT_MUTED = new Color(224, 206, 178);
    private static final Color LOCKED_TOP = new Color(118, 112, 106);
    private static final Color LOCKED_BOTTOM = new Color(70, 65, 62);
    private static final Color LOCKED_BORDER = new Color(188, 180, 170, 110);
    private static final Color ARRIVAL_RING_COL = new Color(255, 224, 96);
    private static final BasicStroke ARRIVAL_RING_STROKE = new BasicStroke(3.4f);

    // Posisi relatif 8 node level pada area dalam perkamen (West -> East
    // bergelombang melewati 4 zona).
    private static final double[][] NODE_COORDS = {
            { 0.125, 0.64 }, // Level 1 · Padang Awal (Tanah)
            { 0.215, 0.37 }, // Level 2 · Jalan Setapak (Tanah)
            { 0.380, 0.42 }, // Level 3 · Mulut Gua (Gua Bawah Tanah)
            { 0.455, 0.69 }, // Level 4 · Lorong Gelap (Gua Bawah Tanah)
            { 0.595, 0.69 }, // Level 5 · Gerbang Kuno (Kota Bawah Tanah)
            { 0.675, 0.38 }, // Level 6 · Distrik Neon (Kota Bawah Tanah)
            { 0.805, 0.41 }, // Level 7 · Tebing Obsidian (Zona Lava)
            { 0.848, 0.69 } // Level 8 · Inti Magma (Zona Lava · Harta Karun)
    };

    private static final int CHEST_SPRITE_SIZE = 60;
    private static final int CHEST_GLOW_SIZE = 128;
    private static final int HERO_MARKER_SIZE = 58;

    private final LevelProgress progress;
    private final Consumer<LevelData> onSelectLevel;
    private final Runnable onBackToMenu;
    private final SoundEngine sound = new SoundEngine();

    private final List<LevelData> levels;
    private final Point2D.Double[] nodeCenters;
    private final double[] hoverAnim;
    private final double[] pressAnim;
    private final double[] shakeAnim;
    private final Rectangle2D.Double mapRect = new Rectangle2D.Double();
    private final Rectangle2D.Double innerRect = new Rectangle2D.Double();
    private double nodeRadius = 29;
    private double chestX, chestY;

    private final MainMenuPanel.MenuButton backBtn;
    private final MainMenuPanel.MenuButton storyBtn;
    private final MainMenuPanel.MenuButton resetBtn;
    private final List<MainMenuPanel.MenuButton> buttons;
    private MainMenuPanel.MenuButton pressedButton;
    private int hoveredNode = -1;
    private int pressedNode = -1;

    private String toast = "";
    private double toastAge = 99;
    private double arrivalPulse;

    private final Timer timer;
    private double time;
    private long lastNanos;

    // Cache latar meja kayu + perkamen + landmark 4 zona + jalur putus-putus +
    // sprite marker.
    private BufferedImage backdropCache;
    private BufferedImage chestSprite;
    private BufferedImage chestGlowSprite;
    private BufferedImage explorerMarkerSprite;
    private int cacheW = -1, cacheH = -1, cacheScaleKey = -1;
    private int cacheUnlocked = -1, cacheCompleted = -1, cacheStars = -1;

    public LevelSelectPanel(LevelProgress progress, Consumer<LevelData> onSelectLevel, Runnable onBackToMenu) {
        this(progress, onSelectLevel, onBackToMenu, null);
    }

    public LevelSelectPanel(LevelProgress progress, Consumer<LevelData> onSelectLevel,
            Runnable onBackToMenu, Runnable onReplayIntro) {
        this.progress = progress;
        this.onSelectLevel = onSelectLevel;
        this.onBackToMenu = onBackToMenu;
        this.levels = LevelRepository.all();
        this.nodeCenters = new Point2D.Double[levels.size()];
        this.hoverAnim = new double[levels.size()];
        this.pressAnim = new double[levels.size()];
        this.shakeAnim = new double[levels.size()];
        for (int i = 0; i < levels.size(); i++) {
            nodeCenters[i] = new Point2D.Double();
        }

        setOpaque(true);
        setFocusable(true);
        setBackground(new Color(28, 18, 12));
        setPreferredSize(new Dimension(1180, 820));

        List<MainMenuPanel.MenuButton> btnList = new ArrayList<>();
        backBtn = MainMenuPanel.MenuButton.stone("← Kembali", "ESC", BTN_FONT, onBackToMenu);
        btnList.add(backBtn);
        if (onReplayIntro != null) {
            storyBtn = MainMenuPanel.MenuButton.stone("Cerita", null, BTN_FONT, onReplayIntro);
            btnList.add(storyBtn);
        } else {
            storyBtn = null;
        }
        resetBtn = MainMenuPanel.MenuButton.stone("Reset", null, BTN_FONT, this::confirmReset);
        btnList.add(resetBtn);
        buttons = List.copyOf(btnList);

        installMouse();
        installKeys();

        timer = new Timer(16, e -> tick());
        timer.setCoalesce(true);
    }

    public void setActive(boolean active) {
        if (active) {
            lastNanos = 0;
            hoveredNode = -1;
            pressedNode = -1;
            pressedButton = null;
            for (int i = 0; i < levels.size(); i++) {
                hoverAnim[i] = 0;
                pressAnim[i] = 0;
            }
            for (MainMenuPanel.MenuButton b : buttons) {
                b.resetVisual();
            }
            if (!timer.isRunning())
                timer.start();
            repaint();
        } else {
            timer.stop();
        }
    }

    /**
     * Memicu riak sorotan emas singkat pada node aktif setelah transisi zoom-in
     * dari prolog.
     */
    void triggerArrivalPulse() {
        arrivalPulse = 1.0;
    }

    /**
     * Merender snapshot satu frame layar peta beserta batas perkamen untuk transisi
     * zoom-in intro.
     */
    BufferedImage captureTransitionFrame(GraphicsConfiguration gc, int w, int h,
            double scale, Rectangle2D.Double outMapRect) {
        if (w <= 0 || h <= 0)
            return null;
        int pw = Math.max(1, (int) Math.ceil(w * scale));
        int ph = Math.max(1, (int) Math.ceil(h * scale));
        BufferedImage img = Theme.compatibleImage(gc, pw, ph, Transparency.OPAQUE);
        Graphics2D g = img.createGraphics();
        Theme.fastFrame(g);
        g.scale(scale, scale);
        renderFrame(g, w, h, scale);
        g.dispose();
        if (outMapRect != null)
            outMapRect.setRect(mapRect);
        return img;
    }

    private void confirmReset() {
        int choice = JOptionPane.showConfirmDialog(
                this,
                "Kembalikan progres sehingga hanya Level 1 yang terbuka (dan cerita pembuka diputar ulang)?",
                "Reset Progres Level",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        if (choice == JOptionPane.YES_OPTION) {
            progress.reset();
            showToast("Progres direset. Hanya Level 1 yang terbuka.");
            repaint();
        }
    }

    private void showToast(String msg) {
        toast = msg;
        toastAge = 0;
    }

    private void installKeys() {
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "ls_back");
        getActionMap().put("ls_back", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (isShowing())
                    onBackToMenu.run();
            }
        });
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
                    return;
                }
                pressedNode = hitNode(e.getPoint());
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (pressedButton != null) {
                    MainMenuPanel.MenuButton b = pressedButton;
                    pressedButton = null;
                    b.pressed = false;
                    if (b.contains(e.getPoint()))
                        b.fire();
                    return;
                }
                int idx = pressedNode;
                pressedNode = -1;
                if (idx >= 0 && idx == hitNode(e.getPoint())) {
                    LevelData chosen = levels.get(idx);
                    if (progress.isUnlocked(chosen.number())) {
                        sound.playUiClick();
                        onSelectLevel.accept(chosen);
                    } else {
                        sound.playBump();
                        shakeAnim[idx] = 1.0;
                        showToast("Level " + chosen.number() + " masih terkunci. Selesaikan Level "
                                + (chosen.number() - 1) + " terlebih dahulu.");
                    }
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoveredNode = -1;
                for (MainMenuPanel.MenuButton b : buttons) {
                    b.hovered = false;
                    b.pressed = false;
                }
                setCursor(Cursor.getDefaultCursor());
            }
        };
        addMouseListener(adapter);
        addMouseMotionListener(adapter);
    }

    private MainMenuPanel.MenuButton hitButton(Point2D p) {
        for (MainMenuPanel.MenuButton b : buttons) {
            if (b.contains(p))
                return b;
        }
        return null;
    }

    private int hitNode(Point2D p) {
        double hitR = nodeRadius + 12;
        for (int i = 0; i < nodeCenters.length; i++) {
            if (nodeCenters[i].distance(p) <= hitR)
                return i;
        }
        return -1;
    }

    private void updateHover(Point2D p) {
        MainMenuPanel.MenuButton top = hitButton(p);
        for (MainMenuPanel.MenuButton b : buttons)
            b.hovered = (b == top);
        hoveredNode = top == null ? hitNode(p) : -1;
        boolean clickable = top != null || (hoveredNode >= 0 && progress.isUnlocked(levels.get(hoveredNode).number()));
        setCursor(clickable ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = lastNanos == 0 ? 1 / 60.0 : Math.min(0.05, (now - lastNanos) / 1e9);
        lastNanos = now;
        time += dt;
        toastAge += dt;
        if (arrivalPulse > 0)
            arrivalPulse = Math.max(0, arrivalPulse - dt / 1.1);
        for (MainMenuPanel.MenuButton b : buttons)
            b.update(dt);
        for (int i = 0; i < levels.size(); i++) {
            boolean unlocked = progress.isUnlocked(levels.get(i).number());
            boolean activeHover = i == hoveredNode && unlocked;
            boolean activePress = i == pressedNode && i == hoveredNode && unlocked;
            hoverAnim[i] = Theme.approach(hoverAnim[i], activeHover ? 1 : 0, 16, dt);
            pressAnim[i] = Theme.approach(pressAnim[i], activePress ? 1 : 0, 28, dt);
            shakeAnim[i] = Math.max(0, shakeAnim[i] - dt / 0.35);
        }
        repaint();
    }

    private void layoutScene(Graphics2D g, int w, int h) {
        double marginX = Theme.clamp(w * 0.032, 24, 42);
        double topY = 10;
        double headerH = 72;
        double btnH = 38;
        double btnY = topY + (headerH - btnH) * 0.5;

        double backW = Math.max(136, backBtn.preferredWidth(g));
        backBtn.bounds.setRect(marginX, btnY, backW, btnH);
        if (storyBtn != null) {
            double sw = Math.max(80, storyBtn.preferredWidth(g));
            storyBtn.bounds.setRect(backBtn.bounds.getMaxX() + 10, btnY, sw, btnH);
        }
        double resetW = Math.max(80, resetBtn.preferredWidth(g));
        resetBtn.bounds.setRect(w - marginX - resetW, btnY, resetW, btnH);

        double mapTop = topY + headerH + 8;
        double mapH = Math.max(400, h - mapTop - 22);
        mapRect.setRect(marginX, mapTop, w - marginX * 2, mapH);
        double pad = 16;
        innerRect.setRect(mapRect.x + pad, mapRect.y + pad, mapRect.width - pad * 2, mapRect.height - pad * 2);
        nodeRadius = Theme.clamp(Math.min(innerRect.width * 0.030, innerRect.height * 0.052), 25, 32);

        for (int i = 0; i < levels.size(); i++) {
            double fx, fy;
            if (levels.size() == NODE_COORDS.length) {
                fx = NODE_COORDS[i][0];
                fy = NODE_COORDS[i][1];
            } else {
                fx = 0.09 + 0.78 * (levels.size() == 1 ? 0.5 : (double) i / (levels.size() - 1));
                fy = 0.52 + 0.17 * Math.sin(i * 1.45 + 0.8);
            }
            nodeCenters[i].setLocation(innerRect.x + innerRect.width * fx, innerRect.y + innerRect.height * fy);
        }
        Point2D.Double last = nodeCenters[levels.size() - 1];
        chestX = last.x + nodeRadius + 30;
        chestY = last.y - 2;
    }

    private void ensureCaches(Graphics2D refG, int w, int h, double scale) {
        int sk = (int) Math.round(scale * 100);
        int unlocked = progress.highestUnlocked();
        int completed = progress.completedCount();
        int totalStars = progress.totalStars();
        if (backdropCache != null && w == cacheW && h == cacheH && sk == cacheScaleKey
                && unlocked == cacheUnlocked && completed == cacheCompleted && totalStars == cacheStars) {
            return;
        }
        cacheW = w;
        cacheH = h;
        cacheScaleKey = sk;
        cacheUnlocked = unlocked;
        cacheCompleted = completed;
        cacheStars = totalStars;
        layoutScene(refG, w, h);

        GraphicsConfiguration gc = refG.getDeviceConfiguration();
        backdropCache = Theme.compatibleImage(gc, (int) Math.ceil(w * scale), (int) Math.ceil(h * scale),
                Transparency.OPAQUE);
        Graphics2D g = backdropCache.createGraphics();
        Theme.quality(g);
        g.scale(scale, scale);

        paintWoodDeskBackdrop(g, w, h);
        paintStaticHeader(g, w, completed, totalStars);
        paintParchmentSheet(g);
        paintBiomeRegionsAndLandmarks(g);
        paintCompassRose(g, innerRect.x + 58, innerRect.getMaxY() - 56, Theme.clamp(innerRect.height * 0.058, 28, 36));
        paintDashedTreasureTrail(g);
        paintTreasureXMark(g, nodeCenters[levels.size() - 1].x - nodeRadius - 22, nodeCenters[levels.size() - 1].y + 4,
                21);
        paintZoneRibbons(g);
        paintCornerPins(g);
        g.dispose();

        // Cache sprite peti harta karun mini & cahaya emas di akhir peta.
        chestGlowSprite = MainMenuPanel.buildRadialGlow(gc, CHEST_GLOW_SIZE, scale,
                new Color(255, 218, 78, 165), new Color(255, 152, 32, 46));
        int cp = (int) Math.ceil(CHEST_SPRITE_SIZE * scale);
        chestSprite = Theme.compatibleImage(gc, cp, cp, Transparency.TRANSLUCENT);
        Graphics2D cg = chestSprite.createGraphics();
        Theme.quality(cg);
        cg.scale(scale, scale);
        MazeRenderer.paintTreasureChest(cg, CHEST_SPRITE_SIZE * 0.5, CHEST_SPRITE_SIZE * 0.56, CHEST_SPRITE_SIZE * 0.88,
                false);
        cg.dispose();

        // Cache avatar petualang kecil yang menandai posisi level aktif terbaru.
        LevelData frontier = LevelRepository.get(unlocked);
        LevelTheme prev = Theme.activeTheme();
        Theme.apply(frontier.theme());
        Player miniHero = new Player();
        miniHero.snapTo(new Cell(1, 1));
        if (LevelRepository.hasNext(unlocked)) {
            miniHero.bump(0, 1);
            miniHero.update(1.0);
        }
        int hp = (int) Math.ceil(HERO_MARKER_SIZE * scale);
        explorerMarkerSprite = Theme.compatibleImage(gc, hp, hp, Transparency.TRANSLUCENT);
        Graphics2D hg = explorerMarkerSprite.createGraphics();
        Theme.quality(hg);
        hg.scale(scale, scale);
        double cell = HERO_MARKER_SIZE * 0.84;
        double hx = HERO_MARKER_SIZE * 0.5 - miniHero.center().x * cell;
        double hy = HERO_MARKER_SIZE * 0.54 - miniHero.center().y * cell;
        miniHero.paint(hg, hx, hy, cell);
        hg.dispose();
        Theme.apply(prev);
    }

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
        renderFrame(g, w, h, scale);
        g.dispose();
    }

    private void renderFrame(Graphics2D g, int w, int h, double scale) {
        ensureCaches(g, w, h, scale);

        g.drawImage(backdropCache, 0, 0, w, h, null);
        for (MainMenuPanel.MenuButton b : buttons)
            b.paint(g, scale);

        // Kilau emas berdenyut + peti harta karun mini di tujuan akhir peta.
        Composite oldComp = g.getComposite();
        double chestPulse = 0.65 + 0.35 * (0.5 + 0.5 * Math.sin(time * 2.5));
        g.setComposite(Theme.alphaComposite(chestPulse));
        g.drawImage(chestGlowSprite, (int) Math.round(chestX - CHEST_GLOW_SIZE * 0.5),
                (int) Math.round(chestY - CHEST_GLOW_SIZE * 0.5), CHEST_GLOW_SIZE, CHEST_GLOW_SIZE, null);
        g.setComposite(oldComp);
        g.drawImage(chestSprite, (int) Math.round(chestX - CHEST_SPRITE_SIZE * 0.5),
                (int) Math.round(chestY - CHEST_SPRITE_SIZE * 0.52), CHEST_SPRITE_SIZE, CHEST_SPRITE_SIZE, null);

        // Gambar seluruh node level.
        for (int i = 0; i < levels.size(); i++) {
            paintLevelNode(g, i, levels.get(i));
        }

        // Karakter petualang kecil menandai level terakhir yang sedang terbuka.
        int activeIdx = progress.highestUnlocked() - 1;
        Point2D.Double ac = nodeCenters[activeIdx];
        if (arrivalPulse > 0.01) {
            double p = 1.0 - arrivalPulse;
            double rr = nodeRadius + 8 + p * 46;
            g.setColor(ARRIVAL_RING_COL);
            g.setStroke(ARRIVAL_RING_STROKE);
            g.setComposite(Theme.alphaComposite(arrivalPulse * arrivalPulse * 0.85));
            g.drawOval((int) Math.round(ac.x - rr), (int) Math.round(ac.y - rr),
                    (int) Math.round(rr * 2), (int) Math.round(rr * 2));
            g.setComposite(oldComp);
        }
        double bob = Math.sin(time * 3.5) * 3.0;
        double markerY = ac.y - nodeRadius - HERO_MARKER_SIZE * 0.38 + bob;
        if (progress.isCompleted(progress.highestUnlocked())) {
            markerY -= 12;
        }
        g.drawImage(explorerMarkerSprite, (int) Math.round(ac.x - HERO_MARKER_SIZE * 0.5),
                (int) Math.round(markerY - HERO_MARKER_SIZE * 0.5), HERO_MARKER_SIZE, HERO_MARKER_SIZE, null);

        paintToast(g, w, h);
    }

    // ================================================================== Static
    // parchment treasure map rendering
    private static void paintWoodDeskBackdrop(Graphics2D g, int w, int h) {
        g.setPaint(new GradientPaint(0, 0, new Color(46, 30, 19), 0, h, new Color(24, 15, 10)));
        g.fillRect(0, 0, w, h);
        // Papan meja kayu ek horisontal dengan variasi nada hangat.
        Random rng = new Random(73);
        int plankH = 56;
        for (int y = 0; y < h; y += plankH) {
            int shade = rng.nextInt(14) - 7;
            g.setColor(shade > 0 ? new Color(255, 222, 178, shade) : new Color(0, 0, 0, -shade * 2));
            g.fillRect(0, y, w, plankH);
            g.setColor(new Color(14, 8, 4, 145));
            g.fillRect(0, y, w, 2);
            g.setColor(new Color(255, 218, 168, 18));
            g.fillRect(0, y + 2, w, 1);
        }
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.5, h * 0.45), (float) (Math.hypot(w, h) * 0.60),
                new float[] { 0f, 0.62f, 1f },
                new Color[] { new Color(255, 198, 98, 28), new Color(0, 0, 0, 0), new Color(0, 0, 0, 165) }));
        g.fillRect(0, 0, w, h);
    }

    private void paintStaticHeader(Graphics2D g, int w, int completed, int totalStars) {
        double cy = backBtn.bounds.getCenterY();
        MainMenuPanel.paintAdventureTitle(g, "Peta Petualangan", PAGE_TITLE, w * 0.5, cy - 8, 4.4f, 3.0f);

        g.setFont(PAGE_SUB);
        String sub = completed + " / " + levels.size()
                + " level selesai  ·  Ikuti jalur peta menuju peti harta karun";
        UIButton.drawCentered(g, sub, w * 0.5, cy + 20, PARCHMENT_MUTED);

        String starText = totalStars + " / " + progress.maxStars();
        g.setFont(BTN_FONT);
        FontMetrics fm = g.getFontMetrics();
        double pillW = fm.stringWidth(starText) + 44;
        double pillH = backBtn.bounds.height;
        double pillX = resetBtn.bounds.x - 10 - pillW;
        double pillY = cy - pillH * 0.5;
        double rad = pillH * 0.44;

        g.setColor(new Color(0, 0, 0, 125));
        g.fill(new RoundRectangle2D.Double(pillX, pillY + 3.4, pillW, pillH, rad, rad));
        RoundRectangle2D pill = new RoundRectangle2D.Double(pillX, pillY, pillW, pillH, rad, rad);
        g.setPaint(new GradientPaint(0, (float) pillY, new Color(82, 58, 26),
                0, (float) (pillY + pillH), new Color(42, 28, 14)));
        g.fill(pill);
        g.setStroke(Theme.STROKE_1_5);
        g.setColor(new Color(242, 194, 78, 205));
        g.draw(pill);

        Path2D star = starShape(pillX + 19, cy, 8.0, 3.6);
        g.setPaint(new GradientPaint(0, (float) (cy - 8), new Color(255, 246, 170),
                0, (float) (cy + 8), new Color(255, 180, 36)));
        g.fill(star);
        g.setStroke(Theme.STROKE_1);
        g.setColor(new Color(110, 62, 6));
        g.draw(star);

        g.setColor(new Color(255, 244, 212));
        g.drawString(starText, (float) (pillX + 33), (float) (cy + (fm.getAscent() - fm.getDescent()) * 0.5));
    }

    private void paintParchmentSheet(Graphics2D g) {
        double rad = 20;
        // Bayangan lembut lembar peta di atas meja kayu.
        for (int i = 20; i >= 2; i -= 3) {
            double k = 1 - i / 20.0;
            g.setColor(new Color(0, 0, 0, (int) (8 + 20 * k * k)));
            g.fill(new RoundRectangle2D.Double(mapRect.x - i * 0.35, mapRect.y + i * 0.55,
                    mapRect.width + i * 0.7, mapRect.height + i * 0.45, rad + i * 0.4, rad + i * 0.4));
        }

        // Bentuk tepi kertas kuno dengan sobekan/lekukan tipis yang rapi.
        Path2D.Double sheet = buildDeckledRect(mapRect, rad);
        g.setColor(new Color(112, 76, 38));
        AffineTransform oldTx = g.getTransform();
        g.translate(0, 4);
        g.fill(sheet);
        g.setTransform(oldTx);

        g.setPaint(new RadialGradientPaint(
                new Point2D.Double(mapRect.getCenterX(), mapRect.getCenterY() * 0.96),
                (float) (Math.max(mapRect.width, mapRect.height) * 0.68),
                new float[] { 0f, 0.58f, 0.88f, 1f },
                new Color[] { new Color(245, 228, 188), new Color(230, 202, 146),
                        new Color(198, 159, 98), new Color(164, 122, 66) }));
        g.fill(sheet);

        Shape oldClip = g.getClip();
        g.clip(sheet);
        Random rng = new Random(2026);
        // Bercak usia kertas perkamen lembut (watercolor mottling).
        for (int i = 0; i < 42; i++) {
            double bx = mapRect.x + rng.nextDouble() * mapRect.width;
            double by = mapRect.y + rng.nextDouble() * mapRect.height;
            double rx = 46 + rng.nextDouble() * 120;
            double ry = 32 + rng.nextDouble() * 88;
            Color tint = rng.nextBoolean() ? new Color(148, 102, 48, 18) : new Color(255, 248, 224, 24);
            g.setColor(tint);
            g.fill(new Ellipse2D.Double(bx - rx, by - ry, rx * 2, ry * 2));
        }
        // Garis topografi & garis lintang-bujur tipis bergaya peta klasik.
        g.setStroke(Theme.STROKE_1);
        g.setColor(new Color(116, 78, 36, 28));
        for (int i = 1; i < 6; i++) {
            double y = innerRect.y + innerRect.height * i / 6.0;
            g.draw(new Line2D.Double(innerRect.x, y, innerRect.getMaxX(), y));
        }
        for (int i = 1; i < 8; i++) {
            double x = innerRect.x + innerRect.width * i / 8.0;
            g.draw(new Line2D.Double(x, innerRect.y, x, innerRect.getMaxY()));
        }
        // Kontur elevasi topografi melingkar lembut.
        double[][] contours = {
                { 0.16, 0.56, 150, 120 }, { 0.40, 0.50, 155, 130 },
                { 0.64, 0.52, 150, 125 }, { 0.85, 0.52, 145, 130 }
        };
        for (double[] ct : contours) {
            double cx = innerRect.x + innerRect.width * ct[0];
            double cy = innerRect.y + innerRect.height * ct[1];
            for (int ring = 1; ring <= 3; ring++) {
                double rx = ct[2] * ring * 0.42;
                double ry = ct[3] * ring * 0.42;
                g.setColor(new Color(108, 70, 32, 34 - ring * 7));
                g.draw(new Ellipse2D.Double(cx - rx, cy - ry, rx * 2, ry * 2));
            }
        }
        g.setClip(oldClip);

        // Kontur tepi perkamen + bingkai garis kartografi ganda.
        g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(INK);
        g.draw(sheet);

        g.setStroke(Theme.STROKE_2);
        g.setColor(new Color(98, 62, 28, 175));
        g.draw(innerRect);
        g.setStroke(Theme.STROKE_1);
        g.setColor(new Color(98, 62, 28, 110));
        g.draw(new Rectangle2D.Double(innerRect.x + 4, innerRect.y + 4, innerRect.width - 8, innerRect.height - 8));
    }

    private static Path2D.Double buildDeckledRect(Rectangle2D.Double r, double rad) {
        Path2D.Double p = new Path2D.Double();
        double x = r.x, y = r.y, w = r.width, h = r.height;
        p.moveTo(x + rad, y);
        p.lineTo(x + w * 0.27, y + 1);
        p.lineTo(x + w * 0.282, y + 6);
        p.lineTo(x + w * 0.296, y + 1);
        p.lineTo(x + w * 0.71, y);
        p.lineTo(x + w * 0.722, y + 5);
        p.lineTo(x + w * 0.734, y);
        p.lineTo(x + w - rad, y);
        p.quadTo(x + w, y, x + w, y + rad);
        p.lineTo(x + w, y + h * 0.56);
        p.lineTo(x + w - 5, y + h * 0.578);
        p.lineTo(x + w, y + h * 0.594);
        p.lineTo(x + w, y + h - rad);
        p.quadTo(x + w, y + h, x + w - rad, y + h);
        p.lineTo(x + w * 0.53, y + h);
        p.lineTo(x + w * 0.518, y + h - 6);
        p.lineTo(x + w * 0.504, y + h);
        p.lineTo(x + rad, y + h);
        p.quadTo(x, y + h, x, y + h - rad);
        p.lineTo(x, y + h * 0.36);
        p.lineTo(x + 5, y + h * 0.376);
        p.lineTo(x, y + h * 0.392);
        p.lineTo(x, y + rad);
        p.quadTo(x, y, x + rad, y);
        p.closePath();
        return p;
    }

    private void paintBiomeRegionsAndLandmarks(Graphics2D g) {
        Shape oldClip = g.getClip();
        g.clip(new Rectangle2D.Double(innerRect.x + 2, innerRect.y + 2, innerRect.width - 4, innerRect.height - 4));
        double ix = innerRect.x, iy = innerRect.y, iw = innerRect.width, ih = innerRect.height;

        // Sapuan cat air (watercolor tint) halus untuk membedakan 4 wilayah zona secara
        // organik.
        paintRegionWash(g, ix + iw * 0.155, iy + ih * 0.52, iw * 0.18, ih * 0.44, new Color(112, 174, 72, 96));
        paintRegionWash(g, ix + iw * 0.405, iy + ih * 0.54, iw * 0.17, ih * 0.44, new Color(96, 126, 158, 96));
        paintRegionWash(g, ix + iw * 0.635, iy + ih * 0.54, iw * 0.165, ih * 0.44, new Color(114, 86, 166, 98));
        paintRegionWash(g, ix + iw * 0.855, iy + ih * 0.54, iw * 0.165, ih * 0.44, new Color(212, 86, 38, 106));

        // 1. Landmark Zona Tanah: bukit rumput, pepohonan rimbun, & batu berlumut.
        paintMeadowHill(g, ix + iw * 0.08, iy + ih * 0.25, 118, 44);
        paintMeadowHill(g, ix + iw * 0.23, iy + ih * 0.85, 136, 46);
        paintMapTree(g, ix + iw * 0.065, iy + ih * 0.27, 0.92);
        paintMapTree(g, ix + iw * 0.105, iy + ih * 0.29, 0.72);
        paintMapTree(g, ix + iw * 0.055, iy + ih * 0.52, 0.82);
        paintMapTree(g, ix + iw * 0.270, iy + ih * 0.56, 0.70);
        paintMapTree(g, ix + iw * 0.245, iy + ih * 0.83, 0.90);
        paintMapTree(g, ix + iw * 0.202, iy + ih * 0.86, 0.68);
        paintMossRock(g, ix + iw * 0.145, iy + ih * 0.85, 28, 16);

        // 2. Landmark Zona Gua: pegunungan batu, mulut gua melengkung gelap, & kristal
        // biru.
        paintCaveMountain(g, ix + iw * 0.375, iy + ih * 0.29, 136, 86, true);
        paintCaveMountain(g, ix + iw * 0.325, iy + ih * 0.79, 88, 52, false);
        paintCaveMountain(g, ix + iw * 0.495, iy + ih * 0.94, 92, 46, false);
        paintCrystalSpire(g, ix + iw * 0.340, iy + ih * 0.295, 11);
        paintCrystalSpire(g, ix + iw * 0.415, iy + ih * 0.295, 9);
        paintCrystalSpire(g, ix + iw * 0.365, iy + ih * 0.82, 10);

        // 3. Landmark Zona Kota Bawah Tanah: siluet menara batu berukir, kubah gerbang,
        // & jendela neon cyan.
        paintCityRuins(g, ix + iw * 0.635, iy + ih * 0.275, 1.0);
        paintCityRuins(g, ix + iw * 0.625, iy + ih * 0.885, 0.72);

        // 4. Landmark Zona Lava: gunung berapi obsidian dengan aliran magma oranye &
        // kepulan asap.
        paintVolcano(g, ix + iw * 0.875, iy + ih * 0.295, 132, 92);
        paintObsidianSpike(g, ix + iw * 0.935, iy + ih * 0.53, 24, 34);
        paintObsidianSpike(g, ix + iw * 0.755, iy + ih * 0.84, 28, 36);
        paintObsidianSpike(g, ix + iw * 0.915, iy + ih * 0.89, 26, 32);

        g.setClip(oldClip);
    }

    private static void paintRegionWash(Graphics2D g, double cx, double cy, double rx, double ry, Color col) {
        double r = Math.max(rx, ry) * 0.92;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) r,
                new float[] { 0f, 0.48f, 1f },
                new Color[] { col, Theme.alpha(col, col.getAlpha() / 2), Theme.alpha(col, 0) }));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
    }

    private static void paintMeadowHill(Graphics2D g, double cx, double baseY, double w, double h) {
        Arc2D.Double hill = new Arc2D.Double(cx - w * 0.5, baseY - h, w, h * 2, 0, 180, Arc2D.CHORD);
        g.setPaint(new GradientPaint(0, (float) (baseY - h), new Color(132, 192, 86, 215),
                0, (float) baseY, new Color(82, 132, 50, 200)));
        g.fill(hill);
        g.setStroke(Theme.STROKE_1_25);
        g.setColor(new Color(52, 74, 30, 175));
        g.draw(new Arc2D.Double(cx - w * 0.5, baseY - h, w, h * 2, 0, 180, Arc2D.OPEN));
    }

    private static void paintMapTree(Graphics2D g, double cx, double baseY, double s) {
        g.setColor(new Color(82, 54, 26, 75));
        g.fill(new Ellipse2D.Double(cx - 13 * s, baseY - 3 * s, 26 * s, 8 * s));
        g.setColor(new Color(104, 66, 34));
        g.fill(new RoundRectangle2D.Double(cx - 4 * s, baseY - 19 * s, 8 * s, 20 * s, 3, 3));
        Ellipse2D.Double crown = new Ellipse2D.Double(cx - 16 * s, baseY - 40 * s, 32 * s, 26 * s);
        g.setPaint(new GradientPaint(0, (float) (baseY - 40 * s), new Color(128, 194, 78),
                0, (float) (baseY - 14 * s), new Color(64, 118, 42)));
        g.fill(crown);
        g.setColor(new Color(188, 234, 128, 130));
        g.fill(new Ellipse2D.Double(cx - 10 * s, baseY - 36 * s, 14 * s, 9 * s));
        g.setStroke(Theme.STROKE_1_25);
        g.setColor(new Color(42, 62, 24, 210));
        g.draw(crown);
    }

    private static void paintMossRock(Graphics2D g, double cx, double cy, double w, double h) {
        Ellipse2D.Double rock = new Ellipse2D.Double(cx - w * 0.5, cy - h * 0.5, w, h);
        g.setColor(new Color(126, 128, 120));
        g.fill(rock);
        g.setColor(new Color(112, 178, 72));
        g.fill(new Arc2D.Double(cx - w * 0.5, cy - h * 0.5, w, h, 10, 160, Arc2D.CHORD));
        g.setStroke(Theme.STROKE_1);
        g.setColor(INK);
        g.draw(rock);
    }

    private static void paintCaveMountain(Graphics2D g, double cx, double baseY, double w, double h,
            boolean withMouth) {
        Path2D.Double mt = new Path2D.Double();
        mt.moveTo(cx - w * 0.52, baseY);
        mt.lineTo(cx - w * 0.22, baseY - h * 0.78);
        mt.lineTo(cx + w * 0.02, baseY - h);
        mt.lineTo(cx + w * 0.28, baseY - h * 0.72);
        mt.lineTo(cx + w * 0.52, baseY);
        mt.closePath();
        g.setPaint(new GradientPaint(0, (float) (baseY - h), new Color(132, 146, 168),
                0, (float) baseY, new Color(68, 78, 96)));
        g.fill(mt);

        // Sisi faset bayangan kanan gunung batu.
        Path2D.Double shade = new Path2D.Double();
        shade.moveTo(cx + w * 0.02, baseY - h);
        shade.lineTo(cx + w * 0.28, baseY - h * 0.72);
        shade.lineTo(cx + w * 0.52, baseY);
        shade.lineTo(cx + w * 0.04, baseY);
        shade.closePath();
        g.setColor(new Color(28, 34, 46, 82));
        g.fill(shade);
        g.setStroke(Theme.STROKE_1_5);
        g.setColor(new Color(40, 44, 54, 215));
        g.draw(mt);

        if (withMouth) {
            double mw = w * 0.34;
            double mh = h * 0.48;
            Arc2D.Double mouth = new Arc2D.Double(cx - mw * 0.5, baseY - mh, mw, mh * 2, 0, 180, Arc2D.CHORD);
            g.setColor(new Color(24, 29, 38));
            g.fill(mouth);
            g.setStroke(Theme.STROKE_2);
            g.setColor(new Color(156, 172, 194));
            g.draw(new Arc2D.Double(cx - mw * 0.5, baseY - mh, mw, mh * 2, 0, 180, Arc2D.OPEN));
            // Stalaktit kecil di mulut gua.
            g.setColor(new Color(96, 108, 128));
            for (int i = -1; i <= 1; i++) {
                double sx = cx + i * mw * 0.20;
                Path2D.Double tooth = new Path2D.Double();
                tooth.moveTo(sx - 3, baseY - mh * 0.86);
                tooth.lineTo(sx, baseY - mh * 0.58);
                tooth.lineTo(sx + 3, baseY - mh * 0.86);
                tooth.closePath();
                g.fill(tooth);
            }
        }
    }

    private static void paintCrystalSpire(Graphics2D g, double cx, double baseY, double h) {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(cx - h * 0.45, baseY);
        p.lineTo(cx - h * 0.1, baseY - h);
        p.lineTo(cx + h * 0.45, baseY);
        p.closePath();
        g.setPaint(new GradientPaint(0, (float) (baseY - h), new Color(218, 245, 255),
                0, (float) baseY, new Color(78, 178, 248)));
        g.fill(p);
        g.setStroke(Theme.STROKE_1);
        g.setColor(new Color(34, 62, 92));
        g.draw(p);
    }

    private static void paintCityRuins(Graphics2D g, double cx, double baseY, double s) {
        double[][] towers = {
                { -48, 44, 22 }, { -24, 64, 24 }, { 0, 52, 28 }, { 26, 68, 22 }, { 46, 38, 20 }
        };
        for (double[] t : towers) {
            double tx = cx + t[0] * s - t[2] * s * 0.5;
            double th = t[1] * s;
            double tw = t[2] * s;
            RoundRectangle2D.Double b = new RoundRectangle2D.Double(tx, baseY - th, tw, th, 4, 4);
            g.setPaint(new GradientPaint(0, (float) (baseY - th), new Color(114, 88, 162),
                    0, (float) baseY, new Color(58, 42, 92)));
            g.fill(b);
            g.setStroke(Theme.STROKE_1_25);
            g.setColor(new Color(32, 20, 56, 215));
            g.draw(b);
            // Garis jendela neon cyan redup.
            g.setColor(new Color(72, 242, 255, 215));
            double wx = tx + tw * 0.5 - 1.5;
            g.fill(new Rectangle2D.Double(wx, baseY - th + 8 * s, 3, Math.max(8, th * 0.48)));
        }
        // Kubah gerbang kuil di bagian tengah.
        g.setColor(new Color(88, 66, 134));
        g.fill(new Arc2D.Double(cx - 14 * s, baseY - 64 * s, 28 * s, 24 * s, 0, 180, Arc2D.CHORD));
        g.setColor(new Color(34, 22, 60));
        g.fill(new Arc2D.Double(cx - 7 * s, baseY - 18 * s, 14 * s, 32 * s, 0, 180, Arc2D.CHORD));
    }

    private static void paintVolcano(Graphics2D g, double cx, double baseY, double w, double h) {
        // Kepulan asap ringan di atas kawah.
        g.setColor(new Color(84, 68, 66, 92));
        g.fill(new Ellipse2D.Double(cx - 26, baseY - h - 24, 34, 20));
        g.fill(new Ellipse2D.Double(cx - 4, baseY - h - 32, 38, 22));

        Path2D.Double cone = new Path2D.Double();
        cone.moveTo(cx - w * 0.52, baseY);
        cone.lineTo(cx - w * 0.18, baseY - h);
        cone.lineTo(cx + w * 0.18, baseY - h);
        cone.lineTo(cx + w * 0.52, baseY);
        cone.closePath();
        g.setPaint(new GradientPaint(0, (float) (baseY - h), new Color(82, 62, 64),
                0, (float) baseY, new Color(40, 26, 26)));
        g.fill(cone);
        g.setStroke(Theme.STROKE_1_5);
        g.setColor(INK);
        g.draw(cone);

        // Bibir kawah & aliran lava oranye-emas mengalir di lereng.
        Path2D.Double lava = new Path2D.Double();
        lava.moveTo(cx - w * 0.15, baseY - h);
        lava.lineTo(cx + w * 0.15, baseY - h);
        lava.quadTo(cx + w * 0.10, baseY - h * 0.66, cx + w * 0.18, baseY - h * 0.36);
        lava.lineTo(cx + w * 0.08, baseY - h * 0.42);
        lava.quadTo(cx + w * 0.02, baseY - h * 0.62, cx - w * 0.06, baseY - h * 0.30);
        lava.lineTo(cx - w * 0.13, baseY - h * 0.44);
        lava.closePath();
        g.setPaint(new GradientPaint(0, (float) (baseY - h), new Color(255, 228, 102),
                0, (float) (baseY - h * 0.3), new Color(242, 78, 22)));
        g.fill(lava);
    }

    private static void paintObsidianSpike(Graphics2D g, double cx, double baseY, double w, double h) {
        Path2D.Double sp = new Path2D.Double();
        sp.moveTo(cx - w * 0.5, baseY);
        sp.lineTo(cx - w * 0.08, baseY - h);
        sp.lineTo(cx + w * 0.5, baseY);
        sp.closePath();
        g.setPaint(new GradientPaint(0, (float) (baseY - h), new Color(92, 70, 74), 0, (float) baseY,
                new Color(36, 20, 22)));
        g.fill(sp);
        g.setStroke(Theme.STROKE_1_25);
        g.setColor(new Color(255, 114, 42, 145));
        g.draw(new Line2D.Double(cx - w * 0.08, baseY - h, cx + w * 0.06, baseY - h * 0.25));
        g.setColor(INK);
        g.draw(sp);
    }

    private void paintDashedTreasureTrail(Graphics2D g) {
        for (int i = 0; i < levels.size() - 1; i++) {
            Point2D.Double a = nodeCenters[i];
            Point2D.Double b = nodeCenters[i + 1];
            double dx = b.x - a.x;
            double dy = b.y - a.y;
            double bend = (i % 2 == 0) ? -28 : 28;
            CubicCurve2D.Double curve = new CubicCurve2D.Double(
                    a.x, a.y,
                    a.x + dx * 0.36 + bend * 0.35, a.y + dy * 0.12 + bend,
                    a.x + dx * 0.64 - bend * 0.35, a.y + dy * 0.88 - bend * 0.6,
                    b.x, b.y);
            boolean unlocked = progress.isUnlocked(levels.get(i + 1).number());
            if (unlocked) {
                g.setStroke(new BasicStroke(8.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
                        new float[] { 10f, 11f }, 0f));
                g.setColor(new Color(255, 240, 176, 150));
                g.draw(curve);
                g.setStroke(new BasicStroke(4.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
                        new float[] { 10f, 11f }, 0f));
                g.setColor(new Color(176, 44, 24, 232));
                g.draw(curve);
            } else {
                g.setStroke(new BasicStroke(3.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
                        new float[] { 8f, 10f }, 0f));
                g.setColor(new Color(94, 62, 32, 128));
                g.draw(curve);
            }
        }
        // Sambungan pendek menuju peti harta karun di akhir jalur.
        Point2D.Double last = nodeCenters[levels.size() - 1];
        g.setStroke(
                new BasicStroke(3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[] { 5f, 7f }, 0f));
        g.setColor(new Color(176, 44, 24, progress.isUnlocked(levels.size()) ? 230 : 120));
        g.draw(new Line2D.Double(last.x + nodeRadius * 0.7, last.y, chestX - 18, chestY + 4));
    }

    private static void paintTreasureXMark(Graphics2D g, double cx, double cy, double r) {
        g.setStroke(new BasicStroke(8.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(72, 18, 12, 115));
        g.draw(new Line2D.Double(cx - r, cy - r + 2, cx + r, cy + r + 2));
        g.draw(new Line2D.Double(cx + r, cy - r + 2, cx - r, cy + r + 2));
        g.setStroke(new BasicStroke(5.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(202, 36, 26, 232));
        g.draw(new Line2D.Double(cx - r, cy - r, cx + r, cy + r));
        g.draw(new Line2D.Double(cx + r, cy - r, cx - r, cy + r));
    }

    private void paintZoneRibbons(Graphics2D g) {
        String[] labels = { "I · TANAH", "II · GUA BAWAH TANAH", "III · KOTA NEON", "IV · ZONA LAVA" };
        double[] fracs = { 0.135, 0.385, 0.635, 0.870 };
        LevelTheme[] themes = LevelTheme.values();
        double ry = innerRect.y + 27;
        g.setFont(ZONE_BANNER);
        FontMetrics fm = g.getFontMetrics();
        for (int i = 0; i < themes.length; i++) {
            LevelTheme t = themes[i];
            double cx = innerRect.x + innerRect.width * fracs[i];
            double pw = fm.stringWidth(labels[i]) + 26;
            double ph = 24;
            double px = cx - pw * 0.5;
            double py = ry - ph * 0.5;
            g.setColor(new Color(62, 38, 16, 85));
            g.fill(new RoundRectangle2D.Double(px, py + 2.5, pw, ph, 12, 12));
            RoundRectangle2D pill = new RoundRectangle2D.Double(px, py, pw, ph, 12, 12);
            g.setPaint(new GradientPaint(0, (float) py, Theme.mix(t.bannerTop, Color.WHITE, 0.12),
                    0, (float) (py + ph), t.bannerBottom));
            g.fill(pill);
            g.setStroke(Theme.STROKE_1_25);
            g.setColor(Theme.alpha(t.accent, 210));
            g.draw(pill);
            UIButton.drawCentered(g, labels[i], cx, ry, t.text);
        }
    }

    private static void paintCompassRose(Graphics2D g, double cx, double cy, double r) {
        g.setColor(new Color(242, 224, 182, 165));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.setStroke(Theme.STROKE_1_5);
        g.setColor(SEPIA);
        g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.setStroke(Theme.STROKE_1);
        g.draw(new Ellipse2D.Double(cx - r * 0.78, cy - r * 0.78, r * 1.56, r * 1.56));
        MazeRenderer.paintSparkleStar(g, cx, cy, r * 0.78, new Color(118, 72, 30, 210));
        MazeRenderer.paintSparkleStar(g, cx, cy, r * 0.36, new Color(202, 48, 28, 220));
        g.setFont(COMPASS_FONT);
        UIButton.drawCentered(g, "U", cx, cy - r - 9, SEPIA);
        UIButton.drawCentered(g, "S", cx, cy + r + 9, SEPIA);
        UIButton.drawCentered(g, "T", cx + r + 9, cy, SEPIA);
        UIButton.drawCentered(g, "B", cx - r - 9, cy, SEPIA);
    }

    private void paintCornerPins(Graphics2D g) {
        double off = 10;
        double[][] pins = {
                { mapRect.x + off, mapRect.y + off },
                { mapRect.getMaxX() - off, mapRect.y + off },
                { mapRect.x + off, mapRect.getMaxY() - off },
                { mapRect.getMaxX() - off, mapRect.getMaxY() - off }
        };
        for (double[] p : pins) {
            g.setColor(new Color(0, 0, 0, 120));
            g.fill(new Ellipse2D.Double(p[0] - 5.5, p[1] - 4, 11, 11));
            g.setPaint(new RadialGradientPaint(new Point2D.Double(p[0] - 1.5, p[1] - 1.5), 6.5f,
                    new float[] { 0f, 1f }, new Color[] { new Color(255, 240, 166), new Color(138, 84, 18) }));
            g.fill(new Ellipse2D.Double(p[0] - 5.2, p[1] - 5.2, 10.4, 10.4));
            g.setStroke(Theme.STROKE_1);
            g.setColor(INK);
            g.draw(new Ellipse2D.Double(p[0] - 5.2, p[1] - 5.2, 10.4, 10.4));
        }
    }

    // ================================================================== Dynamic
    // level medallion nodes
    private void paintLevelNode(Graphics2D g, int idx, LevelData level) {
        LevelTheme theme = level.theme();
        boolean unlocked = progress.isUnlocked(level.number());
        boolean completed = progress.isCompleted(level.number());
        boolean current = level.number() == progress.highestUnlocked();
        boolean isFinal = !LevelRepository.hasNext(level.number());
        int stars = progress.bestStars(level.number());

        double hover = hoverAnim[idx];
        double press = pressAnim[idx];
        double wobble = shakeAnim[idx] > 0 ? Math.sin(time * 65) * 6.0 * shakeAnim[idx] : 0;
        double skirt = unlocked ? 5.5 : 3.8;
        double dy = unlocked ? (press * 4.0 - hover * 1.8) : 0;
        double cx = nodeCenters[idx].x + wobble;
        double baseY = nodeCenters[idx].y;
        double cy = baseY + dy;
        double scale = 1.0 + 0.09 * hover - 0.055 * press;
        double r = nodeRadius * scale;

        if (unlocked && (current || hover > 0.02)) {
            double pulse = current ? (0.5 + 0.5 * Math.sin(time * 3.4)) : 0.4;
            double ringR = r + 5.5 + 4.0 * pulse;
            g.setStroke(new BasicStroke(2.8f));
            g.setColor(Theme.alpha(current ? new Color(255, 232, 112) : theme.accent,
                    (int) ((current ? 215 - 85 * pulse : 185 * hover))));
            g.draw(new Ellipse2D.Double(cx - ringR, cy - ringR, ringR * 2, ringR * 2));
        }

        // Bayangan jatuh + sisi tebal koin 3D.
        g.setColor(new Color(44, 24, 10, (int) (135 - 38 * press)));
        g.fill(new Ellipse2D.Double(cx - r * 1.02, baseY - r + skirt + 4, r * 2.04, r * 2));
        Color skirtColor = unlocked ? Theme.mix(theme.accentDeep, Color.BLACK, 0.36) : new Color(42, 38, 36);
        g.setColor(skirtColor);
        g.fill(new Ellipse2D.Double(cx - r, baseY - r + skirt, r * 2, r * 2));

        Ellipse2D.Double circle = new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2);
        if (unlocked) {
            Color top = Theme.mix(theme.accent, Color.WHITE, 0.24 + 0.14 * hover);
            Color bottom = Theme.mix(theme.accentDeep, Color.BLACK, 0.08 * press);
            g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - r * 0.26, cy - r * 0.32), (float) (r * 1.48),
                    new float[] { 0f, 0.50f, 1f }, new Color[] { top, theme.accent, bottom }));
        } else {
            g.setPaint(new GradientPaint(0, (float) (cy - r), LOCKED_TOP, 0, (float) (cy + r), LOCKED_BOTTOM));
        }
        g.fill(circle);

        Shape oldClip = g.getClip();
        g.clip(circle);
        g.setPaint(new GradientPaint(0, (float) (cy - r), new Color(255, 255, 255, unlocked ? 128 : 30),
                0, (float) (cy - r * 0.04), new Color(255, 255, 255, 0)));
        g.fill(new Ellipse2D.Double(cx - r * 0.78, cy - r * 0.94, r * 1.56, r * 0.96));
        g.setClip(oldClip);

        g.setStroke(Theme.STROKE_2);
        g.setColor(
                unlocked ? (isFinal ? new Color(255, 236, 134) : Theme.alpha(theme.accentCore, 230)) : LOCKED_BORDER);
        g.draw(new Ellipse2D.Double(cx - r + 1.6, cy - r + 1.6, (r - 1.6) * 2, (r - 1.6) * 2));
        g.setStroke(new BasicStroke(2.1f));
        g.setColor(INK);
        g.draw(circle);

        if (unlocked) {
            g.setFont(NODE_NUM);
            UIButton.drawCentered(g, String.valueOf(level.number()), cx, cy + 0.8, new Color(255, 255, 255, 92));
            UIButton.drawCentered(g, String.valueOf(level.number()), cx, cy - 1, theme.textOnAccent);
        } else {
            paintPadlock(g, cx, cy);
        }

        // 3 bintang emas untuk level yang sudah diselesaikan.
        if (completed) {
            double starY = cy - r - 9;
            for (int s = 0; s < 3; s++) {
                double sx = cx + (s - 1) * 15.5;
                double sy = starY + (s == 1 ? -3 : 0);
                Path2D star = starShape(sx, sy, 6.8, 3.1);
                if (s < stars) {
                    g.setPaint(new GradientPaint(0, (float) (sy - 7), new Color(255, 246, 168),
                            0, (float) (sy + 7), new Color(248, 174, 28)));
                    g.fill(star);
                    g.setStroke(Theme.STROKE_1);
                    g.setColor(new Color(98, 52, 6));
                    g.draw(star);
                } else {
                    g.setColor(new Color(52, 34, 18, 135));
                    g.fill(star);
                    g.setStroke(Theme.STROKE_1);
                    g.setColor(new Color(242, 224, 182, 145));
                    g.draw(star);
                }
            }
        }

        // Papan label gelap kontras di atas perkamen terang.
        double labelY = baseY + nodeRadius + 18;
        String title = unlocked ? level.name() : "Level " + level.number();
        String meta = unlocked ? (level.width() + " × " + level.height()) : "Terkunci";
        g.setFont(NODE_LABEL);
        double tw = g.getFontMetrics().stringWidth(title);
        g.setFont(NODE_SUB);
        double mw = g.getFontMetrics().stringWidth(meta);
        double capW = Math.max(tw, mw) + 16;
        double capH = 27;
        RoundRectangle2D cap = new RoundRectangle2D.Double(cx - capW * 0.5, labelY - 8.5, capW, capH, 9, 9);
        g.setColor(unlocked ? new Color(36, 23, 14, 224) : new Color(66, 56, 48, 185));
        g.fill(cap);
        g.setStroke(Theme.STROKE_1_1);
        g.setColor(unlocked ? Theme.alpha(theme.accent, 195) : new Color(180, 168, 152, 110));
        g.draw(cap);

        g.setFont(NODE_LABEL);
        UIButton.drawCentered(g, title, cx, labelY, unlocked ? new Color(252, 244, 226) : new Color(214, 206, 196));
        g.setFont(NODE_SUB);
        UIButton.drawCentered(g, meta, cx, labelY + 12.2,
                unlocked ? (isFinal ? new Color(255, 226, 116) : new Color(218, 202, 174)) : new Color(172, 162, 150));
    }

    private static void paintPadlock(Graphics2D g, double cx, double cy) {
        double bw = 16;
        double bh = 13;
        double bx = cx - bw * 0.5;
        double by = cy - 1;
        g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(28, 22, 18, 185));
        g.draw(new Arc2D.Double(cx - 5, by - 7.4, 10, 14, 0, 180, Arc2D.OPEN));
        g.setColor(new Color(224, 218, 210));
        g.draw(new Arc2D.Double(cx - 5, by - 8.6, 10, 14, 0, 180, Arc2D.OPEN));

        RoundRectangle2D body = new RoundRectangle2D.Double(bx, by, bw, bh, 4, 4);
        g.setPaint(new GradientPaint(0, (float) by, new Color(222, 216, 208), 0, (float) (by + bh),
                new Color(148, 142, 134)));
        g.fill(body);
        g.setStroke(Theme.STROKE_1);
        g.setColor(INK);
        g.draw(body);
        g.fill(new Ellipse2D.Double(cx - 2, by + 3.6, 4, 4));
        g.fill(new Rectangle2D.Double(cx - 1, by + 6.4, 2, 3.6));
    }

    private void paintToast(Graphics2D g, int w, int h) {
        if (toast.isEmpty() || toastAge > 2.6)
            return;
        double alpha = toastAge < 0.18 ? toastAge / 0.18
                : (toastAge > 2.1 ? Math.max(0, 1 - (toastAge - 2.1) / 0.5) : 1);
        g.setFont(Theme.STATUS);
        FontMetrics fm = g.getFontMetrics();
        double pw = fm.stringWidth(toast) + 34;
        double ph = 34;
        double px = (w - pw) * 0.5;
        double py = h - ph - 14;
        RoundRectangle2D pill = new RoundRectangle2D.Double(px, py, pw, ph, ph, ph);
        g.setColor(new Color(34, 22, 14, (int) (242 * alpha)));
        g.fill(pill);
        g.setStroke(Theme.STROKE_1_25);
        g.setColor(new Color(242, 194, 86, (int) (175 * alpha)));
        g.draw(pill);
        UIButton.drawCentered(g, toast, w * 0.5, py + ph * 0.5, new Color(252, 242, 222, (int) (255 * alpha)));
    }

    static Path2D starShape(double cx, double cy, double outer, double inner) {
        Path2D.Double p = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double rad = (i % 2 == 0) ? outer : inner;
            double angle = -Math.PI / 2 + i * Math.PI / 5;
            double x = cx + Math.cos(angle) * rad;
            double y = cy + Math.sin(angle) * rad;
            if (i == 0)
                p.moveTo(x, y);
            else
                p.lineTo(x, y);
        }
        p.closePath();
        return p;
    }
}
