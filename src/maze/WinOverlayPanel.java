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
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.Timer;

/**
 * Pop-up / overlay kemenangan (state {@link GameScreen#WIN}) yang tampil di
 * atas {@link GamePanel}
 * saat pemain mencapai finish. Menyediakan tombol "Next Level", "Replay", dan
 * "Pilih Level".
 */
public final class WinOverlayPanel extends JPanel {
    private static final Font UNLOCK_BADGE = Theme.tracked(Theme.font(Font.BOLD, 10.5f), 0.05f);
    private static final double SHOW_DELAY = 0.62;
    private static final double FADE_IN = 0.36;

    private final UIButton levelSelectBtn;
    private final UIButton replayBtn;
    private final UIButton nextLevelBtn;
    private final List<UIButton> buttons;
    private UIButton pressedButton;

    private final Rectangle2D.Double card = new Rectangle2D.Double();

    private LevelData level;
    private int moves, optimal, hints, stars;
    private boolean hasNext;
    private boolean unlockedNext;

    private double age;
    private double progressT;
    private long lastNanos;
    private final Timer timer;

    public WinOverlayPanel(Runnable onNextLevel, Runnable onReplay, Runnable onLevelSelect) {
        setOpaque(false);
        setVisible(false);

        levelSelectBtn = new UIButton("Pilih Level", null, UIButton.Style.SECONDARY, onLevelSelect);
        replayBtn = new UIButton("Replay", null, UIButton.Style.SECONDARY, onReplay);
        nextLevelBtn = new UIButton("Next Level", null, UIButton.Style.PRIMARY, () -> {
            if (hasNext)
                onNextLevel.run();
        });
        buttons = List.of(levelSelectBtn, replayBtn, nextLevelBtn);

        installMouse();
        installKeys(onNextLevel, onReplay, onLevelSelect);

        timer = new Timer(16, e -> tick());
        timer.setCoalesce(true);
    }

    public void showWin(LevelData level, int moves, int optimal, int hints, int stars,
            boolean hasNext, boolean unlockedNext) {
        this.level = level;
        this.moves = moves;
        this.optimal = optimal;
        this.hints = hints;
        this.stars = stars;
        this.hasNext = hasNext;
        this.unlockedNext = unlockedNext;
        this.age = 0;
        this.progressT = 0;
        this.lastNanos = 0;
        this.pressedButton = null;
        for (UIButton b : buttons) {
            b.setHovered(false);
            b.setPressed(false);
        }
        nextLevelBtn.setVisible(hasNext);
        setVisible(true);
        if (!timer.isRunning())
            timer.start();
        repaint();
    }

    public void hideWin() {
        setVisible(false);
        timer.stop();
        progressT = 0;
        pressedButton = null;
        setCursor(Cursor.getDefaultCursor());
    }

    private void installKeys(Runnable onNextLevel, Runnable onReplay, Runnable onLevelSelect) {
        bind("ENTER", () -> {
            if (hasNext)
                onNextLevel.run();
            else
                onReplay.run();
        });
        bind("R", onReplay);
        bind("ESCAPE", onLevelSelect);
    }

    private void bind(String key, Runnable action) {
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), "win_" + key);
        getActionMap().put("win_" + key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (isShowing() && progressT > 0.35)
                    action.run();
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
                    pressedButton.setPressed(pressedButton.contains(e.getPoint()));
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (progressT < 0.25)
                    return;
                UIButton b = hit(e.getPoint());
                if (b != null) {
                    pressedButton = b;
                    b.setPressed(true);
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                UIButton b = pressedButton;
                pressedButton = null;
                if (b != null) {
                    b.setPressed(false);
                    if (b.contains(e.getPoint()))
                        b.fire();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                for (UIButton b : buttons)
                    b.setHovered(false);
                setCursor(Cursor.getDefaultCursor());
            }
        };
        addMouseListener(adapter);
        addMouseMotionListener(adapter);
    }

    private UIButton hit(Point2D p) {
        for (UIButton b : buttons) {
            if (b.contains(p))
                return b;
        }
        return null;
    }

    private void updateHover(Point2D p) {
        UIButton top = progressT >= 0.25 ? hit(p) : null;
        for (UIButton b : buttons)
            b.setHovered(b == top);
        setCursor(top != null ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = lastNanos == 0 ? 1 / 60.0 : Math.min(0.05, (now - lastNanos) / 1e9);
        lastNanos = now;
        age += dt;
        if (age > SHOW_DELAY) {
            progressT = Math.min(1.0, progressT + dt / FADE_IN);
        }
        for (UIButton b : buttons)
            b.update(dt);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (level == null || progressT <= 0)
            return;
        Graphics2D g = (Graphics2D) g0.create();
        Theme.quality(g);
        int w = getWidth();
        int h = getHeight();
        double p = Theme.easeOutCubic(progressT);

        // Layar redup di belakang pop-up.
        g.setColor(Theme.alpha(Theme.SCRIM, (int) (178 * p)));
        g.fillRect(0, 0, w, h);

        double cw = Math.min(480, w - 56);
        double ch = unlockedNext ? 356 : 330;
        card.setRect((w - cw) / 2.0, (h - ch) / 2.0, cw, ch);

        double pad = 24;
        double gap = 10;
        double bh = 42;
        double by = card.getMaxY() - pad - bh;
        double bw = (cw - pad * 2 - gap * 2) / 3.0;
        levelSelectBtn.bounds.setRect(card.x + pad, by, bw, bh);
        replayBtn.bounds.setRect(card.x + pad + bw + gap, by, bw, bh);
        nextLevelBtn.bounds.setRect(card.x + pad + (bw + gap) * 2, by, bw, bh);

        Graphics2D cg = (Graphics2D) g.create();
        cg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) p));
        double s = 0.93 + 0.07 * Theme.easeOutBack(progressT);
        cg.translate(card.getCenterX(), card.getCenterY());
        cg.scale(s, s);
        cg.translate(-card.getCenterX(), -card.getCenterY());

        // Bayangan lembut + bibir 3D bawah kartu pop-up.
        double rad = 26;
        for (int i = 26; i >= 2; i -= 2) {
            double k = 1 - i / 26.0;
            cg.setColor(new Color(0, 0, 0, (int) (5 + 17 * k * k)));
            cg.fill(new RoundRectangle2D.Double(card.x - i * 0.7, card.y - i * 0.25 + i * 0.62,
                    card.width + i * 1.4, card.height + i * 0.85, rad + i, rad + i));
        }
        cg.setColor(Theme.mix(Theme.BG_EDGE, Color.BLACK, 0.5));
        cg.fill(new RoundRectangle2D.Double(card.x, card.y + 6, card.width, card.height, rad, rad));

        RoundRectangle2D shape = new RoundRectangle2D.Double(card.x, card.y, card.width, card.height, rad, rad);
        cg.setPaint(new GradientPaint(0, (float) card.y, Theme.alpha(Theme.BG_CENTER, 250),
                0, (float) card.getMaxY(), Theme.alpha(Theme.BG_EDGE, 252)));
        cg.fill(shape);

        Shape oldClip = cg.getClip();
        cg.clip(shape);
        cg.setPaint(
                new RadialGradientPaint(new Point2D.Double(card.getCenterX(), card.y + 44), (float) (card.width * 0.62),
                        new float[] { 0f, 1f },
                        new Color[] { Theme.alpha(Theme.ACCENT, 52), Theme.alpha(Theme.ACCENT, 0) }));
        cg.fill(shape);
        cg.setPaint(new GradientPaint(0, (float) card.y, new Color(255, 255, 255, 26),
                0, (float) (card.y + 78), new Color(255, 255, 255, 0)));
        cg.fill(new RoundRectangle2D.Double(card.x + 6, card.y + 2, card.width - 12, 76, rad, rad));
        cg.setClip(oldClip);

        cg.setStroke(new BasicStroke(1.6f));
        cg.setColor(new Color(0, 0, 0, 175));
        cg.draw(shape);
        cg.setStroke(new BasicStroke(1.3f));
        cg.setColor(Theme.alpha(Theme.ACCENT, 130));
        cg.draw(new RoundRectangle2D.Double(card.x + 1.5, card.y + 1.5, card.width - 3, card.height - 3, rad - 1.5,
                rad - 1.5));

        double cx = card.getCenterX();
        cg.setFont(Theme.META);
        UIButton.drawCentered(cg, level.subtitle(), cx, card.y + 32, Theme.TEXT_MUTED);

        cg.setFont(Theme.font(Font.BOLD, 34f));
        String heading = hasNext ? "Level " + level.number() + " Selesai!" : "Semua Level Tamat!";
        UIButton.drawCentered(cg, heading, cx, card.y + 74, new Color(0, 0, 0, 145));
        UIButton.drawCentered(cg, heading, cx, card.y + 72, Theme.TEXT);

        double starY = card.y + 118;
        if (unlockedNext) {
            String note = "Level " + (level.number() + 1) + " Terbuka!";
            cg.setFont(UNLOCK_BADGE);
            FontMetrics fm = cg.getFontMetrics();
            double pw = fm.stringWidth(note) + 24;
            double ph = 22;
            RoundRectangle2D badge = new RoundRectangle2D.Double(cx - pw / 2.0, card.y + 96, pw, ph, ph, ph);
            cg.setColor(Theme.alpha(Theme.ACCENT, 30));
            cg.fill(badge);
            cg.setStroke(new BasicStroke(1f));
            cg.setColor(Theme.alpha(Theme.ACCENT, 130));
            cg.draw(badge);
            UIButton.drawCentered(cg, note, cx, card.y + 96 + ph / 2.0, Theme.ACCENT_CORE);
            starY = card.y + 144;
        }

        // Animasi bintang hasil level.
        double starR = 16;
        double starGap = 44;
        for (int i = 0; i < 3; i++) {
            double sx = cx + (i - 1) * starGap;
            double local = (age - SHOW_DELAY - 0.16 - i * 0.13) / 0.34;
            double pop = local <= 0 ? 0 : Theme.easeOutBack(local);
            boolean filled = i < stars;
            double factor = filled ? Math.max(0.0, pop) : 1.0;
            Path2D star = LevelSelectPanel.starShape(sx, starY, starR * factor, starR * 0.45 * factor);
            if (filled && pop > 0) {
                float gr = (float) (starR * 2.15);
                cg.setPaint(new RadialGradientPaint(new Point2D.Double(sx, starY), gr, new float[] { 0f, 1f },
                        new Color[] { new Color(255, 214, 88, 96), new Color(255, 214, 88, 0) }));
                cg.fill(new Ellipse2D.Double(sx - gr, starY - gr, gr * 2, gr * 2));
                cg.setPaint(new GradientPaint(0, (float) (starY - starR), new Color(255, 247, 174),
                        0, (float) (starY + starR), new Color(255, 178, 34)));
                cg.fill(star);
                cg.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                cg.setColor(new Color(120, 66, 8, 210));
                cg.draw(star);
            } else if (!filled) {
                cg.setColor(new Color(0, 0, 0, 95));
                cg.fill(star);
                cg.setStroke(new BasicStroke(1.0f));
                cg.setColor(new Color(255, 255, 255, 38));
                cg.draw(star);
            }
        }

        // Kotak inset gelap membulat untuk statistik langkah vs rute terpendek BFS.
        double colY = starY + 56;
        RoundRectangle2D statBox = new RoundRectangle2D.Double(card.x + pad, colY - 26, card.width - pad * 2, 66, 14,
                14);
        cg.setColor(new Color(0, 0, 0, 92));
        cg.fill(statBox);
        cg.setStroke(new BasicStroke(1f));
        cg.setColor(Theme.alpha(Theme.ACCENT, 42));
        cg.draw(statBox);

        double colW = card.width / 4.3;
        cg.setFont(Theme.OVERLAY_NUMBER);
        UIButton.drawCentered(cg, String.valueOf(moves), cx - colW, colY, Theme.TEXT);
        UIButton.drawCentered(cg, optimal >= 0 ? String.valueOf(optimal) : "–", cx + colW, colY, Theme.TEXT);
        cg.setFont(Theme.STAT_LABEL);
        UIButton.drawCentered(cg, "Langkahmu", cx - colW, colY + 24, Theme.TEXT_MUTED);
        UIButton.drawCentered(cg, "Terpendek (BFS)", cx + colW, colY + 24, Theme.TEXT_MUTED);
        cg.setColor(new Color(255, 255, 255, 22));
        cg.draw(new Line2D.Double(cx, colY - 16, cx, colY + 28));

        cg.setFont(Theme.META);
        String hintText = hints == 0 ? "Tanpa hint" : hints + " hint digunakan";
        UIButton.drawCentered(cg, hintText, cx, colY + 52, Theme.TEXT_DIM);

        levelSelectBtn.paint(cg);
        replayBtn.paint(cg);
        if (hasNext) {
            nextLevelBtn.paint(cg);
        } else {
            paintDisabledNextButton(cg, nextLevelBtn.bounds);
        }
        cg.dispose();
        g.dispose();
    }

    private static void paintDisabledNextButton(Graphics2D g, Rectangle2D.Double r) {
        double rad = Theme.RADIUS_BUTTON + 3;
        g.setColor(new Color(0, 0, 0, 72));
        g.fill(new RoundRectangle2D.Double(r.x, r.y + 2.4, r.width, r.height, rad, rad));
        RoundRectangle2D shape = new RoundRectangle2D.Double(r.x, r.y, r.width, r.height, rad, rad);
        g.setPaint(new GradientPaint(0, (float) r.y, new Color(255, 255, 255, 13),
                0, (float) r.getMaxY(), new Color(255, 255, 255, 5)));
        g.fill(shape);
        g.setStroke(new BasicStroke(1f));
        g.setColor(new Color(255, 255, 255, 20));
        g.draw(shape);
        g.setFont(Theme.BUTTON);
        UIButton.drawCentered(g, "Next Level", r.getCenterX(), r.getCenterY(), Theme.TEXT_DIM);
    }
}
