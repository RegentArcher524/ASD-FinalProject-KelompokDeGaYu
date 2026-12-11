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
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import javax.swing.AbstractAction;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.Timer;

/**
 * The single game canvas. Owns the 60 fps loop, input (Key Bindings + mouse),
 * and wires the
 * unchanged game model ({@link GameState}, {@link BfsFinder},
 * {@link MazeGenerator}) to the
 * visual layers ({@link MazeRenderer}, {@link Player}, {@link Particle},
 * {@link HudPanel}).
 */
public final class GamePanel extends JPanel implements HudPanel.Actions {
    /**
     * Callback opsional untuk integrasi dengan {@link ScreenManager} (mode level).
     */
    public interface LevelCallbacks {
        void onLevelWon(LevelData level, int moves, int optimalMoves, int hintsUsed, int stars);

        void onBackRequested();
    }

    private GameState game;
    private MazeGenerator.Preset activePreset = MazeGenerator.Preset.DEMO;
    private LevelCallbacks levelCallbacks;
    private LevelData currentLevel;
    private boolean inputEnabled = true;
    private final Timer loopTimer;
    private Cell hint;
    private int hintsUsed;
    private int optimalMoves = -1;

    private final SoundEngine sound = new SoundEngine();
    private final MazeRenderer renderer = new MazeRenderer();
    private final Player player = new Player();
    private final HudPanel hud = new HudPanel(this);
    private final List<Particle> particles = new ArrayList<>();

    // Hint path animation.
    private List<Cell> hintPath;
    private double hintAge, hintStep;

    // Timing + effects.
    private double time;
    private long lastNanos;
    private double shake;
    private int shakeDr, shakeDc;

    // Cached window background (gradient, vignette, grain, panel chrome).
    private BufferedImage background;
    private int bgW, bgH;
    private double bgScale;
    private int bgThemeVersion = -1;

    private UIButton pressedButton;

    public GamePanel(GameState initial) {
        this.game = initial;
        setOpaque(true);
        setBackground(Theme.BG_EDGE);
        setFocusable(true);
        setFocusTraversalKeysEnabled(false); // Tab is used to move focus between our own buttons.
        setPreferredSize(new Dimension(1180, 820));

        installKeyBindings();
        installMouse();

        syncForNewBoard();
        player.snapTo(game.player());
        hud.setStatus("Guide the light to the glowing gate. Arrow keys or WASD to move.", HudPanel.Tone.ACCENT);

        loopTimer = new Timer(16, e -> tick());
        loopTimer.setCoalesce(true);
        loopTimer.start();
    }

    public void setLevelCallbacks(LevelCallbacks callbacks) {
        this.levelCallbacks = callbacks;
    }

    public void setInputEnabled(boolean enabled) {
        this.inputEnabled = enabled;
    }

    public void setLoopRunning(boolean running) {
        if (running) {
            lastNanos = 0;
            if (!loopTimer.isRunning())
                loopTimer.start();
        } else {
            loopTimer.stop();
        }
    }

    /** Memuat peta level tetap beserta penyesuaian tema & HUD mode level. */
    public void startLevel(LevelData level) {
        this.currentLevel = level;
        renderer.setFinalLevelExit(!LevelRepository.hasNext(level.number()));
        setBackground(Theme.BG_EDGE);
        background = null;
        hud.configureNavigation(true, true, "← Pilih Level", level.subtitle());
        hud.refreshThemeColors();
        loadMaze(level.toMaze(), "Level " + level.number() + " · " + level.theme().zoneName
                + ". Gunakan Panah atau WASD untuk bergerak.");
        renderer.clearTransition();
    }

    /** Membuka kembali mode bebas (generator peta acak) dengan tampilan bawaan. */
    public void startFreePlay() {
        this.currentLevel = null;
        renderer.setFinalLevelExit(false);
        setBackground(Theme.BG_EDGE);
        background = null;
        hud.configureNavigation(true, false, "← Menu", null);
        hud.refreshThemeColors();
        loadMaze(MazeGenerator.create(activePreset),
                activePreset.isFixedDemo() ? "Loaded the classic demo map." : "Generated " + activePreset + ".");
        renderer.clearTransition();
    }

    @Override
    public void navigateBack() {
        for (UIButton b : hud.allButtons()) {
            b.setHovered(false);
            b.setPressed(false);
        }
        if (levelCallbacks != null) {
            levelCallbacks.onBackRequested();
        }
    }

    @Override
    public void addNotify() {
        super.addNotify();
        requestFocusInWindow();
    }

    // ================================================================== input
    private void installKeyBindings() {
        bindMove("UP", "W", -1, 0);
        bindMove("DOWN", "S", 1, 0);
        bindMove("LEFT", "A", 0, -1);
        bindMove("RIGHT", "D", 0, 1);
        bind("H", "H", this::hint);
        bind("B", "B", this::backtrack);
        bind("BACK_SPACE", "B", this::backtrack);
        bind("ctrl Z", "B", this::backtrack);
        bind("R", "R", this::restart);
        bind("N", "N", this::newMaze);
        bind("E", "E", this::shiftExit);
        bind("M", "M", this::toggleSound);
        bind("TAB", null, () -> moveFocus(1));
        bind("shift TAB", null, () -> moveFocus(-1));
        bind("ENTER", null, this::activateFocused);
        bind("SPACE", null, this::activateFocused);
        bind("ESCAPE", null, this::clearFocus);
    }

    private void bindMove(String arrow, String letter, int dr, int dc) {
        Runnable r = () -> {
            hud.flashKey(letter);
            step(dr, dc);
        };
        putBinding(arrow, "move_" + letter, r);
        putBinding(letter, "move_" + letter, r);
    }

    private void bind(String stroke, String keycap, Runnable action) {
        putBinding(stroke, "act_" + stroke, () -> {
            if (keycap != null)
                hud.flashKey(keycap);
            action.run();
        });
    }

    private void putBinding(String stroke, String name, Runnable action) {
        InputMap im = getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        im.put(KeyStroke.getKeyStroke(stroke), name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!isShowing() || !inputEnabled)
                    return;
                action.run();
            }
        });
    }

    private void installMouse() {
        MouseAdapter mouse = new MouseAdapter() {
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
                requestFocusInWindow();
                clearFocus();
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
                for (UIButton b : hud.allButtons())
                    b.setHovered(false);
                setCursor(Cursor.getDefaultCursor());
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    private UIButton hit(Point2D p) {
        for (UIButton b : hud.allButtons()) {
            if (b.contains(p))
                return b;
        }
        return null;
    }

    private void updateHover(Point2D p) {
        UIButton top = hit(p);
        for (UIButton b : hud.allButtons())
            b.setHovered(b == top);
        setCursor(top != null ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
    }

    private void moveFocus(int delta) {
        List<UIButton> order = hud.focusables();
        if (order.isEmpty())
            return;
        int current = -1;
        for (int i = 0; i < order.size(); i++) {
            if (order.get(i).isFocused())
                current = i;
        }
        int next = current < 0 ? (delta > 0 ? 0 : order.size() - 1) : Math.floorMod(current + delta, order.size());
        clearFocus();
        order.get(next).setFocused(true);
    }

    private void activateFocused() {
        for (UIButton b : hud.focusables()) {
            if (b.isFocused()) {
                b.fire();
                return;
            }
        }
    }

    private void clearFocus() {
        for (UIButton b : hud.allButtons())
            b.setFocused(false);
    }

    // ================================================================== game
    // actions (logic unchanged)
    @Override
    public void step(int dr, int dc) {
        if (game.won()) {
            sound.playBump();
            status("Exit already reached. Press R to replay or N for a new maze.", HudPanel.Tone.NEUTRAL);
            return;
        }
        Cell before = game.player();
        boolean moved = game.move(dr, dc);
        if (moved) {
            hint = null;
            player.moveTo(game.player());
            followHint();
            if (game.won()) {
                onEscape();
            } else {
                sound.playStep();
                status("Keep exploring the labyrinth.", HudPanel.Tone.NEUTRAL);
            }
        } else {
            sound.playBump();
            player.bump(dr, dc);
            shake = 1;
            shakeDr = dr;
            shakeDc = dc;
            double cx = before.col() + 0.5 + dc * 0.42;
            double cy = before.row() + 0.5 + dr * 0.42;
            for (int i = 0; i < 7; i++) {
                particles.add(Particle.spark(cx, cy, dc, dr, i % 2 == 0 ? Theme.TEXT : Theme.TEXT_MUTED));
            }
            status("Blocked. Solid stone ahead.", HudPanel.Tone.NEUTRAL);
        }
        hud.setMoves(game.moves());
    }

    @Override
    public void backtrack() {
        if (game.won()) {
            sound.playBump();
            status("Exit already reached. Press R to replay or N for a new maze.", HudPanel.Tone.NEUTRAL);
            return;
        }
        if (!game.backtrack()) {
            sound.playBump();
            status("Nothing to undo. You are at the entrance.", HudPanel.Tone.NEUTRAL);
            return;
        }
        hint = null;
        player.moveTo(game.player());
        followHint();
        sound.playStep();
        int depth = game.history().size() - 1;
        status("Backtracked to (" + game.player().row() + "," + game.player().col() + ")  ·  trail length "
                + depth + ".", HudPanel.Tone.NEUTRAL);
        hud.setMoves(game.moves());
    }

    private void onEscape() {
        sound.playVictory();
        hintPath = null;
        Cell exit = game.maze().exit();
        double cx = exit.col() + 0.5;
        double cy = exit.row() + 0.5;
        Color[] palette = { Theme.ACCENT, Theme.ACCENT_CORE, Theme.ACCENT_DEEP, Theme.TEXT, Theme.TEXT_MUTED };
        Random rng = new Random();
        for (int i = 0; i < 110; i++)
            particles.add(Particle.confetti(cx, cy, palette[rng.nextInt(palette.length)]));
        for (int i = 0; i < 26; i++)
            particles.add(Particle.glow(cx, cy, Theme.ACCENT, 3.2));

        String summary = optimalMoves >= 0
                ? String.format("Escaped in %d moves. Shortest BFS route: %d.", game.moves(), optimalMoves)
                : String.format("Escaped in %d moves.", game.moves());
        status(summary, HudPanel.Tone.ACCENT);
        int earnedStars = stars(game.moves(), optimalMoves);
        if (currentLevel != null && levelCallbacks != null) {
            levelCallbacks.onLevelWon(currentLevel, game.moves(), optimalMoves, hintsUsed, earnedStars);
        } else {
            hud.showOverlay(game.moves(), optimalMoves, hintsUsed, earnedStars);
        }
    }

    /** 3 stars = BFS-optimal, 2 = within 50% of optimal, 1 = escaped. */
    static int stars(int moves, int optimal) {
        if (optimal <= 0 || moves <= optimal)
            return 3;
        if (moves <= Math.ceil(optimal * 1.5))
            return 2;
        return 1;
    }

    @Override
    public void hint() {
        if (game.won()) {
            sound.playUiClick();
            status("Already at the exit. Press R to restart.", HudPanel.Tone.NEUTRAL);
            return;
        }
        try {
            List<Cell> route = game.route();
            hint = route.size() > 1 ? route.get(1) : null;
            if (hint == null) {
                sound.playNoRoute();
                status("No route to the exit from here.", HudPanel.Tone.NEUTRAL);
            } else {
                hintsUsed++;
                sound.playHint();
                // Hanya tampilkan satu langkah berikutnya dari rute BFS, bukan seluruh rute
                // terpendek.
                hintPath = new ArrayList<>(List.of(game.player(), hint));
                hintAge = 0;
                hintStep = Theme.HINT_STEP;
                int remaining = route.size() - 1;
                status("Hint: move " + describeDirection(game.player(), hint) + " to (" + hint.row() + "," + hint.col()
                        + ")  ·  " + remaining + (remaining == 1 ? " step left." : " steps left."), HudPanel.Tone.HINT);
            }
        } catch (UnsupportedOperationException unfinished) {
            sound.playNoRoute();
            status(unfinished.getMessage(), HudPanel.Tone.NEUTRAL);
        }
        hud.setHints(hintsUsed);
    }

    /**
     * Keeps the amber route glued to the player while they follow it; fades it if
     * they leave it.
     */
    private void followHint() {
        if (hintPath == null)
            return;
        if (hintPath.size() > 1 && hintPath.get(1).equals(game.player())) {
            hintPath.remove(0);
            hintAge = Math.max(0, hintAge - hintStep);
        } else {
            hintAge = Math.max(hintAge, hintFadeStart());
        }
    }

    private double hintFadeStart() {
        return (hintPath.size() - 1) * hintStep + Theme.HINT_HOLD;
    }

    private double hintAlpha() {
        double start = hintFadeStart();
        return hintAge < start ? 1 : 1 - (hintAge - start) / Theme.HINT_FADE;
    }

    @Override
    public void restart() {
        game.reset();
        hint = null;
        hintPath = null;
        hintsUsed = 0;
        sound.playRestart();
        player.snapTo(game.player());
        particles.clear();
        Cell s = game.player();
        for (int i = 0; i < 16; i++)
            particles.add(Particle.glow(s.col() + 0.5, s.row() + 0.5, Theme.ACCENT, 2.2));
        hud.hideOverlay();
        hud.setMoves(game.moves());
        hud.setHints(hintsUsed);
        status("Restarted at the entrance.", HudPanel.Tone.ACCENT);
    }

    @Override
    public void newMaze() {
        if (currentLevel != null)
            return;
        Maze generated = MazeGenerator.generate(activePreset.rows(), activePreset.cols());
        loadMaze(generated, "Generated a new " + generated.width() + "×" + generated.height() + " maze.");
    }

    @Override
    public void selectPreset(MazeGenerator.Preset preset) {
        if (currentLevel != null)
            return;
        activePreset = preset;
        hud.setActivePreset(preset);
        loadMaze(MazeGenerator.create(preset),
                preset.isFixedDemo() ? "Loaded the classic demo map." : "Generated " + preset + ".");
    }

    @Override
    public void shiftExit() {
        if (currentLevel != null)
            return;
        Maze shifted = MazeGenerator.relocateExit(game.maze());
        loadMaze(shifted, "The gate moved to (" + shifted.exit().row() + "," + shifted.exit().col() + ").");
    }

    private void loadMaze(Maze nextMaze, String feedback) {
        renderer.beginTransition();
        game = new GameState(nextMaze, new BfsFinder());
        hint = null;
        hintPath = null;
        hintsUsed = 0;
        sound.playNewMaze();
        syncForNewBoard();
        player.snapTo(game.player());
        particles.clear();
        hud.hideOverlay();
        status(feedback, HudPanel.Tone.ACCENT);
    }

    @Override
    public void toggleSound() {
        boolean muted = sound.toggleMute();
        hud.setSoundOn(!muted);
        status(muted ? "Sound effects off." : "Sound effects on.", HudPanel.Tone.NEUTRAL);
    }

    private void syncForNewBoard() {
        try {
            List<Cell> initialRoute = game.route();
            optimalMoves = initialRoute.isEmpty() ? -1 : initialRoute.size() - 1;
        } catch (UnsupportedOperationException e) {
            optimalMoves = -1;
        }
        hud.setMazeSize(game.maze().width(), game.maze().height());
        hud.setMoves(game.moves());
        hud.setHints(hintsUsed);
    }

    private void status(String text, HudPanel.Tone tone) {
        hud.setStatus(text, tone);
    }

    private static String describeDirection(Cell from, Cell to) {
        int dr = to.row() - from.row();
        int dc = to.col() - from.col();
        if (dr == -1 && dc == 0)
            return "UP ↑";
        if (dr == 1 && dc == 0)
            return "DOWN ↓";
        if (dr == 0 && dc == -1)
            return "LEFT ←";
        if (dr == 0 && dc == 1)
            return "RIGHT →";
        return "NEXT";
    }

    // ================================================================== loop
    private void tick() {
        long now = System.nanoTime();
        double dt = lastNanos == 0 ? 1 / 60.0 : (now - lastNanos) / 1e9;
        lastNanos = now;
        dt = Math.min(dt, 0.05); // avoid huge jumps after a stall

        time += dt;
        player.update(dt);
        renderer.update(dt);
        hud.update(dt);
        shake = Math.max(0, shake - dt / 0.22);

        Iterator<Particle> it = particles.iterator();
        while (it.hasNext()) {
            if (!it.next().update(dt))
                it.remove();
        }
        if (hintPath != null) {
            hintAge += dt;
            if (hintAlpha() <= 0)
                hintPath = null;
        }
        repaint();
    }

    // ================================================================== rendering
    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.fastFrame(g);
        double scale = g.getTransform().getScaleX();
        int w = getWidth();
        int h = getHeight();

        hud.layout(g, w, h);
        paintBackground(g, w, h, scale);
        hud.paint(g, time);
        paintBoard(g, scale);
        hud.paintOverlay(g, time);
        g.dispose();
    }

    private void paintBackground(Graphics2D g, int w, int h, double scale) {
        if (background == null || w != bgW || h != bgH || scale != bgScale
                || bgThemeVersion != Theme.themeVersion()) {
            bgW = w;
            bgH = h;
            bgScale = scale;
            bgThemeVersion = Theme.themeVersion();
            background = Theme.compatibleImage(g.getDeviceConfiguration(),
                    (int) Math.ceil(w * scale), (int) Math.ceil(h * scale), Transparency.OPAQUE);
            Graphics2D bg = background.createGraphics();
            Theme.quality(bg);
            bg.scale(scale, scale);

            bg.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.5, h * 0.3), (float) (Math.max(w, h) * 0.95),
                    new float[] { 0f, 0.45f, 1f }, new Color[] { Theme.BG_CENTER, Theme.BG_MID, Theme.BG_EDGE }));
            bg.fillRect(0, 0, w, h);

            bg.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.5, h * 0.5), (float) (Math.hypot(w, h) * 0.58),
                    new float[] { 0f, 0.55f, 1f },
                    new Color[] { new Color(0, 0, 0, 0), new Color(0, 0, 0, 0), Theme.VIGNETTE }));
            bg.fillRect(0, 0, w, h);

            // Fine grain to break up gradient banding.
            Random rng = new Random(7);
            int grains = w * h / 30;
            for (int i = 0; i < grains; i++) {
                bg.setColor(rng.nextBoolean() ? new Color(255, 255, 255, 5) : new Color(0, 0, 0, 9));
                bg.fillRect(rng.nextInt(Math.max(1, w)), rng.nextInt(Math.max(1, h)), 1, 1);
            }
            hud.paintChrome(bg);
            bg.dispose();
        }
        g.drawImage(background, 0, 0, w, h, null);
    }

    private void paintBoard(Graphics2D g, double scale) {
        Maze maze = game.maze();
        Rectangle2D board = hud.boardRect();
        renderer.layout(board, maze);

        Graphics2D bg = (Graphics2D) g.create();
        // Clip persegi jauh lebih cepat daripada RoundRectangle2D karena menghindari
        // alpha-mask CPU per piksel.
        bg.clipRect((int) Math.floor(board.getX()) + 1, (int) Math.floor(board.getY()) + 1,
                Math.max(0, (int) Math.ceil(board.getWidth()) - 2),
                Math.max(0, (int) Math.ceil(board.getHeight()) - 2));
        renderer.paintPrevious(bg);

        double cell = renderer.cell();
        if (shake > 0) {
            double amp = Math.min(3, cell * 0.05) * shake;
            double wobble = Math.sin(time * 70) * amp;
            bg.translate(shakeDc * wobble, shakeDr * wobble);
        }
        double e = renderer.transitionProgress();
        if (e < 1) {
            bg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            Point2D.Double c = renderer.boardCenter(maze);
            double s = 0.94 + 0.06 * e;
            bg.translate(c.x, c.y);
            bg.scale(s, s);
            bg.translate(-c.x, -c.y);
            bg.setComposite(Theme.alphaComposite(e));
        }

        double ox = renderer.originX();
        double oy = renderer.originY();
        renderer.paintFloor(bg, maze, scale);
        player.paintLight(bg, ox, oy, cell);
        renderer.paintTrail(bg, game.history(), game.visited());
        if (hintPath != null) {
            renderer.paintHint(bg, hintPath, hintAge / hintStep, Theme.clamp(hintAlpha(), 0, 1), time);
        }
        renderer.paintWalls(bg, maze, scale);
        renderer.paintExit(bg, maze.exit(), time);
        player.paint(bg, ox, oy, cell);
        for (Particle p : particles)
            p.paint(bg, ox, oy, cell);
        bg.dispose();
    }
}
