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

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.Transparency;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Heads-up display layer: header (title + stats), toolbar (map picker +
 * actions), footer
 * (animated status line + keyboard legend) and the "Escaped!" overlay. It is
 * not a Swing
 * container: {@link GamePanel} owns the single canvas and forwards layout,
 * paint and input.
 */
public final class HudPanel {

    /** Callbacks into the game. */
    public interface Actions {
        void selectPreset(MazeGenerator.Preset preset);

        void newMaze();

        void shiftExit();

        void hint();

        void backtrack();

        void restart();

        void toggleSound();

        void step(int dr, int dc);

        /** Opsional: kembali ke layar Level Select atau Main Menu. */
        default void navigateBack() {
        }
    }

    /** Status-line tone; maps to the dot colour. */
    public enum Tone {
        ACCENT, HINT, NEUTRAL
    }

    // ------------------------------------------------------------------ regions
    private final Rectangle2D.Double header = new Rectangle2D.Double();
    private final Rectangle2D.Double toolbar = new Rectangle2D.Double();
    private final Rectangle2D.Double board = new Rectangle2D.Double();
    private final Rectangle2D.Double footer = new Rectangle2D.Double();
    private final Rectangle2D.Double segTrack = new Rectangle2D.Double();
    private final Rectangle2D.Double card = new Rectangle2D.Double();

    // ------------------------------------------------------------------ controls
    private final Map<MazeGenerator.Preset, UIButton> segments = new LinkedHashMap<>();
    private final UIButton navBackBtn, hintBtn, backBtn, restartBtn, shiftBtn, newMazeBtn, soundBtn;
    private final UIButton playAgainBtn, overlayNewBtn;
    private final Map<String, UIButton> keycaps = new LinkedHashMap<>();
    private final String[][] keyGroups = {
            { "Move", "W", "A", "S", "D" },
            { "Hint", "H" },
            { "Back", "B" },
            { "Restart", "R" },
            { "New", "N" },
            { "Exit", "E" },
            { "Sound", "M" },
    };
    private double keysStartX;

    // ------------------------------------------------------------------ state
    private MazeGenerator.Preset activePreset = MazeGenerator.Preset.DEMO;
    private double segX = -1, segW;
    private String sizeLabel = "";
    private int moves, hints;
    private double movesPop, hintsPop;

    private String message = "", prevMessage = "";
    private Tone tone = Tone.ACCENT, prevTone = Tone.ACCENT;
    private double messageAge = 99;

    private boolean overlayVisible;
    private double overlayAge, overlayT;
    private int ovMoves, ovOptimal, ovHints, ovStars;
    private boolean hasNavBack;
    private boolean levelMode;
    private boolean soundOn = true;
    private String subtitleOverride;

    // Cache ikon emblem header + objek scratch agar tidak alokasi ulang setiap
    // frame.
    private static final Color TITLE_SHADOW = new Color(0, 0, 0, 120);
    private static final Color DIVIDER_LINE = new Color(255, 255, 255, 16);
    private static final int BRAND_SIZE = 34;
    private BufferedImage brandSprite;
    private int brandTheme = -1, brandScaleKey = -1;
    private final Ellipse2D.Double scratchDot = new Ellipse2D.Double();
    private final Line2D.Double scratchLine = new Line2D.Double();

    public HudPanel(Actions actions) {
        for (MazeGenerator.Preset p : MazeGenerator.Preset.values()) {
            String name = switch (p) {
                case DEMO -> "Demo";
                case COMPACT -> "Small";
                case STANDARD -> "Medium";
                case LARGE -> "Large";
            };
            segments.put(p, new UIButton(name, null, UIButton.Style.SEGMENT, () -> actions.selectPreset(p)));
        }
        navBackBtn = new UIButton("← Pilih Level", null, UIButton.Style.SECONDARY, actions::navigateBack);
        navBackBtn.setVisible(false);
        hintBtn = new UIButton("Hint", "H", UIButton.Style.SECONDARY, actions::hint);
        hintBtn.setIconColor(Theme.HINT);
        backBtn = new UIButton("Back", "B", UIButton.Style.SECONDARY, actions::backtrack);
        restartBtn = new UIButton("Restart", "R", UIButton.Style.SECONDARY, actions::restart);
        shiftBtn = new UIButton("Shift Exit", "E", UIButton.Style.SECONDARY, actions::shiftExit);
        newMazeBtn = new UIButton("New Maze", "N", UIButton.Style.PRIMARY, actions::newMaze);
        soundBtn = new UIButton("SFX on", "M", UIButton.Style.SECONDARY, actions::toggleSound);
        soundBtn.setIconColor(Theme.ACCENT);

        playAgainBtn = new UIButton("Play Again", "R", UIButton.Style.SECONDARY, actions::restart);
        overlayNewBtn = new UIButton("New Maze", "N", UIButton.Style.PRIMARY, actions::newMaze);
        playAgainBtn.setVisible(false);
        overlayNewBtn.setVisible(false);

        keycaps.put("W", new UIButton("W", null, UIButton.Style.KEYCAP, () -> actions.step(-1, 0)));
        keycaps.put("A", new UIButton("A", null, UIButton.Style.KEYCAP, () -> actions.step(0, -1)));
        keycaps.put("S", new UIButton("S", null, UIButton.Style.KEYCAP, () -> actions.step(1, 0)));
        keycaps.put("D", new UIButton("D", null, UIButton.Style.KEYCAP, () -> actions.step(0, 1)));
        keycaps.put("H", new UIButton("H", null, UIButton.Style.KEYCAP, actions::hint));
        keycaps.put("B", new UIButton("B", null, UIButton.Style.KEYCAP, actions::backtrack));
        keycaps.put("R", new UIButton("R", null, UIButton.Style.KEYCAP, actions::restart));
        keycaps.put("N", new UIButton("N", null, UIButton.Style.KEYCAP, actions::newMaze));
        keycaps.put("E", new UIButton("E", null, UIButton.Style.KEYCAP, actions::shiftExit));
        keycaps.put("M", new UIButton("M", null, UIButton.Style.KEYCAP, actions::toggleSound));
        setActivePreset(activePreset);
    }

    // ------------------------------------------------------------------ public
    // state setters
    public void setActivePreset(MazeGenerator.Preset p) {
        activePreset = p;
        segments.forEach((preset, b) -> b.setActive(preset == p));
    }

    public void setMazeSize(int cols, int rows) {
        sizeLabel = cols + " × " + rows;
    }

    public void setMoves(int value) {
        if (value > moves)
            movesPop = 1;
        moves = value;
    }

    public void setHints(int value) {
        if (value > hints)
            hintsPop = 1;
        hints = value;
    }

    public void setSoundOn(boolean on) {
        soundOn = on;
        soundBtn.setLabel(on ? "SFX on" : "SFX off");
        soundBtn.setIconColor(on ? Theme.ACCENT : Theme.TEXT_DIM);
    }

    /**
     * Menyesuaikan toolbar & subjudul saat GamePanel dijalankan dari ScreenManager.
     */
    public void configureNavigation(boolean showBack, boolean levelMode, String backLabel, String subtitle) {
        this.hasNavBack = showBack;
        this.levelMode = levelMode;
        this.subtitleOverride = subtitle;
        navBackBtn.setVisible(showBack);
        if (backLabel != null)
            navBackBtn.setLabel(backLabel);
        for (UIButton b : segments.values())
            b.setVisible(!levelMode);
        newMazeBtn.setVisible(!levelMode);
        shiftBtn.setVisible(!levelMode);
        keycaps.get("N").setVisible(!levelMode);
        keycaps.get("E").setVisible(!levelMode);
        if (!levelMode)
            segX = -1;
    }

    /**
     * Menyinkronkan warna titik indikator tombol setelah
     * {@link Theme#apply(LevelTheme)} dipanggil.
     */
    public void refreshThemeColors() {
        hintBtn.setIconColor(Theme.HINT);
        soundBtn.setIconColor(soundOn ? Theme.ACCENT : Theme.TEXT_DIM);
    }

    private boolean isKeyGroupVisible(String[] group) {
        return !levelMode || (!"New".equals(group[0]) && !"Exit".equals(group[0]));
    }

    public void setStatus(String text, Tone t) {
        if (text.equals(message) && t == tone)
            return;
        prevMessage = message;
        prevTone = tone;
        message = text;
        tone = t;
        messageAge = 0;
    }

    public void flashKey(String key) {
        UIButton b = keycaps.get(key);
        if (b != null)
            b.flash();
    }

    public void showOverlay(int movesTaken, int optimal, int hintsUsed, int stars) {
        overlayVisible = true;
        overlayAge = 0;
        ovMoves = movesTaken;
        ovOptimal = optimal;
        ovHints = hintsUsed;
        ovStars = stars;
        playAgainBtn.setVisible(true);
        overlayNewBtn.setVisible(true);
    }

    public void hideOverlay() {
        overlayVisible = false;
        playAgainBtn.setVisible(false);
        overlayNewBtn.setVisible(false);
        playAgainBtn.setFocused(false);
        overlayNewBtn.setFocused(false);
    }

    public Rectangle2D boardRect() {
        return board;
    }

    /** Every clickable control, top-most first. */
    public List<UIButton> allButtons() {
        List<UIButton> list = new ArrayList<>();
        if (overlayVisible) {
            list.add(overlayNewBtn);
            list.add(playAgainBtn);
        }
        if (hasNavBack)
            list.add(navBackBtn);
        list.addAll(segments.values());
        list.addAll(List.of(hintBtn, backBtn, restartBtn, shiftBtn, newMazeBtn, soundBtn));
        list.addAll(keycaps.values());
        return list;
    }

    /** Tab order for keyboard focus. */
    public List<UIButton> focusables() {
        List<UIButton> list = new ArrayList<>();
        if (overlayVisible && overlayT > 0.5) {
            list.add(playAgainBtn);
            list.add(overlayNewBtn);
        }
        if (navBackBtn.isVisible())
            list.add(navBackBtn);
        for (UIButton b : segments.values())
            if (b.isVisible())
                list.add(b);
        for (UIButton b : List.of(hintBtn, backBtn, restartBtn, shiftBtn, newMazeBtn, soundBtn)) {
            if (b.isVisible())
                list.add(b);
        }
        return list;
    }

    // ------------------------------------------------------------------ update
    public void update(double dt) {
        for (UIButton b : allButtons())
            b.update(dt);
        if (!overlayVisible) {
            playAgainBtn.update(dt);
            overlayNewBtn.update(dt);
        }
        movesPop = Math.max(0, movesPop - dt * 4);
        hintsPop = Math.max(0, hintsPop - dt * 4);
        messageAge += dt;

        UIButton active = segments.get(activePreset);
        if (active != null && active.bounds.width > 0) {
            if (segX < 0) {
                segX = active.bounds.x;
                segW = active.bounds.width;
            }
            segX = Theme.approach(segX, active.bounds.x, 16, dt);
            segW = Theme.approach(segW, active.bounds.width, 16, dt);
        }

        if (overlayVisible) {
            overlayAge += dt;
            if (overlayAge > Theme.OVERLAY_DELAY)
                overlayT = Math.min(1, overlayT + dt / Theme.OVERLAY_IN);
        } else {
            overlayT = Math.max(0, overlayT - dt / 0.18);
        }
    }

    // ------------------------------------------------------------------ layout
    public void layout(Graphics2D g, int w, int h) {
        double m = Theme.clamp(w * 0.026, 18, 34);
        double inner = w - m * 2;
        header.setRect(m, m - 4, inner, Theme.HEADER_H);
        toolbar.setRect(m, header.getMaxY() + 10, inner, Theme.TOOLBAR_H);
        footer.setRect(m, h - m - Theme.FOOTER_H, inner, Theme.FOOTER_H);
        double boardTop = toolbar.getMaxY() + Theme.GAP;
        board.setRect(m, boardTop, inner, Math.max(120, footer.y - Theme.GAP - boardTop));

        double ch = Theme.CONTROL_H;
        // Header: SFX toggle sits at the far right.
        double sw = soundBtn.preferredWidth(g);
        soundBtn.bounds.setRect(header.getMaxX() - sw, header.getCenterY() - ch / 2, sw, ch);

        // Toolbar left: optional back navigation + segmented map picker (hidden in
        // level mode).
        double tx = toolbar.x + 8;
        if (hasNavBack) {
            double nbw = navBackBtn.preferredWidth(g);
            navBackBtn.bounds.setRect(tx, toolbar.getCenterY() - ch / 2, nbw, ch);
            tx += nbw + 10;
        }
        double trackPad = 3;
        double segH = ch - trackPad * 2;
        double x = tx + trackPad;
        for (UIButton b : segments.values()) {
            double bw = b.preferredWidth(g);
            b.bounds.setRect(x, toolbar.getCenterY() - segH / 2, bw, segH);
            x += bw;
        }
        segTrack.setRect(tx, toolbar.getCenterY() - ch / 2, x + trackPad - tx, ch);

        // Toolbar right: secondary actions, then the primary one at the edge.
        double rx = toolbar.getMaxX() - 8;
        UIButton[] right = { newMazeBtn, shiftBtn, restartBtn, backBtn, hintBtn };
        for (UIButton b : right) {
            if (!b.isVisible())
                continue;
            double bw = b.preferredWidth(g);
            rx -= bw;
            b.bounds.setRect(rx, toolbar.getCenterY() - ch / 2, bw, ch);
            rx -= 8;
        }

        // Footer right: keyboard legend.
        FontMetrics lf = g.getFontMetrics(Theme.KEY_LABEL);
        double total = 0;
        int visibleGroups = 0;
        for (String[] group : keyGroups) {
            if (!isKeyGroupVisible(group))
                continue;
            total += groupWidth(g, group, lf) + 18;
            visibleGroups++;
        }
        if (visibleGroups > 0)
            total -= 18;
        double kx = footer.getMaxX() - 16 - total;
        keysStartX = kx;
        double kh = 22;
        for (String[] group : keyGroups) {
            if (!isKeyGroupVisible(group))
                continue;
            for (int i = 1; i < group.length; i++) {
                UIButton b = keycaps.get(group[i]);
                double bw = b.preferredWidth(g);
                b.bounds.setRect(kx, footer.getCenterY() - kh / 2 - 1, bw, kh);
                kx += bw + 4;
            }
            kx += 2 + lf.stringWidth(group[0]) + 18;
        }

        // Overlay card + its buttons.
        double cw = Math.min(400, board.width - 40);
        double cardH = Math.min(300, board.height - 30);
        card.setRect(board.getCenterX() - cw / 2, board.getCenterY() - cardH / 2, cw, cardH);
        double bh = 40;
        double bw = (cw - 48 - 10) / 2;
        playAgainBtn.bounds.setRect(card.x + 24, card.getMaxY() - 24 - bh, bw, bh);
        overlayNewBtn.bounds.setRect(card.x + 24 + bw + 10, card.getMaxY() - 24 - bh, bw, bh);
    }

    private double groupWidth(Graphics2D g, String[] group, FontMetrics lf) {
        double w = 0;
        for (int i = 1; i < group.length; i++)
            w += keycaps.get(group[i]).preferredWidth(g) + 4;
        return w + 2 + lf.stringWidth(group[0]);
    }

    // ------------------------------------------------------------------ static
    // chrome (cached by GamePanel)
    public void paintChrome(Graphics2D g) {
        paintPanel(g, toolbar, Theme.PANEL, 14, false);
        paintPanel(g, board, Theme.PANEL_INSET, 26, true);
        paintPanel(g, footer, Theme.PANEL, 12, false);
    }

    private static void paintPanel(Graphics2D g, Rectangle2D r, Color fill, int shadowSize, boolean inset) {
        double rad = Theme.RADIUS_PANEL + 2;
        for (int i = shadowSize; i >= 1; i -= 2) {
            double k = 1 - i / (double) shadowSize;
            g.setColor(new Color(0, 0, 0, (int) (4 + 12 * k * k)));
            g.fill(new RoundRectangle2D.Double(r.getX() - i * 0.6, r.getY() - i * 0.3 + i * 0.55,
                    r.getWidth() + i * 1.2, r.getHeight() + i * 0.75, rad + i, rad + i));
        }
        // Subtle 3D underside rim for raised bars.
        if (!inset) {
            g.setColor(new Color(0, 0, 0, 145));
            g.fill(new RoundRectangle2D.Double(r.getX(), r.getY() + 3.0, r.getWidth(), r.getHeight(), rad, rad));
        }
        RoundRectangle2D shape = new RoundRectangle2D.Double(r.getX(), r.getY(), r.getWidth(), r.getHeight(), rad, rad);
        Color topFill = inset ? Theme.mix(fill, Color.BLACK, 0.22) : Theme.mix(fill, Color.WHITE, 0.05);
        Color botFill = inset ? fill : Theme.mix(fill, Color.BLACK, 0.16);
        g.setPaint(new GradientPaint(0, (float) r.getY(), topFill, 0, (float) r.getMaxY(), botFill));
        g.fill(shape);

        if (inset) {
            // Soft sunken top lip shading inside the board frame.
            g.setPaint(new GradientPaint(0, (float) r.getY(), new Color(0, 0, 0, 75),
                    0, (float) (r.getY() + 28), new Color(0, 0, 0, 0)));
            g.fill(shape);
        } else {
            g.setPaint(new GradientPaint(0, (float) r.getY(), new Color(255, 255, 255, 18),
                    0, (float) (r.getY() + 26), new Color(255, 255, 255, 0)));
            g.fill(shape);
        }
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(new Color(0, 0, 0, 140));
        g.draw(new RoundRectangle2D.Double(r.getX() + 0.4, r.getY() + 0.4, r.getWidth() - 0.8, r.getHeight() - 0.8, rad,
                rad));
        g.setStroke(new BasicStroke(1.0f));
        g.setColor(Theme.mix(Theme.PANEL_BORDER, Theme.alpha(Theme.ACCENT, 65), inset ? 0.22 : 0.30));
        g.draw(new RoundRectangle2D.Double(r.getX() + 1.4, r.getY() + 1.4, r.getWidth() - 2.8, r.getHeight() - 2.8,
                rad - 1, rad - 1));
    }

    // ------------------------------------------------------------------ dynamic
    // HUD
    public void paint(Graphics2D g, double time) {
        paintHeader(g, time);
        paintToolbar(g);
        paintFooter(g);
    }

    private void paintHeader(Graphics2D g, double time) {
        double mx = header.x + 9;
        double my = header.y + 21;
        double scale = Math.max(1.0, g.getTransform().getScaleX());
        int sk = (int) Math.round(scale * 100);
        if (brandSprite == null || brandTheme != Theme.themeVersion() || brandScaleKey != sk) {
            brandTheme = Theme.themeVersion();
            brandScaleKey = sk;
            brandSprite = Theme.compatibleImage(g.getDeviceConfiguration(),
                    (int) Math.ceil(BRAND_SIZE * scale), (int) Math.ceil(BRAND_SIZE * scale), Transparency.TRANSLUCENT);
            Graphics2D bg = brandSprite.createGraphics();
            Theme.quality(bg);
            bg.scale(scale, scale);
            double c = BRAND_SIZE * 0.5;
            bg.setPaint(new RadialGradientPaint(new Point2D.Double(c, c), 15f, new float[] { 0f, 1f },
                    new Color[] { Theme.alpha(Theme.ACCENT, 125), Theme.alpha(Theme.ACCENT, 0) }));
            bg.fill(new Ellipse2D.Double(c - 15, c - 15, 30, 30));
            bg.setPaint(new RadialGradientPaint(new Point2D.Double(c - 1.5, c - 1.5), 7f, new float[] { 0f, 0.5f, 1f },
                    new Color[] { Theme.ACCENT_CORE, Theme.ACCENT, Theme.ACCENT_DEEP }));
            bg.fill(new Ellipse2D.Double(c - 5.5, c - 5.5, 11, 11));
            bg.dispose();
        }
        g.drawImage(brandSprite, (int) Math.round(mx - BRAND_SIZE * 0.5), (int) Math.round(my - BRAND_SIZE * 0.5),
                BRAND_SIZE, BRAND_SIZE, null);

        double tx = header.x + 28;
        g.setFont(Theme.TITLE);
        g.setColor(TITLE_SHADOW);
        g.drawString("Maze Escape", (float) tx, (float) (header.y + 34));
        g.setColor(Theme.TEXT);
        g.drawString("Maze Escape", (float) tx, (float) (header.y + 32));
        g.setFont(Theme.SUBTITLE);
        g.setColor(Theme.TEXT_MUTED);
        String subtitle = subtitleOverride != null
                ? subtitleOverride
                : "An ancient labyrinth at night · find the gate, BFS knows the way";
        g.drawString(subtitle, (float) tx, (float) (header.y + 52));

        // Stats: big number, small label underneath.
        double right = soundBtn.bounds.x - 26;
        right = paintStat(g, right, "Hints", hints, hintsPop, Theme.HINT);
        g.setColor(DIVIDER_LINE);
        g.setStroke(Theme.STROKE_1);
        scratchLine.setLine(right + 13, header.y + 12, right + 13, header.y + 50);
        g.draw(scratchLine);
        paintStat(g, right - 4, "Moves", moves, movesPop, Theme.ACCENT);
        soundBtn.paint(g);
    }

    /**
     * Right-aligned stat block ending at {@code right}; returns the x where it
     * starts minus a gap.
     */
    private double paintStat(Graphics2D g, double right, String label, int value, double pop, Color popColor) {
        String num = String.valueOf(value);
        FontMetrics nf = g.getFontMetrics(Theme.STAT_NUMBER);
        FontMetrics lf = g.getFontMetrics(Theme.STAT_LABEL);
        double w = Math.max(Math.max(nf.stringWidth(num), lf.stringWidth(label)), 44);
        double x = right - w;
        double baseline = header.y + 30;

        AffineTransform old = g.getTransform();
        double s = 1 + 0.16 * Theme.easeOutCubic(pop);
        double ax = x + w;
        double ay = baseline - nf.getAscent() / 2.0;
        g.translate(ax, ay);
        g.scale(s, s);
        g.translate(-ax, -ay);
        g.setFont(Theme.STAT_NUMBER);
        g.setColor(Theme.mix(Theme.TEXT, popColor, pop * 0.85));
        g.drawString(num, (float) (x + w - nf.stringWidth(num)), (float) baseline);
        g.setTransform(old);

        g.setFont(Theme.STAT_LABEL);
        g.setColor(Theme.TEXT_MUTED);
        g.drawString(label, (float) (x + w - lf.stringWidth(label)), (float) (header.y + 48));
        return x - 26;
    }

    private void paintToolbar(Graphics2D g) {
        navBackBtn.paint(g);
        if (!levelMode) {
            double r = Theme.RADIUS_BUTTON + 2;
            g.setColor(new Color(0, 0, 0, 80));
            g.fill(new RoundRectangle2D.Double(segTrack.x, segTrack.y, segTrack.width, segTrack.height, r, r));
            g.setColor(new Color(255, 255, 255, 10));
            g.setStroke(new BasicStroke(1f));
            g.draw(new RoundRectangle2D.Double(segTrack.x + 0.5, segTrack.y + 0.5, segTrack.width - 1,
                    segTrack.height - 1, r, r));

            // Sliding "active" pill.
            UIButton any = segments.values().iterator().next();
            if (segX >= 0) {
                RoundRectangle2D pill = new RoundRectangle2D.Double(segX, any.bounds.y, segW, any.bounds.height,
                        Theme.RADIUS_BUTTON, Theme.RADIUS_BUTTON);
                g.setColor(new Color(0, 0, 0, 70));
                g.fill(new RoundRectangle2D.Double(segX, any.bounds.y + 1.5, segW, any.bounds.height,
                        Theme.RADIUS_BUTTON, Theme.RADIUS_BUTTON));
                g.setPaint(new GradientPaint(0, (float) any.bounds.y, new Color(64, 76, 98),
                        0, (float) any.bounds.getMaxY(), new Color(44, 54, 72)));
                g.fill(pill);
                g.setColor(new Color(255, 255, 255, 26));
                g.draw(pill);
                double dotR = 2;
                g.setColor(Theme.ACCENT);
                g.fill(new Ellipse2D.Double(segX + segW / 2 - dotR, any.bounds.getMaxY() - 5 - dotR, dotR * 2,
                        dotR * 2));
            }
            for (UIButton b : segments.values())
                b.paint(g);
        }

        double metaAnchor = levelMode ? (hasNavBack ? navBackBtn.bounds.getMaxX() : toolbar.x + 8) : segTrack.getMaxX();
        g.setFont(Theme.META);
        g.setColor(Theme.TEXT_DIM);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(sizeLabel + " grid", (float) (metaAnchor + 14),
                (float) (toolbar.getCenterY() + (fm.getAscent() - fm.getDescent()) / 2.0));

        hintBtn.paint(g);
        backBtn.paint(g);
        restartBtn.paint(g);
        shiftBtn.paint(g);
        newMazeBtn.paint(g);
    }

    private void paintFooter(Graphics2D g) {
        double cy = footer.getCenterY();
        double dx = footer.x + 20;
        double e = Theme.easeOutCubic(messageAge / Theme.STATUS_FADE);

        // Status dot cross-fades between tones (tanpa alokasi Color saat sudah diam).
        Color dot = e >= 1 ? toneColor(tone) : Theme.mix(toneColor(prevTone), toneColor(tone), e);
        double glow = 7 + 3 * (1 - e);
        java.awt.Composite oldComp = g.getComposite();
        g.setColor(dot);
        g.setComposite(Theme.alphaComposite(0.20));
        scratchDot.setFrame(dx - glow, cy - glow, glow * 2, glow * 2);
        g.fill(scratchDot);
        g.setComposite(oldComp);
        scratchDot.setFrame(dx - 3.5, cy - 3.5, 7, 7);
        g.fill(scratchDot);

        double textX = dx + 16;
        double maxW = keysStartX - 24 - textX;
        g.setFont(Theme.STATUS);
        FontMetrics fm = g.getFontMetrics();
        double base = cy + (fm.getAscent() - fm.getDescent()) / 2.0;
        Shape oldClip = g.getClip();
        g.clipRect((int) Math.floor(textX), (int) Math.floor(footer.y), Math.max(0, (int) Math.ceil(maxW)),
                (int) Math.ceil(footer.height));
        if (e < 1 && !prevMessage.isEmpty()) {
            g.setColor(Theme.TEXT_MUTED);
            g.setComposite(Theme.alphaComposite(1 - Math.min(1, e * 1.6)));
            g.drawString(ellipsize(prevMessage, fm, maxW), (float) textX, (float) (base - 6 * e));
            g.setColor(Theme.TEXT);
            g.setComposite(Theme.alphaComposite(e));
            g.drawString(ellipsize(message, fm, maxW), (float) textX, (float) (base + 7 * (1 - e)));
            g.setComposite(oldComp);
        } else {
            g.setColor(Theme.TEXT);
            g.drawString(ellipsize(message, fm, maxW), (float) textX, (float) base);
        }
        g.setClip(oldClip);

        // Keyboard legend.
        FontMetrics lf = g.getFontMetrics(Theme.KEY_LABEL);
        for (String[] group : keyGroups) {
            if (!isKeyGroupVisible(group))
                continue;
            UIButton lastKey = keycaps.get(group[group.length - 1]);
            for (int i = 1; i < group.length; i++)
                keycaps.get(group[i]).paint(g);
            g.setFont(Theme.KEY_LABEL);
            g.setColor(Theme.TEXT_DIM);
            g.drawString(group[0], (float) (lastKey.bounds.getMaxX() + 6),
                    (float) (cy + (lf.getAscent() - lf.getDescent()) / 2.0));
        }
    }

    private static Color toneColor(Tone t) {
        return switch (t) {
            case ACCENT -> Theme.ACCENT;
            case HINT -> Theme.HINT;
            case NEUTRAL -> Theme.TEXT_MUTED;
        };
    }

    private static String ellipsize(String s, FontMetrics fm, double maxW) {
        if (fm.stringWidth(s) <= maxW)
            return s;
        String dots = "…";
        int end = s.length();
        while (end > 0 && fm.stringWidth(s.substring(0, end) + dots) > maxW)
            end--;
        return s.substring(0, end) + dots;
    }

    // ------------------------------------------------------------------ overlay
    public void paintOverlay(Graphics2D g, double time) {
        if (overlayT <= 0)
            return;
        double p = Theme.easeOutCubic(overlayT);
        double rad = Theme.RADIUS_PANEL;

        g.setColor(Theme.alpha(Theme.SCRIM, (int) (175 * p)));
        g.fill(new RoundRectangle2D.Double(board.x, board.y, board.width, board.height, rad, rad));

        Graphics2D cg = (Graphics2D) g.create();
        cg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) p));
        double s = 0.94 + 0.06 * Theme.easeOutBack(overlayT);
        cg.translate(card.getCenterX(), card.getCenterY());
        cg.scale(s, s);
        cg.translate(-card.getCenterX(), -card.getCenterY());

        for (int i = 24; i >= 2; i -= 2) {
            double k = 1 - i / 24.0;
            cg.setColor(new Color(0, 0, 0, (int) (5 + 16 * k * k)));
            cg.fill(new RoundRectangle2D.Double(card.x - i * 0.7, card.y - i * 0.3 + i * 0.6,
                    card.width + i * 1.4, card.height + i * 0.8, 22 + i, 22 + i));
        }
        RoundRectangle2D shape = new RoundRectangle2D.Double(card.x, card.y, card.width, card.height, 22, 22);
        cg.setColor(new Color(19, 25, 37, 250));
        cg.fill(shape);
        cg.setPaint(new GradientPaint(0, (float) card.y, Theme.alpha(Theme.ACCENT, 22), 0, (float) (card.y + 110),
                Theme.alpha(Theme.ACCENT, 0)));
        cg.fill(shape);
        cg.setColor(new Color(255, 255, 255, 18));
        cg.setStroke(new BasicStroke(1f));
        cg.draw(shape);

        double cx = card.getCenterX();
        cg.setFont(Theme.META);
        UIButton.drawCentered(cg, "You found the gate", cx, card.y + 30, Theme.TEXT_MUTED);
        cg.setFont(Theme.OVERLAY_TITLE);
        UIButton.drawCentered(cg, "Escaped!", cx, card.y + 66, Theme.TEXT);

        // Rating stars pop in one after another.
        double starY = card.y + 112;
        double starR = 15;
        double gap = 42;
        for (int i = 0; i < 3; i++) {
            double sx = cx + (i - 1) * gap;
            double local = (overlayAge - Theme.OVERLAY_DELAY - 0.18 - i * 0.14) / 0.35;
            double pop = local <= 0 ? 0 : Theme.easeOutBack(local);
            boolean filled = i < ovStars;
            Path2D star = star(sx, starY, starR * (filled ? Math.max(0.0, pop) : 1),
                    starR * 0.45 * (filled ? Math.max(0.0, pop) : 1));
            if (filled) {
                if (pop > 0) {
                    float gr = (float) (starR * 2.0);
                    cg.setPaint(new RadialGradientPaint(new Point2D.Double(sx, starY), gr, new float[] { 0f, 1f },
                            new Color[] { Theme.alpha(Theme.ACCENT, 70), Theme.alpha(Theme.ACCENT, 0) }));
                    cg.fill(new Ellipse2D.Double(sx - gr, starY - gr, gr * 2, gr * 2));
                    cg.setPaint(new GradientPaint(0, (float) (starY - starR), Theme.ACCENT_CORE, 0,
                            (float) (starY + starR), Theme.ACCENT));
                    cg.fill(star);
                }
            } else {
                cg.setColor(new Color(255, 255, 255, 14));
                cg.fill(star);
                cg.setColor(new Color(255, 255, 255, 30));
                cg.draw(star);
            }
        }

        // Your moves vs BFS shortest.
        double colY = card.y + 168;
        double colW = card.width / 4;
        cg.setFont(Theme.OVERLAY_NUMBER);
        UIButton.drawCentered(cg, String.valueOf(ovMoves), cx - colW, colY, Theme.TEXT);
        UIButton.drawCentered(cg, ovOptimal >= 0 ? String.valueOf(ovOptimal) : "–", cx + colW, colY, Theme.TEXT);
        cg.setFont(Theme.STAT_LABEL);
        UIButton.drawCentered(cg, "Your moves", cx - colW, colY + 24, Theme.TEXT_MUTED);
        UIButton.drawCentered(cg, "Shortest (BFS)", cx + colW, colY + 24, Theme.TEXT_MUTED);
        cg.setColor(new Color(255, 255, 255, 16));
        cg.draw(new Line2D.Double(cx, colY - 16, cx, colY + 28));

        cg.setFont(Theme.META);
        String hintLine = ovHints == 0 ? "No hints used" : ovHints + (ovHints == 1 ? " hint used" : " hints used");
        UIButton.drawCentered(cg, hintLine, cx, colY + 50, Theme.TEXT_DIM);

        playAgainBtn.paint(cg);
        overlayNewBtn.paint(cg);
        cg.dispose();
    }

    private static Path2D star(double cx, double cy, double outer, double inner) {
        Path2D.Double p = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double r = (i % 2 == 0) ? outer : inner;
            double a = -Math.PI / 2 + i * Math.PI / 5;
            double x = cx + Math.cos(a) * r;
            double y = cy + Math.sin(a) * r;
            if (i == 0)
                p.moveTo(x, y);
            else
                p.lineTo(x, y);
        }
        p.closePath();
        return p;
    }
}
