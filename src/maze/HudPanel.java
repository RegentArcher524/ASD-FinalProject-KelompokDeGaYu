package maze;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Heads-up display layer: header (title + stats), toolbar (map picker + actions), footer
 * (animated status line + keyboard legend) and the "Escaped!" overlay. It is not a Swing
 * container: {@link GamePanel} owns the single canvas and forwards layout, paint and input.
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
    }

    /** Status-line tone; maps to the dot colour. */
    public enum Tone { ACCENT, HINT, NEUTRAL }

    // ------------------------------------------------------------------ regions
    private final Rectangle2D.Double header = new Rectangle2D.Double();
    private final Rectangle2D.Double toolbar = new Rectangle2D.Double();
    private final Rectangle2D.Double board = new Rectangle2D.Double();
    private final Rectangle2D.Double footer = new Rectangle2D.Double();
    private final Rectangle2D.Double segTrack = new Rectangle2D.Double();
    private final Rectangle2D.Double card = new Rectangle2D.Double();

    // ------------------------------------------------------------------ controls
    private final Map<MazeGenerator.Preset, UIButton> segments = new LinkedHashMap<>();
    private final UIButton hintBtn, backBtn, restartBtn, shiftBtn, newMazeBtn, soundBtn;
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

    // ------------------------------------------------------------------ public state setters
    public void setActivePreset(MazeGenerator.Preset p) {
        activePreset = p;
        segments.forEach((preset, b) -> b.setActive(preset == p));
    }

    public void setMazeSize(int cols, int rows) {
        sizeLabel = cols + " × " + rows;
    }

    public void setMoves(int value) {
        if (value > moves) movesPop = 1;
        moves = value;
    }

    public void setHints(int value) {
        if (value > hints) hintsPop = 1;
        hints = value;
    }

    public void setSoundOn(boolean on) {
        soundBtn.setLabel(on ? "SFX on" : "SFX off");
        soundBtn.setIconColor(on ? Theme.ACCENT : Theme.TEXT_DIM);
    }

    public void setStatus(String text, Tone t) {
        if (text.equals(message) && t == tone) return;
        prevMessage = message;
        prevTone = tone;
        message = text;
        tone = t;
        messageAge = 0;
    }

    public void flashKey(String key) {
        UIButton b = keycaps.get(key);
        if (b != null) b.flash();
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

    public Rectangle2D boardRect() { return board; }

    /** Every clickable control, top-most first. */
    public List<UIButton> allButtons() {
        List<UIButton> list = new ArrayList<>();
        if (overlayVisible) {
            list.add(overlayNewBtn);
            list.add(playAgainBtn);
        }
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
        list.addAll(segments.values());
        list.addAll(List.of(hintBtn, backBtn, restartBtn, shiftBtn, newMazeBtn, soundBtn));
        return list;
    }

    // ------------------------------------------------------------------ update
    public void update(double dt) {
        for (UIButton b : allButtons()) b.update(dt);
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
            if (overlayAge > Theme.OVERLAY_DELAY) overlayT = Math.min(1, overlayT + dt / Theme.OVERLAY_IN);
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

        // Toolbar left: segmented map picker.
        double trackPad = 3;
        double tx = toolbar.x + 8;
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
            double bw = b.preferredWidth(g);
            rx -= bw;
            b.bounds.setRect(rx, toolbar.getCenterY() - ch / 2, bw, ch);
            rx -= 8;
        }

        // Footer right: keyboard legend.
        FontMetrics lf = g.getFontMetrics(Theme.KEY_LABEL);
        double total = 0;
        for (String[] group : keyGroups) {
            total += groupWidth(g, group, lf) + 18;
        }
        total -= 18;
        double kx = footer.getMaxX() - 16 - total;
        keysStartX = kx;
        double kh = 22;
        for (String[] group : keyGroups) {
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
        for (int i = 1; i < group.length; i++) w += keycaps.get(group[i]).preferredWidth(g) + 4;
        return w + 2 + lf.stringWidth(group[0]);
    }

    // ------------------------------------------------------------------ static chrome (cached by GamePanel)
    public void paintChrome(Graphics2D g) {
        paintPanel(g, toolbar, Theme.PANEL, 14);
        paintPanel(g, board, Theme.PANEL_INSET, 26);
        paintPanel(g, footer, Theme.PANEL, 12);
    }

    private static void paintPanel(Graphics2D g, Rectangle2D r, Color fill, int shadowSize) {
        double rad = Theme.RADIUS_PANEL;
        // Soft shadow from stacked, expanding, very transparent shapes.
        for (int i = shadowSize; i >= 1; i -= 2) {
            double k = 1 - i / (double) shadowSize;
            g.setColor(new Color(0, 0, 0, (int) (4 + 10 * k * k)));
            g.fill(new RoundRectangle2D.Double(r.getX() - i * 0.6, r.getY() - i * 0.35 + i * 0.5,
                    r.getWidth() + i * 1.2, r.getHeight() + i * 0.7, rad + i, rad + i));
        }
        RoundRectangle2D shape = new RoundRectangle2D.Double(r.getX(), r.getY(), r.getWidth(), r.getHeight(), rad, rad);
        g.setColor(fill);
        g.fill(shape);
        // Faint top sheen + hairline border.
        g.setPaint(new GradientPaint(0, (float) r.getY(), Theme.PANEL_HIGHLIGHT, 0, (float) (r.getY() + 40), new Color(255, 255, 255, 0)));
        g.fill(shape);
        g.setStroke(new BasicStroke(1f));
        g.setColor(Theme.PANEL_BORDER);
        g.draw(new RoundRectangle2D.Double(r.getX() + 0.5, r.getY() + 0.5, r.getWidth() - 1, r.getHeight() - 1, rad, rad));
    }

    // ------------------------------------------------------------------ dynamic HUD
    public void paint(Graphics2D g, double time) {
        paintHeader(g, time);
        paintToolbar(g);
        paintFooter(g);
    }

    private void paintHeader(Graphics2D g, double time) {
        // Brand mark: a tiny version of the player's light.
        double mx = header.x + 9;
        double my = header.y + 21;
        double pulse = 0.5 + 0.5 * Math.sin(time * 3.1);
        float gr = (float) (13 + 2 * pulse);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(mx, my), gr, new float[] { 0f, 1f },
                new Color[] { Theme.alpha(Theme.ACCENT, 120), Theme.alpha(Theme.ACCENT, 0) }));
        g.fill(new Ellipse2D.Double(mx - gr, my - gr, gr * 2, gr * 2));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(mx - 1.5, my - 1.5), 7f, new float[] { 0f, 0.5f, 1f },
                new Color[] { Theme.ACCENT_CORE, Theme.ACCENT, Theme.ACCENT_DEEP }));
        g.fill(new Ellipse2D.Double(mx - 5.5, my - 5.5, 11, 11));

        double tx = header.x + 28;
        g.setFont(Theme.TITLE);
        g.setColor(Theme.TEXT);
        g.drawString("Maze Escape", (float) tx, (float) (header.y + 32));
        g.setFont(Theme.SUBTITLE);
        g.setColor(Theme.TEXT_MUTED);
        g.drawString("An ancient labyrinth at night · find the gate, BFS knows the way",
                (float) tx, (float) (header.y + 52));

        // Stats: big number, small label underneath.
        double right = soundBtn.bounds.x - 26;
        right = paintStat(g, right, "Hints", hints, hintsPop, Theme.HINT);
        g.setColor(new Color(255, 255, 255, 16));
        g.setStroke(new BasicStroke(1f));
        g.draw(new Line2D.Double(right + 13, header.y + 12, right + 13, header.y + 50));
        paintStat(g, right - 4, "Moves", moves, movesPop, Theme.ACCENT);
        soundBtn.paint(g);
    }

    /** Right-aligned stat block ending at {@code right}; returns the x where it starts minus a gap. */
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
        double r = Theme.RADIUS_BUTTON + 2;
        g.setColor(new Color(0, 0, 0, 80));
        g.fill(new RoundRectangle2D.Double(segTrack.x, segTrack.y, segTrack.width, segTrack.height, r, r));
        g.setColor(new Color(255, 255, 255, 10));
        g.setStroke(new BasicStroke(1f));
        g.draw(new RoundRectangle2D.Double(segTrack.x + 0.5, segTrack.y + 0.5, segTrack.width - 1, segTrack.height - 1, r, r));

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
            g.fill(new Ellipse2D.Double(segX + segW / 2 - dotR, any.bounds.getMaxY() - 5 - dotR, dotR * 2, dotR * 2));
        }
        for (UIButton b : segments.values()) b.paint(g);

        g.setFont(Theme.META);
        g.setColor(Theme.TEXT_DIM);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(sizeLabel + " grid", (float) (segTrack.getMaxX() + 14),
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

        // Status dot cross-fades between tones.
        Color dot = Theme.mix(toneColor(prevTone), toneColor(tone), e);
        double glow = 7 + 3 * (1 - e);
        g.setColor(Theme.alpha(dot, 50));
        g.fill(new Ellipse2D.Double(dx - glow, cy - glow, glow * 2, glow * 2));
        g.setColor(dot);
        g.fill(new Ellipse2D.Double(dx - 3.5, cy - 3.5, 7, 7));

        double textX = dx + 16;
        double maxW = keysStartX - 24 - textX;
        g.setFont(Theme.STATUS);
        FontMetrics fm = g.getFontMetrics();
        double base = cy + (fm.getAscent() - fm.getDescent()) / 2.0;
        Graphics2D tg = (Graphics2D) g.create();
        tg.clip(new Rectangle2D.Double(textX, footer.y, Math.max(0, maxW), footer.height));
        if (e < 1 && !prevMessage.isEmpty()) {
            tg.setColor(Theme.alpha(Theme.TEXT_MUTED, (int) (255 * (1 - Math.min(1, e * 1.6)))));
            tg.drawString(ellipsize(prevMessage, fm, maxW), (float) textX, (float) (base - 6 * e));
        }
        tg.setColor(Theme.alpha(Theme.TEXT, (int) (255 * e)));
        tg.drawString(ellipsize(message, fm, maxW), (float) textX, (float) (base + 7 * (1 - e)));
        tg.dispose();

        // Keyboard legend.
        FontMetrics lf = g.getFontMetrics(Theme.KEY_LABEL);
        for (String[] group : keyGroups) {
            UIButton lastKey = keycaps.get(group[group.length - 1]);
            for (int i = 1; i < group.length; i++) keycaps.get(group[i]).paint(g);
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
        if (fm.stringWidth(s) <= maxW) return s;
        String dots = "…";
        int end = s.length();
        while (end > 0 && fm.stringWidth(s.substring(0, end) + dots) > maxW) end--;
        return s.substring(0, end) + dots;
    }

    // ------------------------------------------------------------------ overlay
    public void paintOverlay(Graphics2D g, double time) {
        if (overlayT <= 0) return;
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
            Path2D star = star(sx, starY, starR * (filled ? Math.max(0.0, pop) : 1), starR * 0.45 * (filled ? Math.max(0.0, pop) : 1));
            if (filled) {
                if (pop > 0) {
                    float gr = (float) (starR * 2.0);
                    cg.setPaint(new RadialGradientPaint(new Point2D.Double(sx, starY), gr, new float[] { 0f, 1f },
                            new Color[] { Theme.alpha(Theme.ACCENT, 70), Theme.alpha(Theme.ACCENT, 0) }));
                    cg.fill(new Ellipse2D.Double(sx - gr, starY - gr, gr * 2, gr * 2));
                    cg.setPaint(new GradientPaint(0, (float) (starY - starR), Theme.ACCENT_CORE, 0, (float) (starY + starR), Theme.ACCENT));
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
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.closePath();
        return p;
    }
}
