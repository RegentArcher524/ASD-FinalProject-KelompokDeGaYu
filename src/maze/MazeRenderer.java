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
import java.awt.Composite;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.Transparency;
import java.awt.geom.AffineTransform;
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
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.util.List;
import java.util.Random;

/**
 * Draws the maze board in a stylized semi-realistic look. Static terrain layers
 * (textured floor,
 * ambient occlusion, cast wall shadows, start rune, themed 3D walls, and an
 * emissive glow map) are
 * generated procedurally into cached {@link BufferedImage} layers and rebuilt
 * only when the maze,
 * cell size, display scale or active {@link LevelTheme} changes.
 */
public final class MazeRenderer {
    // Layout (logical pixels).
    private int cell = 32;
    private double ox, oy;
    // Cached layers (dibangun sekali saat maze, cell, scale, atau tema berubah).
    private BufferedImage floorLayer, wallLayer;
    private BufferedImage exitDoorSprite, exitGlowSprite;
    private int exitDoorSize, exitGlowSize;
    private boolean finalLevelExit;
    private boolean cachedFinalExit;
    private BufferedImage trailLayer;
    private int cachedTrailSize = -1, cachedVisitedSize = -1;
    private Cell cachedTrailHead;

    private Maze cachedMaze;
    private int cachedCell = -1;
    private int cachedScaleKey = -1;
    private int cachedThemeVersion = -1;
    private int pad;

    // Cross-fade between the old and the new board.
    private BufferedImage prevFloor, prevWall;
    private double prevX, prevY, prevW, prevH;
    private double transition = 1;

    // Reusable scratch objects & strokes untuk paintHint (minim alokasi per frame).
    private static final Color HINT_CORE = new Color(255, 236, 200);
    private final Path2D.Double hintLine = new Path2D.Double();
    private final Ellipse2D.Double scratchOval = new Ellipse2D.Double();
    private int hintStrokeCell = -1;
    private BasicStroke hintWideStroke, hintMidStroke, hintCoreStroke;
    private float hintDash, hintDashGap, hintDashStrokeW;
    private float[] hintDashPattern;

    // ------------------------------------------------------------------ layout
    /**
     * Sizes cells so the maze fills ~90% of {@code area} while staying square and
     * centred.
     */
    public void layout(Rectangle2D area, Maze maze) {
        double byW = area.getWidth() * Theme.BOARD_FILL / maze.width();
        double byH = area.getHeight() * Theme.BOARD_FILL / maze.height();
        cell = Math.max(8, (int) Math.floor(Math.min(byW, byH)));
        ox = Math.round(area.getCenterX() - maze.width() * cell / 2.0);
        oy = Math.round(area.getCenterY() - maze.height() * cell / 2.0);
    }

    /**
     * Menandai apakah titik finish memakai visual peti harta karun (khusus level
     * terakhir).
     */
    public void setFinalLevelExit(boolean finalLevel) {
        this.finalLevelExit = finalLevel;
    }

    public double cell() {
        return cell;
    }

    public double originX() {
        return ox;
    }

    public double originY() {
        return oy;
    }

    public Point2D.Double boardCenter(Maze maze) {
        return new Point2D.Double(ox + maze.width() * cell / 2.0, oy + maze.height() * cell / 2.0);
    }

    // ------------------------------------------------------------------
    // transitions
    /**
     * Menghapus snapshot papan lama agar pergantian layar/zona tidak menampilkan
     * warna sebelumnya.
     */
    public void clearTransition() {
        prevFloor = null;
        prevWall = null;
        transition = 1;
    }

    public void beginTransition() {
        if (floorLayer != null) {
            prevFloor = floorLayer;
            prevWall = wallLayer;
            prevX = ox - pad;
            prevY = oy - pad;
            prevW = cachedMaze.width() * cachedCell + pad * 2.0;
            prevH = cachedMaze.height() * cachedCell + pad * 2.0;
        }
        transition = 0;
    }

    public void update(double dt) {
        if (transition < 1) {
            transition = Math.min(1, transition + dt / Theme.MAZE_TRANSITION);
            if (transition >= 1) {
                prevFloor = null;
                prevWall = null;
            }
        }
    }

    /** Eased 0..1 progress of the board-in transition. */
    public double transitionProgress() {
        return Theme.easeInOutCubic(transition);
    }

    /** Old board fading out and gently scaling up behind the incoming one. */
    public void paintPrevious(Graphics2D g) {
        if (prevFloor == null || transition >= 1)
            return;
        double e = transitionProgress();
        Graphics2D pg = (Graphics2D) g.create();
        double cx = prevX + prevW / 2;
        double cy = prevY + prevH / 2;
        double s = 1 + 0.05 * e;
        pg.translate(cx, cy);
        pg.scale(s, s);
        pg.translate(-cx, -cy);
        pg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (1 - e)));
        pg.drawImage(prevFloor, (int) prevX, (int) prevY, (int) prevW, (int) prevH, null);
        pg.drawImage(prevWall, (int) prevX, (int) prevY, (int) prevW, (int) prevH, null);
        pg.dispose();
    }

    // ------------------------------------------------------------------ cached
    // layers
    public void paintFloor(Graphics2D g, Maze maze, double deviceScale) {
        ensureLayers(g.getDeviceConfiguration(), maze, deviceScale);
        drawLayer(g, floorLayer, maze);
    }

    public void paintWalls(Graphics2D g, Maze maze, double deviceScale) {
        ensureLayers(g.getDeviceConfiguration(), maze, deviceScale);
        drawLayer(g, wallLayer, maze);
    }

    private void drawLayer(Graphics2D g, BufferedImage layer, Maze maze) {
        int w = maze.width() * cell + pad * 2;
        int h = maze.height() * cell + pad * 2;
        g.drawImage(layer, (int) ox - pad, (int) oy - pad, w, h, null);
    }

    private void ensureLayers(GraphicsConfiguration gc, Maze maze, double scale) {
        int scaleKey = (int) Math.round(scale * 100);
        if (maze == cachedMaze && cell == cachedCell && scaleKey == cachedScaleKey
                && cachedThemeVersion == Theme.themeVersion()
                && cachedFinalExit == finalLevelExit && floorLayer != null)
            return;
        cachedMaze = maze;
        cachedCell = cell;
        cachedScaleKey = scaleKey;
        cachedThemeVersion = Theme.themeVersion();
        cachedFinalExit = finalLevelExit;
        cachedTrailSize = -1;
        cachedVisitedSize = -1;
        cachedTrailHead = null;
        trailLayer = null;
        pad = Math.max(12, (int) Math.ceil(cell * 0.65));

        int w = maze.width() * cell + pad * 2;
        int h = maze.height() * cell + pad * 2;
        Area walls = wallArea(maze, cell);
        LevelTheme theme = Theme.activeTheme();
        long seed = 31L * maze.width() + 17L * maze.height() + maze.start().hashCode() * 7L;

        // 1. Pre-render lantai (tekstur bioma, AO, bayangan dinding lembut, rune
        // start).
        floorLayer = newLayer(gc, w, h, scale);
        Graphics2D fg = floorLayer.createGraphics();
        Theme.quality(fg);
        fg.scale(scale, scale);
        fg.translate(pad, pad);
        paintFloorLayer(fg, maze, walls, theme, new Random(seed ^ 0x51A7E1L));
        fg.dispose();
        paintWallShadow(floorLayer, walls, scale, theme);

        // 2. Pre-render dinding 3D sekaligus gabungkan (bake) pendaran statis agar
        // tidak diblend ulang tiap frame.
        wallLayer = newLayer(gc, w, h, scale);
        BufferedImage tempGlow = (theme != null) ? newLayer(gc, w, h, scale) : null;
        Graphics2D wg = wallLayer.createGraphics();
        Theme.quality(wg);
        wg.scale(scale, scale);
        wg.translate(pad, pad);

        Graphics2D gg = null;
        if (tempGlow != null) {
            gg = tempGlow.createGraphics();
            Theme.quality(gg);
            gg.scale(scale, scale);
            gg.translate(pad, pad);
        }
        paintWallLayer(wg, gg, maze, walls, theme, new Random(seed));
        if (gg != null) {
            gg.dispose();
            wg.setTransform(new AffineTransform());
            wg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.85f));
            wg.drawImage(tempGlow, 0, 0, null);
        }
        wg.dispose();

        // 3. Pre-render sprite pintu keluar bertema + halo cahaya pulsing.
        buildExitSprites(gc, theme, scale);
    }

    private static BufferedImage newLayer(GraphicsConfiguration gc, int w, int h, double scale) {
        return Theme.compatibleImage(gc, (int) Math.ceil(w * scale), (int) Math.ceil(h * scale),
                Transparency.TRANSLUCENT);
    }

    /**
     * All wall cells merged into one solid silhouette so neighbouring walls read as
     * one mass.
     */
    private static Area wallArea(Maze maze, int c) {
        Area area = new Area();
        for (int r = 0; r < maze.height(); r++) {
            int run = -1;
            for (int col = 0; col <= maze.width(); col++) {
                boolean wall = col < maze.width() && !maze.open(new Cell(r, col));
                if (wall && run < 0)
                    run = col;
                if (!wall && run >= 0) {
                    area.add(new Area(new Rectangle2D.Double(run * c, r * c, (col - run) * c, c)));
                    run = -1;
                }
            }
        }
        return area;
    }

    private static boolean isWall(Maze maze, int r, int c) {
        return r >= 0 && r < maze.height() && c >= 0 && c < maze.width() && !maze.open(new Cell(r, c));
    }

    // ================================================================== FLOOR
    private void paintFloorLayer(Graphics2D g, Maze maze, Area walls, LevelTheme theme, Random rng) {
        int w = maze.width() * cell;
        int h = maze.height() * cell;
        double corner = Math.max(8, cell * 0.20);
        RoundRectangle2D base = new RoundRectangle2D.Double(0, 0, w, h, corner, corner);

        Shape oldClip = g.getClip();
        g.clip(base);

        // Soft radial base lighting from slightly above-left for depth.
        g.setPaint(new RadialGradientPaint(
                new Point2D.Double(w * 0.46, h * 0.40),
                (float) (Math.max(w, h) * 0.78),
                new float[] { 0f, 0.65f, 1f },
                new Color[] {
                        Theme.mix(Theme.FLOOR_CENTER, Color.WHITE, 0.06),
                        Theme.FLOOR_CENTER,
                        Theme.FLOOR_EDGE
                }));
        g.fill(base);

        if (theme == LevelTheme.SURFACE) {
            paintSurfaceFloor(g, maze, rng);
        } else if (theme == LevelTheme.UNDERGROUND) {
            paintUndergroundFloor(g, maze, rng);
        } else if (theme == LevelTheme.UNDERGROUND_CITY) {
            paintCityFloor(g, maze, rng);
        } else if (theme == LevelTheme.LAVA_ZONE) {
            paintLavaFloor(g, maze, walls, rng);
        } else {
            paintClassicFloor(g, maze, rng);
        }

        // Subtle recessed inner board rim shadow & ambient occlusion around walls.
        g.setStroke(new BasicStroke((float) Math.max(4, cell * 0.20), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(theme == LevelTheme.LAVA_ZONE ? new Color(255, 78, 20, 26) : new Color(0, 0, 0, 44));
        g.draw(walls);

        g.setStroke(new BasicStroke((float) Math.max(2, cell * 0.09), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(theme == LevelTheme.LAVA_ZONE ? new Color(255, 108, 36, 46) : new Color(0, 0, 0, 68));
        g.draw(walls);

        // Edge vignette for cozy diorama focus.
        float vigAlpha = theme == LevelTheme.UNDERGROUND ? 128 : (theme == LevelTheme.LAVA_ZONE ? 70 : 62);
        g.setPaint(new RadialGradientPaint(
                new Point2D.Double(w * 0.5, h * 0.5),
                (float) (Math.hypot(w, h) * 0.58),
                new float[] { 0f, 0.62f, 1f },
                new Color[] { new Color(0, 0, 0, 0), new Color(0, 0, 0, 0), new Color(0, 0, 0, (int) vigAlpha) }));
        g.fill(base);

        // Extra warm lava bleed along outer frame perimeter.
        if (theme == LevelTheme.LAVA_ZONE) {
            g.setStroke(new BasicStroke((float) Math.max(6, cell * 0.26)));
            g.setColor(new Color(255, 84, 24, 38));
            g.draw(new RoundRectangle2D.Double(1, 1, w - 2, h - 2, corner, corner));
        }

        // Tiny tufts of grass edging the base of Surface walls.
        if (theme == LevelTheme.SURFACE) {
            paintSurfaceBaseTufts(g, maze, rng);
        }

        // Contact darkening directly beneath wall footprints.
        g.setColor(new Color(0, 0, 0, 115));
        g.fill(walls.createTransformedArea(AffineTransform.getTranslateInstance(0, Math.max(2, cell * 0.06))));

        paintStartRune(g, maze.start());

        g.setClip(oldClip);

        // Stylized double rim framing the board plate.
        g.setStroke(new BasicStroke(1.6f));
        g.setColor(new Color(0, 0, 0, 150));
        g.draw(new RoundRectangle2D.Double(-0.8, -0.8, w + 1.6, h + 1.6, corner, corner));
        g.setStroke(new BasicStroke(1.1f));
        g.setColor(Theme.FLOOR_RIM);
        g.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, corner, corner));
    }

    private void paintClassicFloor(Graphics2D g, Maze maze, Random rng) {
        int w = maze.width() * cell;
        int h = maze.height() * cell;
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                int tone = rng.nextInt(14) - 7;
                g.setColor(tone > 0 ? new Color(255, 255, 255, tone) : new Color(0, 0, 0, -tone));
                g.fill(new RoundRectangle2D.Double(c * cell + 2, r * cell + 2, cell - 4, cell - 4, 4, 4));
            }
        }
        g.setStroke(new BasicStroke(1f));
        g.setColor(Theme.FLOOR_GRID);
        for (int r = 1; r < maze.height(); r++)
            g.draw(new Line2D.Double(0, r * cell, w, r * cell));
        for (int c = 1; c < maze.width(); c++)
            g.draw(new Line2D.Double(c * cell, 0, c * cell, h));
    }

    private void paintSurfaceFloor(Graphics2D g, Maze maze, Random rng) {
        int w = maze.width() * cell;
        int h = maze.height() * cell;
        // Soft painterly sunlit soil blotches for organic packed-earth depth.
        for (int i = 0; i < maze.width() * maze.height() * 2; i++) {
            double bx = rng.nextDouble() * w;
            double by = rng.nextDouble() * h;
            double rx = cell * (0.28 + rng.nextDouble() * 0.45);
            double ry = cell * (0.20 + rng.nextDouble() * 0.34);
            Color patch = rng.nextBoolean() ? new Color(138, 102, 68, 22) : new Color(30, 19, 12, 26);
            g.setColor(patch);
            g.fill(new Ellipse2D.Double(bx - rx, by - ry, rx * 2, ry * 2));
        }

        // Subtle warm earthen tile hints, embedded flat stepping stones, and gravel
        // pebbles.
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                double x = c * cell;
                double y = r * cell;
                // Gentle recessed stepping-tile rounding so grid scale reads naturally.
                double inset = Math.max(1.5, cell * 0.06);
                RoundRectangle2D padTile = new RoundRectangle2D.Double(
                        x + inset, y + inset, cell - inset * 2, cell - inset * 2, cell * 0.22, cell * 0.22);
                g.setColor(new Color(142, 108, 74, (r + c) % 2 == 0 ? 18 : 10));
                g.fill(padTile);
                g.setStroke(new BasicStroke(0.9f));
                g.setColor(new Color(32, 20, 12, 34));
                g.draw(padTile);

                // Occasional rounded flat path stone with soft bevel highlight.
                if (rng.nextDouble() < 0.42 && !new Cell(r, c).equals(maze.start())) {
                    double sw = cell * (0.20 + rng.nextDouble() * 0.16);
                    double sh = sw * (0.64 + rng.nextDouble() * 0.18);
                    double sx = x + cell * (0.18 + rng.nextDouble() * 0.50);
                    double sy = y + cell * (0.20 + rng.nextDouble() * 0.48);
                    g.setColor(new Color(26, 17, 11, 72));
                    g.fill(new Ellipse2D.Double(sx + 0.8, sy + 1.6, sw, sh));
                    g.setPaint(new GradientPaint((float) sx, (float) sy, new Color(128, 121, 109, 130),
                            (float) sx, (float) (sy + sh), new Color(82, 74, 65, 130)));
                    g.fill(new Ellipse2D.Double(sx, sy, sw, sh));
                    g.setColor(new Color(224, 218, 202, 70));
                    g.fill(new Ellipse2D.Double(sx + sw * 0.18, sy + sh * 0.14, sw * 0.48, sh * 0.28));
                }

                // Scattered fine gravel pebbles and soil specks.
                int pebbles = Math.max(4, cell / 11);
                for (int i = 0; i < pebbles; i++) {
                    double px = x + cell * (0.08 + rng.nextDouble() * 0.84);
                    double py = y + cell * (0.08 + rng.nextDouble() * 0.84);
                    double pr = Math.max(1.0, cell * (0.018 + rng.nextDouble() * 0.028));
                    g.setColor(new Color(24, 15, 9, 85));
                    g.fill(new Ellipse2D.Double(px, py + 0.8, pr * 1.4, pr));
                    Color col = rng.nextInt(3) == 0 ? new Color(156, 136, 112, 135)
                            : (rng.nextBoolean() ? new Color(118, 86, 58, 130) : new Color(64, 44, 28, 120));
                    g.setColor(col);
                    g.fill(new Ellipse2D.Double(px, py, pr * 1.35, pr));
                }

                // Tiny tuft of grass sprouting sparsely on open path edges.
                if (rng.nextDouble() < 0.20) {
                    drawGrassTuft(g, x + cell * (0.14 + rng.nextDouble() * 0.72),
                            y + cell * (0.72 + rng.nextDouble() * 0.18), cell * 0.095, 0.65);
                }
            }
        }
    }

    private void paintSurfaceBaseTufts(Graphics2D g, Maze maze, Random rng) {
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                if (isWall(maze, r, c))
                    continue;
                if (isWall(maze, r - 1, c)) {
                    int n = 2 + rng.nextInt(2);
                    for (int i = 0; i < n; i++) {
                        double tx = c * cell + cell * (0.15 + (i + rng.nextDouble() * 0.5) * 0.28);
                        double ty = r * cell + Math.max(2, cell * 0.08);
                        drawGrassTuft(g, tx, ty, cell * (0.085 + rng.nextDouble() * 0.04), 0.82);
                    }
                }
            }
        }
    }

    private void paintUndergroundFloor(Graphics2D g, Maze maze, Random rng) {
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                double x = c * cell;
                double y = r * cell;
                double gap = Math.max(1.2, cell * 0.045);
                double rad = Math.max(3, cell * 0.14);
                RoundRectangle2D slab = new RoundRectangle2D.Double(
                        x + gap, y + gap, cell - gap * 2, cell - gap * 2, rad, rad);

                int shade = rng.nextInt(14) - 7;
                Color top = shiftColor(new Color(38, 45, 56), shade);
                Color bot = shiftColor(new Color(22, 26, 34), shade);
                g.setPaint(new GradientPaint((float) x, (float) y, top, (float) x, (float) (y + cell), bot));
                g.fill(slab);

                // Subtle top-left bevel catch-light on each cavern stone slab.
                g.setStroke(new BasicStroke(0.9f));
                g.setColor(new Color(176, 194, 220, 26));
                g.draw(new Line2D.Double(x + gap + rad * 0.5, y + gap + 0.6, x + cell - gap - rad * 0.5,
                        y + gap + 0.6));
                g.setColor(new Color(6, 8, 12, 115));
                g.draw(slab);

                // Faint hairline floor cracks.
                if (rng.nextDouble() < 0.36) {
                    drawCrack(g, x + cell * (0.2 + rng.nextDouble() * 0.6), y + cell * (0.2 + rng.nextDouble() * 0.6),
                            cell * (0.26 + rng.nextDouble() * 0.22), rng,
                            new Color(6, 8, 12, 130), new Color(152, 168, 192, 28), 0.9f);
                }

                // Subtle damp mineral puddle shimmer catching cool lantern ambience.
                if (rng.nextDouble() < 0.14 && !new Cell(r, c).equals(maze.start())) {
                    double pw = cell * (0.34 + rng.nextDouble() * 0.22);
                    double ph = pw * 0.52;
                    double px = x + (cell - pw) * 0.5;
                    double py = y + (cell - ph) * 0.55;
                    g.setPaint(new RadialGradientPaint(new Point2D.Double(px + pw * 0.42, py + ph * 0.4),
                            (float) (pw * 0.6),
                            new float[] { 0f, 1f },
                            new Color[] { new Color(108, 196, 255, 28), new Color(28, 52, 76, 8) }));
                    g.fill(new Ellipse2D.Double(px, py, pw, ph));
                }

                // Small loose cave grit flecks.
                for (int i = 0; i < 3; i++) {
                    double gx = x + cell * (0.12 + rng.nextDouble() * 0.76);
                    double gy = y + cell * (0.12 + rng.nextDouble() * 0.76);
                    double gs = Math.max(1.0, cell * 0.025);
                    g.setColor(rng.nextBoolean() ? new Color(150, 164, 186, 42) : new Color(4, 6, 9, 88));
                    g.fill(new Ellipse2D.Double(gx, gy, gs * 1.2, gs));
                }
            }
        }
    }

    private void paintCityFloor(Graphics2D g, Maze maze, Random rng) {
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                double x = c * cell;
                double y = r * cell;
                double gap = Math.max(1.1, cell * 0.036);
                double rad = Math.max(2.5, cell * 0.09);
                boolean alt = (r + c) % 2 == 0;
                int v = rng.nextInt(8) - 4;
                Color top = shiftColor(alt ? new Color(42, 33, 71) : new Color(34, 26, 60), v);
                Color bot = shiftColor(alt ? new Color(25, 19, 46) : new Color(20, 15, 38), v);

                RoundRectangle2D tile = new RoundRectangle2D.Double(
                        x + gap, y + gap, cell - gap * 2, cell - gap * 2, rad, rad);
                g.setPaint(new GradientPaint((float) x, (float) y, top, (float) x, (float) (y + cell), bot));
                g.fill(tile);

                // Crisp beveled border and recessed carved frame inside every temple tile.
                g.setStroke(new BasicStroke(0.95f));
                g.setColor(new Color(14, 9, 28, 165));
                g.draw(tile);
                g.setColor(new Color(172, 134, 240, 32));
                g.draw(new Line2D.Double(x + gap + 2, y + gap + 0.8, x + cell - gap - 2, y + gap + 0.8));

                double inner = Math.max(3, cell * 0.17);
                if (cell - inner * 2 >= 8) {
                    g.setStroke(new BasicStroke(0.85f));
                    g.setColor(new Color(150, 114, 218, alt ? 34 : 20));
                    g.draw(new RoundRectangle2D.Double(x + inner, y + inner, cell - inner * 2, cell - inner * 2, 2.5,
                            2.5));
                    if (alt && cell >= 30) {
                        double cx = x + cell * 0.5;
                        double cy = y + cell * 0.5;
                        double d = cell * 0.12;
                        Path2D.Double diamond = new Path2D.Double();
                        diamond.moveTo(cx, cy - d);
                        diamond.lineTo(cx + d, cy);
                        diamond.lineTo(cx, cy + d);
                        diamond.lineTo(cx - d, cy);
                        diamond.closePath();
                        g.setColor(new Color(60, 242, 255, 22));
                        g.draw(diamond);
                    }
                }
            }
        }
        // Faint glowing cyan inlaid dots at alternating tile corners.
        for (int r = 1; r < maze.height(); r++) {
            for (int c = 1; c < maze.width(); c++) {
                if ((r + c) % 2 != 0)
                    continue;
                double ix = c * cell;
                double iy = r * cell;
                double dr = Math.max(1.2, cell * 0.032);
                g.setColor(new Color(60, 242, 255, 36));
                g.fill(new Ellipse2D.Double(ix - dr * 2.2, iy - dr * 2.2, dr * 4.4, dr * 4.4));
                g.setColor(new Color(128, 248, 255, 78));
                g.fill(new Ellipse2D.Double(ix - dr, iy - dr, dr * 2, dr * 2));
            }
        }
    }

    private void paintLavaFloor(Graphics2D g, Maze maze, Area walls, Random rng) {
        int w = maze.width() * cell;
        int h = maze.height() * cell;
        // Glowing magma seam substrate peeking warmly between scorched basalt
        // flagstones (brighter near edges).
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.5, h * 0.5), (float) (Math.max(w, h) * 0.68),
                new float[] { 0f, 0.68f, 1f },
                new Color[] { new Color(76, 22, 10), new Color(128, 38, 12), new Color(218, 76, 20) }));
        g.fillRect(0, 0, w, h);

        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                double x = c * cell;
                double y = r * cell;
                double gap = Math.max(1.0, cell * 0.036);
                double rad = Math.max(3, cell * 0.14);
                int v = rng.nextInt(12) - 6;
                boolean nearWall = isWall(maze, r - 1, c) || isWall(maze, r + 1, c)
                        || isWall(maze, r, c - 1) || isWall(maze, r, c + 1);
                boolean onEdge = r == 0 || r == maze.height() - 1 || c == 0 || c == maze.width() - 1;
                Color top = shiftColor(nearWall ? new Color(56, 25, 21) : new Color(44, 21, 18), v);
                Color bot = shiftColor(new Color(24, 10, 9), v);

                RoundRectangle2D slab = new RoundRectangle2D.Double(
                        x + gap, y + gap, cell - gap * 2, cell - gap * 2, rad, rad);
                g.setPaint(new GradientPaint((float) x, (float) y, top, (float) x, (float) (y + cell), bot));
                g.fill(slab);

                // Warm rim heat glow strongest along maze perimeter and obsidian bases.
                g.setStroke(new BasicStroke(0.9f));
                g.setColor(new Color(255, 112, 42, onEdge ? 82 : (nearWall ? 48 : 22)));
                g.draw(slab);

                // Subtle ember micro-fissures inside select slabs.
                if (rng.nextDouble() < 0.24) {
                    drawCrack(g, x + cell * (0.20 + rng.nextDouble() * 0.60),
                            y + cell * (0.20 + rng.nextDouble() * 0.60),
                            cell * (0.26 + rng.nextDouble() * 0.22), rng,
                            new Color(255, 92, 28, 72), new Color(255, 198, 78, 40), 0.85f);
                }
            }
        }
    }

    private void paintStartRune(Graphics2D g, Cell start) {
        double cx = (start.col() + 0.5) * cell;
        double cy = (start.row() + 0.5) * cell;
        double r = cell * 0.31;
        float sw = (float) Math.max(1.1, cell * 0.026);
        g.setColor(Theme.alpha(Theme.TEXT_MUTED, 78));
        g.setStroke(new BasicStroke(sw));
        g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        double r2 = r * 0.62;
        g.setStroke(new BasicStroke(sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1,
                new float[] { (float) (cell * 0.05), (float) (cell * 0.06) }, 0));
        g.setColor(Theme.alpha(Theme.TEXT_MUTED, 54));
        g.draw(new Ellipse2D.Double(cx - r2, cy - r2, r2 * 2, r2 * 2));
        g.setStroke(new BasicStroke(sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Theme.alpha(Theme.TEXT_MUTED, 78));
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2;
            g.draw(new Line2D.Double(cx + Math.cos(a) * r * 1.08, cy + Math.sin(a) * r * 1.08,
                    cx + Math.cos(a) * r * 1.28, cy + Math.sin(a) * r * 1.28));
        }
    }

    /**
     * Soft drop shadow: the wall silhouette offset down-right, then
     * Gaussian-blurred.
     */
    private void paintWallShadow(BufferedImage target, Area walls, double scale, LevelTheme theme) {
        BufferedImage shadow = new BufferedImage(target.getWidth(), target.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D sg = shadow.createGraphics();
        Theme.quality(sg);
        sg.scale(scale, scale);
        sg.translate(pad, pad);
        Color tint = theme == LevelTheme.UNDERGROUND ? new Color(0, 0, 0, 205) : Theme.WALL_SHADOW;
        sg.setColor(tint);
        sg.fill(walls.createTransformedArea(AffineTransform.getTranslateInstance(cell * 0.10, cell * 0.19)));
        sg.dispose();

        int radius = (int) Theme.clamp(Math.round(cell * 0.14 * scale), 2, 8);
        shadow = blur(shadow, radius);

        Graphics2D tg = target.createGraphics();
        tg.drawImage(shadow, 0, 0, null);
        tg.dispose();
    }

    private static BufferedImage blur(BufferedImage src, int radius) {
        int size = radius * 2 + 1;
        float[] k = new float[size];
        double sigma = radius / 2.0;
        double sum = 0;
        for (int i = 0; i < size; i++) {
            double x = i - radius;
            k[i] = (float) Math.exp(-(x * x) / (2 * sigma * sigma));
            sum += k[i];
        }
        for (int i = 0; i < size; i++)
            k[i] /= (float) sum;
        ConvolveOp horizontal = new ConvolveOp(new Kernel(size, 1, k), ConvolveOp.EDGE_NO_OP, null);
        ConvolveOp vertical = new ConvolveOp(new Kernel(1, size, k), ConvolveOp.EDGE_NO_OP, null);
        return vertical.filter(horizontal.filter(src, null), null);
    }

    // ================================================================== WALLS
    private void paintWallLayer(Graphics2D g, Graphics2D glow, Maze maze, Area walls, LevelTheme theme, Random rng) {
        int w = maze.width() * cell;
        int h = maze.height() * cell;
        double depth = Math.max(4, Math.round(cell * 0.26));

        // Top face = wall silhouette minus the exposed lower front strip.
        Area top = new Area(walls);
        top.intersect(walls.createTransformedArea(AffineTransform.getTranslateInstance(0, -depth)));

        // 1. Stylized extruded front faces (wherever the cell directly below is open or
        // outside).
        paintWallFrontFaces(g, glow, maze, depth, theme, rng);

        // 2. Top face directional fill + per-theme procedural stylized detail clipped
        // strictly to top.
        g.setPaint(new GradientPaint(0, 0, Theme.WALL_TOP_LIGHT, w * 0.65f, h, Theme.WALL_TOP_DARK));
        g.fill(top);

        Shape oldClip = g.getClip();
        g.clip(top);
        if (theme == LevelTheme.SURFACE) {
            paintSurfaceWallTop(g, glow, maze, rng);
        } else if (theme == LevelTheme.UNDERGROUND) {
            paintUndergroundWallTop(g, glow, maze, top, rng);
        } else if (theme == LevelTheme.UNDERGROUND_CITY) {
            paintCityWallTop(g, glow, maze, rng);
        } else if (theme == LevelTheme.LAVA_ZONE) {
            Shape oldGlowClip = glow != null ? glow.getClip() : null;
            if (glow != null)
                glow.clip(top);
            paintLavaWallTop(g, glow, maze, rng);
            if (glow != null)
                glow.setClip(oldGlowClip);
        } else {
            paintClassicWallTop(g, maze, w, rng);
        }
        g.setClip(oldClip);

        // 3. Soft inner bevel highlight facing upper-left light + crisp ledge lip along
        // front fold.
        double rim = Math.max(1.5, cell * 0.055);
        Area topRim = new Area(top);
        topRim.subtract(top.createTransformedArea(AffineTransform.getTranslateInstance(0, rim)));
        g.setColor(Theme.WALL_RIM);
        g.fill(topRim);

        Area leftRim = new Area(top);
        leftRim.subtract(top.createTransformedArea(AffineTransform.getTranslateInstance(rim * 0.85, 0)));
        g.setColor(Theme.alpha(Theme.WALL_RIM, 62));
        g.fill(leftRim);

        Area rightShade = new Area(top);
        rightShade.subtract(top.createTransformedArea(AffineTransform.getTranslateInstance(-rim * 0.7, 0)));
        g.setColor(new Color(0, 0, 0, 52));
        g.fill(rightShade);

        // Draped scalloped overhanging grass edge along exposed front lips on Surface
        // levels.
        if (theme == LevelTheme.SURFACE) {
            paintGrassOverhang(g, maze, depth, rng);
        } else {
            Area lip = new Area(top);
            lip.subtract(
                    top.createTransformedArea(AffineTransform.getTranslateInstance(0, -Math.max(1.4, cell * 0.028))));
            g.setColor(theme == LevelTheme.LAVA_ZONE ? new Color(255, 162, 92, 72) : new Color(255, 255, 255, 42));
            g.fill(lip);
        }

        // 4. Clean stylized cartoon-realistic contour outline so walls pop strongly off
        // the floor.
        g.setStroke(new BasicStroke((float) Theme.clamp(cell * 0.032, 1.3, 2.2), BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND));
        g.setColor(Theme.WALL_OUTLINE);
        g.draw(walls);
    }

    private void paintWallFrontFaces(Graphics2D g, Graphics2D glow, Maze maze, double depth, LevelTheme theme,
            Random rng) {
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                if (!isWall(maze, r, c))
                    continue;
                if (isWall(maze, r + 1, c))
                    continue;
                double x = c * cell;
                double y = (r + 1) * cell - depth;
                Rectangle2D.Double face = new Rectangle2D.Double(x, y, cell, depth);
                g.setPaint(new GradientPaint(0, (float) y, Theme.WALL_FACE_TOP, 0, (float) (y + depth),
                        Theme.WALL_FACE_BOTTOM));
                g.fill(face);

                if (theme == LevelTheme.SURFACE) {
                    // Stratified clay band + embedded small earthen pebbles.
                    g.setColor(new Color(52, 33, 20, 62));
                    g.fill(new Rectangle2D.Double(x, y + depth * 0.56, cell, depth * 0.44));
                    g.setColor(new Color(158, 114, 78, 45));
                    g.draw(new Line2D.Double(x, y + depth * 0.55, x + cell, y + depth * 0.55));
                    int count = 2 + rng.nextInt(2);
                    for (int i = 0; i < count; i++) {
                        double pw = Math.max(2.4, cell * (0.09 + rng.nextDouble() * 0.08));
                        double ph = Math.min(depth * 0.34, pw * 0.62);
                        double px = x + cell * (0.10 + rng.nextDouble() * 0.72);
                        double py = y + depth * (0.40 + rng.nextDouble() * 0.36);
                        g.setColor(new Color(38, 24, 15, 115));
                        g.fill(new Ellipse2D.Double(px, py + 0.8, pw, ph));
                        g.setColor(rng.nextBoolean() ? new Color(138, 128, 112, 165) : new Color(112, 82, 58, 165));
                        g.fill(new Ellipse2D.Double(px, py, pw, ph));
                    }
                } else if (theme == LevelTheme.UNDERGROUND) {
                    // Chiseled sedimentary strata + faceted shadow segments.
                    g.setColor(new Color(14, 17, 23, 95));
                    g.draw(new Line2D.Double(x, y + depth * 0.45, x + cell, y + depth * 0.52));
                    g.setColor(new Color(168, 182, 204, 24));
                    g.draw(new Line2D.Double(x, y + depth * 0.45 + 1, x + cell, y + depth * 0.52 + 1));
                    double split = x + cell * (0.28 + rng.nextDouble() * 0.44);
                    g.setColor(new Color(0, 0, 0, 42));
                    g.fill(new Rectangle2D.Double(split, y, x + cell - split, depth));
                    g.setColor(new Color(10, 12, 17, 130));
                    g.draw(new Line2D.Double(split, y, split - cell * 0.05, y + depth));
                } else if (theme == LevelTheme.UNDERGROUND_CITY) {
                    // Molded cornice shadow + faint neon conduit strip + alternating mini sconce
                    // lamp.
                    g.setColor(new Color(14, 8, 28, 130));
                    g.fill(new Rectangle2D.Double(x, y, cell, depth * 0.24));
                    double jx = x + cell * ((r % 2 == 0) ? 0.5 : 0.25);
                    g.draw(new Line2D.Double(jx, y + depth * 0.24, jx, y + depth));
                    double stripY = y + depth * 0.54;
                    g.setStroke(new BasicStroke((float) Math.max(1.2, depth * 0.14)));
                    g.setColor(new Color(44, 218, 244, 110));
                    g.draw(new Line2D.Double(x + 1, stripY, x + cell - 1, stripY));
                    if ((r + c) % 2 == 0 && cell >= 24) {
                        double lx = x + cell * 0.5;
                        double lw = Math.max(5, cell * 0.22);
                        double lh = Math.max(2.6, depth * 0.28);
                        g.setColor(new Color(196, 253, 255, 225));
                        g.fill(new RoundRectangle2D.Double(lx - lw / 2, stripY - lh / 2, lw, lh, lh, lh));
                        if (glow != null) {
                            float gr = (float) (cell * 0.58);
                            glow.setPaint(new RadialGradientPaint(new Point2D.Double(lx, stripY + depth * 0.35), gr,
                                    new float[] { 0f, 0.45f, 1f },
                                    new Color[] { new Color(60, 242, 255, 76), new Color(60, 242, 255, 20),
                                            new Color(60, 242, 255, 0) }));
                            glow.fill(
                                    new Ellipse2D.Double(lx - gr, stripY + depth * 0.35 - gr * 0.7, gr * 2, gr * 1.4));
                        }
                    }
                } else if (theme == LevelTheme.LAVA_ZONE) {
                    // Obsidian glassy facet + warm reflected magma glow rising from bottom floor.
                    g.setPaint(new GradientPaint(0, (float) (y + depth * 0.35), new Color(255, 86, 24, 0),
                            0, (float) (y + depth), new Color(255, 92, 26, 98)));
                    g.fill(face);
                    double fx = x + cell * (0.25 + rng.nextDouble() * 0.50);
                    Path2D.Double facet = new Path2D.Double();
                    facet.moveTo(x, y);
                    facet.lineTo(fx, y);
                    facet.lineTo(fx - cell * 0.08, y + depth);
                    facet.lineTo(x, y + depth);
                    facet.closePath();
                    g.setColor(new Color(255, 215, 210, 14));
                    g.fill(facet);
                    if (rng.nextDouble() < 0.55) {
                        Path2D.Double vein = new Path2D.Double();
                        vein.moveTo(fx, y + 1);
                        vein.lineTo(fx - cell * 0.04, y + depth * 0.52);
                        vein.lineTo(fx + cell * 0.03, y + depth - 1);
                        drawMagmaStroke(g, glow, vein, Math.max(0.9, cell * 0.022));
                    }
                } else {
                    g.setColor(Theme.alpha(Theme.WALL_MORTAR, 90));
                    double mx = x + cell * ((r % 2 == 0) ? 0.5 : 0.0);
                    g.draw(new Line2D.Double(mx, y + 1, mx, y + depth - 1));
                }

                // Bottom seam grounding the front face against open floor.
                g.setStroke(new BasicStroke(1.1f));
                g.setColor(new Color(0, 0, 0, 115));
                g.draw(new Line2D.Double(x, y + depth - 0.5, x + cell, y + depth - 0.5));
            }
        }
    }

    private void paintSurfaceWallTop(Graphics2D g, Graphics2D glow, Maze maze, Random rng) {
        int w = maze.width() * cell;
        int h = maze.height() * cell;
        // Soft sunlit dappled turf patches for hand-painted meadow depth.
        for (int i = 0; i < maze.width() * maze.height() * 4; i++) {
            double bx = rng.nextDouble() * w;
            double by = rng.nextDouble() * h;
            double rx = cell * (0.18 + rng.nextDouble() * 0.34);
            double ry = cell * (0.14 + rng.nextDouble() * 0.26);
            Color c = rng.nextBoolean() ? new Color(164, 224, 108, 28) : new Color(34, 68, 26, 30);
            g.setColor(c);
            g.fill(new Ellipse2D.Double(bx - rx, by - ry, rx * 2, ry * 2));
        }

        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                if (!isWall(maze, r, c))
                    continue;
                double x = c * cell;
                double y = r * cell;
                double usableH = isWall(maze, r + 1, c) ? cell : cell * 0.70;

                // Stylized grass blade tufts scattered across each turf tile.
                int tufts = Math.max(2, cell / 22);
                for (int i = 0; i < tufts; i++) {
                    double tx = x + cell * (0.16 + rng.nextDouble() * 0.68);
                    double ty = y + usableH * (0.28 + rng.nextDouble() * 0.60);
                    drawGrassTuft(g, tx, ty, cell * (0.09 + rng.nextDouble() * 0.045), 0.95);
                }

                // Stylized mossy boulders nestled on selected grass wall tiles.
                if (rng.nextDouble() < 0.30 && usableH >= 18) {
                    double rw = cell * (0.28 + rng.nextDouble() * 0.16);
                    double rh = Math.min(usableH * 0.52, rw * 0.72);
                    double rx = x + (cell - rw) * (0.25 + rng.nextDouble() * 0.5);
                    double ry = y + (usableH - rh) * (0.28 + rng.nextDouble() * 0.45);
                    drawMossyBoulder(g, rx, ry, rw, rh);
                } else if (rng.nextDouble() < 0.24 && cell >= 28) {
                    // Tiny meadow wildflower accent speck (cream or pale daisy yellow).
                    double fx = x + cell * (0.20 + rng.nextDouble() * 0.60);
                    double fy = y + usableH * (0.22 + rng.nextDouble() * 0.54);
                    double fr = Math.max(1.4, cell * 0.030);
                    g.setColor(new Color(40, 74, 28, 120));
                    g.fill(new Ellipse2D.Double(fx - fr, fy - fr + 1, fr * 2, fr * 2));
                    g.setColor(rng.nextBoolean() ? new Color(255, 248, 214, 220) : new Color(255, 224, 118, 215));
                    g.fill(new Ellipse2D.Double(fx - fr, fy - fr, fr * 2, fr * 2));
                }
            }
        }
        if (glow != null) {
            // Very gentle warm sunlit shimmer drifting from the upper-left corner.
            float gr = (float) (Math.max(w, h) * 0.55);
            glow.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.18, h * 0.12), gr,
                    new float[] { 0f, 1f },
                    new Color[] { new Color(220, 255, 168, 26), new Color(220, 255, 168, 0) }));
            glow.fillRect(0, 0, w, h);
        }
    }

    private static void drawGrassTuft(Graphics2D g, double bx, double by, double h, double alpha) {
        int a = (int) (255 * alpha);
        float sw = (float) Math.max(1.1, h * 0.21);
        g.setStroke(new BasicStroke(sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double[] lean = { -0.58, 0.06, 0.62 };
        double[] mult = { 0.82, 1.08, 0.78 };
        for (int i = 0; i < 3; i++) {
            double bh = h * mult[i];
            QuadCurve2D.Double blade = new QuadCurve2D.Double(
                    bx + (i - 1) * sw * 0.55, by,
                    bx + lean[i] * h * 0.45, by - bh * 0.58,
                    bx + lean[i] * h, by - bh);
            g.setColor(new Color(34, 68, 25, (int) (a * 0.72)));
            g.draw(new Line2D.Double(bx + (i - 1) * sw * 0.55, by + 0.7, bx + lean[i] * h, by - bh + 0.9));
            g.setColor(i == 1 ? new Color(172, 228, 108, a) : new Color(124, 188, 78, a));
            g.draw(blade);
        }
    }

    private static void drawMossyBoulder(Graphics2D g, double x, double y, double w, double h) {
        g.setColor(new Color(24, 48, 18, 105));
        g.fill(new Ellipse2D.Double(x + 1.0, y + h * 0.22, w, h * 0.88));
        Ellipse2D.Double rock = new Ellipse2D.Double(x, y, w, h);
        g.setPaint(new GradientPaint((float) x, (float) y, new Color(158, 166, 158),
                (float) x, (float) (y + h), new Color(84, 92, 88)));
        g.fill(rock);
        // Velvety moss draped on upper-left crown of the rock.
        Shape old = g.getClip();
        g.clip(rock);
        g.setPaint(new GradientPaint((float) x, (float) y, new Color(138, 206, 86),
                (float) x, (float) (y + h * 0.55), new Color(68, 122, 42)));
        g.fill(new Ellipse2D.Double(x - w * 0.12, y - h * 0.22, w * 0.92, h * 0.72));
        g.setColor(new Color(224, 248, 186, 130));
        g.fill(new Ellipse2D.Double(x + w * 0.16, y + h * 0.10, w * 0.36, h * 0.20));
        g.setClip(old);
        g.setStroke(new BasicStroke(1.05f));
        g.setColor(new Color(28, 42, 24, 165));
        g.draw(rock);
    }

    private void paintGrassOverhang(Graphics2D g, Maze maze, double depth, Random rng) {
        double drop = Math.max(2.6, depth * 0.30);
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                if (!isWall(maze, r, c) || isWall(maze, r + 1, c))
                    continue;
                double x = c * cell;
                double lipY = (r + 1) * cell - depth;
                int lobes = Math.max(3, Math.min(5, cell / 18 + 2));
                double lw = cell / (double) lobes;

                Path2D.Double scallop = new Path2D.Double();
                scallop.moveTo(x, lipY - 1.2);
                for (int i = 0; i < lobes; i++) {
                    double lx = x + i * lw;
                    double sag = drop * (0.72 + ((i + r + c) % 2) * 0.36 + rng.nextDouble() * 0.16);
                    scallop.quadTo(lx + lw * 0.5, lipY + sag, lx + lw, lipY + drop * 0.22);
                }
                scallop.lineTo(x + cell, lipY - 1.2);
                scallop.closePath();

                AffineTransform old = g.getTransform();
                g.translate(0, 1.8);
                g.setColor(new Color(28, 16, 8, 120));
                g.fill(scallop);
                g.setTransform(old);
                g.setPaint(new GradientPaint(0, (float) (lipY - 1), new Color(116, 180, 76),
                        0, (float) (lipY + drop), new Color(64, 114, 42)));
                g.fill(scallop);
                g.setStroke(new BasicStroke(0.95f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(186, 236, 136, 110));
                g.draw(new Line2D.Double(x + 0.5, lipY - 0.3, x + cell - 0.5, lipY - 0.3));
            }
        }
    }

    private void paintUndergroundWallTop(Graphics2D g, Graphics2D glow, Maze maze, Area top, Random rng) {
        int w = maze.width() * cell;
        double half = cell / 2.0;
        // Layered irregular rock slabs with subtle tonal relief.
        for (int row2 = 0; row2 < maze.height() * 2; row2++) {
            double shift = (row2 % 2 == 0) ? 0 : -half * 0.8;
            for (double bx = shift; bx < w; bx += cell) {
                int tone = rng.nextInt(30) - 15;
                g.setColor(tone > 0 ? new Color(208, 222, 244, tone) : new Color(6, 9, 14, -tone * 2));
                g.fill(new RoundRectangle2D.Double(bx + 1, row2 * half + 1, cell - 2, half - 2, 5, 5));
            }
        }

        // Stepped concentric plateau highlight suggesting terraced carved cave
        // ceiling/rock.
        double step = Math.max(3, cell * 0.14);
        Area inner = new Area(top);
        inner.intersect(top.createTransformedArea(AffineTransform.getTranslateInstance(step, 0)));
        inner.intersect(top.createTransformedArea(AffineTransform.getTranslateInstance(-step, 0)));
        inner.intersect(top.createTransformedArea(AffineTransform.getTranslateInstance(0, step)));
        inner.intersect(top.createTransformedArea(AffineTransform.getTranslateInstance(0, -step)));
        g.setColor(new Color(168, 184, 208, 26));
        g.fill(inner);
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(new Color(10, 13, 20, 88));
        g.draw(inner);

        // Organic branching fissures & occasional tiny blue cave crystal glints.
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                if (!isWall(maze, r, c))
                    continue;
                double x = c * cell;
                double y = r * cell;
                if (rng.nextDouble() < 0.72) {
                    drawCrack(g, x + cell * (0.18 + rng.nextDouble() * 0.64),
                            y + cell * (0.14 + rng.nextDouble() * 0.52),
                            cell * (0.34 + rng.nextDouble() * 0.28), rng,
                            new Color(10, 13, 19, 165), new Color(196, 210, 232, 54),
                            (float) Math.max(1.0, cell * 0.022));
                }
                if (rng.nextDouble() < 0.17 && cell >= 24) {
                    double cx = x + cell * (0.24 + rng.nextDouble() * 0.52);
                    double cy = y + cell * (0.20 + rng.nextDouble() * 0.42);
                    double cs = Math.max(2.4, cell * 0.075);
                    drawCrystalCluster(g, glow, cx, cy, cs);
                }
            }
        }
        paintSpeckles(g, maze, rng, 11, 24);
    }

    private static void drawCrystalCluster(Graphics2D g, Graphics2D glow, double cx, double cy, double s) {
        if (glow != null) {
            float gr = (float) (s * 4.2);
            glow.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), gr,
                    new float[] { 0f, 1f },
                    new Color[] { new Color(108, 196, 255, 88), new Color(108, 196, 255, 0) }));
            glow.fill(new Ellipse2D.Double(cx - gr, cy - gr, gr * 2, gr * 2));
        }
        double[][] shards = { { -0.5, 0.1, -0.35, -0.85 }, { 0.0, 0.15, 0.08, -1.15 }, { 0.45, 0.1, 0.62, -0.65 } };
        for (double[] sh : shards) {
            Path2D.Double p = new Path2D.Double();
            p.moveTo(cx + sh[0] * s - s * 0.24, cy + sh[1] * s);
            p.lineTo(cx + sh[2] * s, cy + sh[3] * s);
            p.lineTo(cx + sh[0] * s + s * 0.24, cy + sh[1] * s);
            p.closePath();
            g.setColor(new Color(138, 216, 255, 220));
            g.fill(p);
            g.setStroke(new BasicStroke(0.75f));
            g.setColor(new Color(230, 248, 255, 180));
            g.draw(p);
        }
    }

    private void paintCityWallTop(Graphics2D g, Graphics2D glow, Maze maze, Random rng) {
        int w = maze.width() * cell;
        double half = cell / 2.0;
        // Carved beveled running-bond masonry bricks.
        for (int row2 = 0; row2 < maze.height() * 2; row2++) {
            double shift = (row2 % 2 == 0) ? 0 : -half;
            double by = row2 * half;
            for (double bx = shift; bx < w; bx += cell) {
                int tone = rng.nextInt(22) - 11;
                RoundRectangle2D brick = new RoundRectangle2D.Double(bx + 1.4, by + 1.4, cell - 2.8, half - 2.8, 3.2,
                        3.2);
                Color hi = shiftColor(new Color(118, 92, 164, 110), tone);
                Color lo = shiftColor(new Color(44, 30, 76, 130), tone);
                g.setPaint(new GradientPaint((float) bx, (float) by, hi, (float) bx, (float) (by + half), lo));
                g.fill(brick);
                g.setStroke(new BasicStroke(0.95f));
                g.setColor(new Color(18, 10, 38, 155));
                g.draw(brick);
                g.setColor(new Color(214, 166, 255, 58));
                g.draw(new Line2D.Double(bx + 3, by + 2.2, bx + cell - 3, by + 2.2));

                // Delicate engraved inner border motif on alternating carved bricks.
                if (rng.nextDouble() < 0.35 && half >= 15) {
                    double padX = Math.max(4, cell * 0.16);
                    double padY = Math.max(3.5, half * 0.24);
                    g.setStroke(new BasicStroke(0.8f));
                    g.setColor(new Color(26, 16, 52, 125));
                    g.draw(new Rectangle2D.Double(bx + padX, by + padY, cell - padX * 2, half - padY * 2));
                }
            }
        }

        // Subtle luminous neon cyan inlaid conduit lines threading through the ancient
        // masonry.
        g.setStroke(
                new BasicStroke((float) Math.max(1.1, cell * 0.026), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                if (!isWall(maze, r, c))
                    continue;
                double cx = (c + 0.5) * cell;
                double cy = (r + (isWall(maze, r + 1, c) ? 0.5 : 0.36)) * cell;
                boolean drew = false;
                if (isWall(maze, r, c + 1)) {
                    double nx = (c + 1.5) * cell;
                    double ny = (r + (isWall(maze, r + 1, c + 1) ? 0.5 : 0.36)) * cell;
                    if (Math.abs(cy - ny) < 1) {
                        drawNeonLine(g, glow, cx, cy, nx, ny);
                        drew = true;
                    }
                }
                if (isWall(maze, r + 1, c)) {
                    double ny = (r + 1 + (isWall(maze, r + 2, c) ? 0.5 : 0.36)) * cell;
                    drawNeonLine(g, glow, cx, cy, cx, ny);
                    drew = true;
                }
                if (!drew || (r + c) % 3 == 0) {
                    double nr = Math.max(1.8, cell * 0.052);
                    g.setColor(new Color(88, 244, 255, 165));
                    g.fill(new Ellipse2D.Double(cx - nr, cy - nr, nr * 2, nr * 2));
                    if (glow != null) {
                        float gr = (float) (nr * 4.6);
                        glow.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), gr,
                                new float[] { 0f, 1f },
                                new Color[] { new Color(60, 242, 255, 92), new Color(60, 242, 255, 0) }));
                        glow.fill(new Ellipse2D.Double(cx - gr, cy - gr, gr * 2, gr * 2));
                    }
                }
            }
        }
        paintSpeckles(g, maze, rng, 10, 18);
    }

    private void drawNeonLine(Graphics2D g, Graphics2D glow, double x1, double y1, double x2, double y2) {
        Line2D.Double line = new Line2D.Double(x1, y1, x2, y2);
        g.setStroke(new BasicStroke((float) Math.max(3.2, cell * 0.08), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(40, 224, 248, 34));
        g.draw(line);
        g.setStroke(
                new BasicStroke((float) Math.max(1.1, cell * 0.025), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(118, 246, 255, 118));
        g.draw(line);
        if (glow != null) {
            glow.setStroke(
                    new BasicStroke((float) Math.max(4.5, cell * 0.13), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            glow.setColor(new Color(60, 242, 255, 42));
            glow.draw(line);
        }
    }

    private void paintLavaWallTop(Graphics2D g, Graphics2D glow, Maze maze, Random rng) {
        int w = maze.width() * cell;
        double half = cell / 2.0;
        // Chiseled glossy dark obsidian plates with crisp angled volcanic glass
        // speculars.
        for (int row2 = 0; row2 < maze.height() * 2; row2++) {
            double shift = (row2 % 2 == 0) ? 0 : -half;
            double by = row2 * half;
            for (double bx = shift; bx < w; bx += cell) {
                int tone = rng.nextInt(24) - 12;
                RoundRectangle2D plate = new RoundRectangle2D.Double(bx + 1.2, by + 1.2, cell - 2.4, half - 2.4, 3.0,
                        3.0);
                g.setPaint(new GradientPaint((float) bx, (float) by,
                        shiftColor(new Color(98, 78, 86, 110), tone),
                        (float) (bx + cell), (float) (by + half),
                        shiftColor(new Color(28, 18, 22, 160), tone)));
                g.fill(plate);
                // Diagonal volcanic glass gleam.
                if (rng.nextDouble() < 0.42) {
                    Path2D.Double sheen = new Path2D.Double();
                    sheen.moveTo(bx + cell * 0.15, by + 1.8);
                    sheen.lineTo(bx + cell * 0.48, by + 1.8);
                    sheen.lineTo(bx + cell * 0.28, by + half - 1.8);
                    sheen.lineTo(bx + cell * 0.08, by + half - 1.8);
                    sheen.closePath();
                    g.setColor(new Color(255, 220, 210, 18));
                    g.fill(sheen);
                }
                g.setStroke(new BasicStroke(0.95f));
                g.setColor(new Color(14, 4, 4, 175));
                g.draw(plate);
            }
        }

        // Organic meandering magma fissures spanning across neighboring obsidian
        // blocks.
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                if (!isWall(maze, r, c))
                    continue;
                double x = c * cell;
                double y = r * cell;
                double roll = rng.nextDouble();
                if (roll < 0.44) {
                    // Continuous jagged molten crack stretching across 1–1.7 cells.
                    Path2D.Double vein = new Path2D.Double();
                    double px = x + rng.nextDouble() * cell * 0.45;
                    double py = y + rng.nextDouble() * cell * 0.65;
                    vein.moveTo(px, py);
                    double angle = (rng.nextDouble() - 0.5) * Math.PI * 1.4;
                    int segs = 4 + rng.nextInt(2);
                    double segLen = cell * (0.24 + rng.nextDouble() * 0.14);
                    for (int s = 0; s < segs; s++) {
                        angle += (rng.nextDouble() - 0.5) * 1.15;
                        px += Math.cos(angle) * segLen;
                        py += Math.sin(angle) * segLen;
                        vein.lineTo(px, py);
                        if (s == 1 && rng.nextDouble() < 0.55) {
                            double ba = angle + (rng.nextBoolean() ? 0.85 : -0.85);
                            double bx = px + Math.cos(ba) * segLen * 0.9;
                            double by = py + Math.sin(ba) * segLen * 0.9;
                            vein.moveTo(px, py);
                            vein.lineTo(bx, by);
                            vein.moveTo(px, py);
                        }
                    }
                    drawMagmaStroke(g, glow, vein, Math.max(0.85, cell * 0.022));
                } else if (roll < 0.78) {
                    // Hairline cooling dark ember seam for surface variation without clutter.
                    drawCrack(g, x + cell * (0.15 + rng.nextDouble() * 0.7), y + cell * (0.12 + rng.nextDouble() * 0.6),
                            cell * 0.42, rng,
                            new Color(185, 52, 16, 115), new Color(255, 166, 98, 42), 0.9f);
                }
            }
        }
        paintSpeckles(g, maze, rng, 10, 26);
    }

    private static void drawMagmaStroke(Graphics2D g, Graphics2D glow, Shape path, double coreW) {
        int cap = BasicStroke.CAP_ROUND;
        int join = BasicStroke.JOIN_ROUND;
        g.setStroke(new BasicStroke((float) (coreW * 4.4), cap, join));
        g.setColor(new Color(205, 36, 10, 62));
        g.draw(path);
        g.setStroke(new BasicStroke((float) (coreW * 2.3), cap, join));
        g.setColor(new Color(255, 98, 24, 155));
        g.draw(path);
        g.setStroke(new BasicStroke((float) coreW, cap, join));
        g.setColor(new Color(255, 224, 112, 228));
        g.draw(path);
        if (glow != null) {
            glow.setStroke(new BasicStroke((float) (coreW * 6.5), cap, join));
            glow.setColor(new Color(255, 76, 18, 56));
            glow.draw(path);
            glow.setStroke(new BasicStroke((float) (coreW * 1.4), cap, join));
            glow.setColor(new Color(255, 238, 156, 115));
            glow.draw(path);
        }
    }

    private void paintClassicWallTop(Graphics2D g, Maze maze, int w, Random rng) {
        double half = cell / 2.0;
        for (int row2 = 0; row2 < maze.height() * 2; row2++) {
            double shift = (row2 % 2 == 0) ? 0 : -half;
            for (double bx = shift; bx < w; bx += cell) {
                int tone = rng.nextInt(26) - 13;
                g.setColor(tone > 0 ? new Color(255, 255, 255, tone) : new Color(0, 0, 0, -tone * 2));
                g.fill(new Rectangle2D.Double(bx, row2 * half, cell, half));
            }
        }
        g.setStroke(new BasicStroke(1f));
        for (int row2 = 0; row2 <= maze.height() * 2; row2++) {
            double y = row2 * cell / 2.0;
            g.setColor(Theme.WALL_MORTAR);
            g.draw(new Line2D.Double(0, y, w, y));
            g.setColor(new Color(255, 255, 255, 16));
            g.draw(new Line2D.Double(0, y + 1, w, y + 1));
            double shift = (row2 % 2 == 0) ? 0 : cell / 2.0;
            for (double x = shift; x <= w; x += cell) {
                g.setColor(Theme.WALL_MORTAR);
                g.draw(new Line2D.Double(x, y, x, y + cell / 2.0));
                g.setColor(new Color(255, 255, 255, 12));
                g.draw(new Line2D.Double(x + 1, y + 1, x + 1, y + cell / 2.0));
            }
        }
        paintSpeckles(g, maze, rng, 12, 22);
    }

    private void paintSpeckles(Graphics2D g, Maze maze, Random rng, int lightAlpha, int darkAlpha) {
        int specks = Math.max(5, cell * cell / 52);
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                if (!isWall(maze, r, c))
                    continue;
                for (int i = 0; i < specks; i++) {
                    double sx = c * cell + rng.nextDouble() * cell;
                    double sy = r * cell + rng.nextDouble() * cell;
                    double s = 0.8 + rng.nextDouble() * 1.4;
                    g.setColor(
                            rng.nextBoolean() ? new Color(255, 255, 255, lightAlpha) : new Color(0, 0, 0, darkAlpha));
                    g.fill(new Ellipse2D.Double(sx, sy, s, s));
                }
            }
        }
    }

    private static void drawCrack(Graphics2D g, double sx, double sy, double len, Random rng,
            Color dark, Color highlight, float strokeW) {
        double angle = rng.nextDouble() * Math.PI * 2;
        double mx = sx + Math.cos(angle) * len * 0.48;
        double my = sy + Math.sin(angle) * len * 0.48;
        double angle2 = angle + (rng.nextDouble() - 0.5) * 1.1;
        double ex = mx + Math.cos(angle2) * len * 0.52;
        double ey = my + Math.sin(angle2) * len * 0.52;

        Path2D.Double p = new Path2D.Double();
        p.moveTo(sx, sy);
        p.lineTo(mx, my);
        p.lineTo(ex, ey);
        if (rng.nextDouble() < 0.5) {
            double ba = angle + (rng.nextBoolean() ? 0.75 : -0.75);
            p.moveTo(mx, my);
            p.lineTo(mx + Math.cos(ba) * len * 0.34, my + Math.sin(ba) * len * 0.34);
        }
        g.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        AffineTransform old = g.getTransform();
        g.translate(0.7, 0.8);
        g.setColor(highlight);
        g.draw(p);
        g.setTransform(old);
        g.setColor(dark);
        g.draw(p);
    }

    private static Color shiftColor(Color c, int delta) {
        return new Color(
                Theme.clamp(c.getRed() + delta, 0, 255),
                Theme.clamp(c.getGreen() + delta, 0, 255),
                Theme.clamp(c.getBlue() + delta, 0, 255),
                c.getAlpha());
    }

    // ------------------------------------------------------------------ cached
    // themed exit door / treasure chest
    private void buildExitSprites(GraphicsConfiguration gc, LevelTheme theme, double scale) {
        exitDoorSize = Math.max(18, (int) Math.ceil(cell * (finalLevelExit ? 1.18 : 1.12)));
        exitGlowSize = Math.max(32, (int) Math.ceil(cell * (finalLevelExit ? 2.55 : 2.2)));

        int gw = (int) Math.ceil(exitGlowSize * scale);
        exitGlowSprite = Theme.compatibleImage(gc, gw, gw, Transparency.TRANSLUCENT);
        Graphics2D gg = exitGlowSprite.createGraphics();
        Theme.quality(gg);
        gg.scale(scale, scale);
        float hr = exitGlowSize * 0.5f;
        Color halo = finalLevelExit ? new Color(255, 218, 86)
                : (theme == LevelTheme.LAVA_ZONE ? new Color(255, 138, 44) : Theme.ACCENT);
        int coreAlpha = finalLevelExit ? 152 : 118;
        gg.setPaint(new RadialGradientPaint(new Point2D.Double(hr, hr), hr, new float[] { 0f, 0.45f, 1f },
                new Color[] { Theme.alpha(halo, coreAlpha), Theme.alpha(halo, 44), Theme.alpha(halo, 0) }));
        gg.fill(new Ellipse2D.Double(0, 0, exitGlowSize, exitGlowSize));
        gg.dispose();

        int dw = (int) Math.ceil(exitDoorSize * scale);
        exitDoorSprite = Theme.compatibleImage(gc, dw, dw, Transparency.TRANSLUCENT);
        Graphics2D dg = exitDoorSprite.createGraphics();
        Theme.quality(dg);
        dg.scale(scale, scale);
        if (finalLevelExit) {
            paintTreasureChest(dg, exitDoorSize * 0.5, exitDoorSize * 0.56, cell, false);
        } else {
            paintExitDoorArt(dg, exitDoorSize * 0.5, exitDoorSize * 0.54, cell, theme);
        }
        dg.dispose();
    }

    /**
     * Menggambar peti harta karun bergaya cartoon realistis (tertutup berkilau di
     * papan level terakhir,
     * atau terbuka penuh koin & 4 permata zona di layar {@link EndingPanel}).
     * Dipanggil sekali saat cache.
     */
    static void paintTreasureChest(Graphics2D g, double cx, double cy, double s, boolean open) {
        float sw = (float) Theme.clamp(s * 0.028, 1.0, 2.8);
        BasicStroke outline = new BasicStroke(sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        Color ink = new Color(36, 20, 10, 238);
        Color woodLight = new Color(178, 108, 48);
        Color woodMid = new Color(132, 74, 28);
        Color woodDark = new Color(76, 40, 15);
        Color goldBright = new Color(255, 242, 156);
        Color goldMid = new Color(244, 184, 46);
        Color goldDeep = new Color(164, 102, 16);

        double bw = s * 0.78;
        double bh = s * (open ? 0.38 : 0.36);
        double bx = cx - bw * 0.5;
        double by = cy - bh * 0.14;
        double rad = Math.max(3, s * 0.075);

        // Bayangan lembut & pantulan emas hangat di bawah peti.
        g.setColor(new Color(0, 0, 0, 128));
        g.fill(new Ellipse2D.Double(cx - bw * 0.58, by + bh - s * 0.06, bw * 1.16, s * 0.19));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, by + bh * 0.25), (float) (bw * 0.72),
                new float[] { 0f, 1f },
                new Color[] { new Color(255, 224, 96, open ? 115 : 65), new Color(255, 200, 60, 0) }));
        g.fill(new Ellipse2D.Double(cx - bw * 0.72, by - bh * 0.45, bw * 1.44, bh * 1.55));

        double strapW = bw * 0.115;
        double s1 = bx + bw * 0.16;
        double s2 = bx + bw * 0.84 - strapW;

        if (open) {
            // Tutup peti melengkung terbuka ke belakang.
            double lidW = bw * 0.96;
            double lidH = s * 0.34;
            double lx = cx - lidW * 0.5;
            double ly = by - lidH + s * 0.05;
            RoundRectangle2D.Double lidOuter = new RoundRectangle2D.Double(lx, ly, lidW, lidH, lidW * 0.24,
                    lidH * 0.78);
            g.setPaint(new GradientPaint(0, (float) ly, woodMid, 0, (float) (ly + lidH), new Color(46, 23, 9)));
            g.fill(lidOuter);

            // Bingkai emas di sisi dalam tutup terbuka.
            double trim = Math.max(3, s * 0.048);
            RoundRectangle2D.Double lidInner = new RoundRectangle2D.Double(
                    lx + trim, ly + trim, lidW - trim * 2, lidH - trim * 1.5, lidW * 0.18, lidH * 0.6);
            g.setColor(new Color(52, 26, 10));
            g.fill(lidInner);
            g.setStroke(new BasicStroke((float) trim, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(goldMid);
            g.draw(lidOuter);
            g.setStroke(outline);
            g.setColor(ink);
            g.draw(lidOuter);
            g.draw(lidInner);

            // Tumpukan koin emas meluap keluar dari peti.
            double[][] coins = {
                    { -0.32, -0.02, 0.11 }, { -0.20, -0.08, 0.12 }, { -0.07, -0.13, 0.13 },
                    { 0.07, -0.12, 0.13 }, { 0.21, -0.07, 0.12 }, { 0.32, -0.01, 0.10 },
                    { -0.26, 0.03, 0.11 }, { -0.13, -0.02, 0.12 }, { 0.0, -0.05, 0.13 },
                    { 0.14, -0.02, 0.12 }, { 0.26, 0.03, 0.11 }
            };
            for (double[] c : coins) {
                double mx = cx + c[0] * bw;
                double my = by + c[1] * s;
                double mr = c[2] * s;
                Ellipse2D.Double coin = new Ellipse2D.Double(mx - mr, my - mr * 0.72, mr * 2, mr * 1.44);
                g.setPaint(
                        new RadialGradientPaint(new Point2D.Double(mx - mr * 0.25, my - mr * 0.25), (float) (mr * 1.3),
                                new float[] { 0f, 0.6f, 1f }, new Color[] { goldBright, goldMid, goldDeep }));
                g.fill(coin);
                g.setStroke(new BasicStroke(Math.max(0.8f, sw * 0.48f)));
                g.setColor(new Color(108, 62, 8, 210));
                g.draw(coin);
            }

            // 4 permata mewakili 4 zona perjalanan (Tanah, Gua, Kota Neon, Lava).
            paintGem(g, cx - bw * 0.21, by - s * 0.03, s * 0.078, LevelTheme.SURFACE.accent, ink, sw * 0.55f);
            paintGem(g, cx - bw * 0.06, by - s * 0.10, s * 0.088, LevelTheme.UNDERGROUND.accent, ink, sw * 0.55f);
            paintGem(g, cx + bw * 0.09, by - s * 0.09, s * 0.086, LevelTheme.UNDERGROUND_CITY.accent, ink, sw * 0.55f);
            paintGem(g, cx + bw * 0.22, by - s * 0.02, s * 0.078, LevelTheme.LAVA_ZONE.accent, ink, sw * 0.55f);
        }

        // Badan kotak kayu bawah peti.
        RoundRectangle2D.Double body = new RoundRectangle2D.Double(bx, by, bw, bh, rad, rad);
        g.setPaint(new GradientPaint(0, (float) by, woodLight, 0, (float) (by + bh), woodDark));
        g.fill(body);
        Shape old = g.getClip();
        g.clip(body);
        g.setColor(new Color(52, 26, 9, 135));
        g.setStroke(new BasicStroke(Math.max(0.85f, sw * 0.52f)));
        g.draw(new Line2D.Double(bx, by + bh * 0.52, bx + bw, by + bh * 0.52));
        // Bilah strap emas vertikal & bingkai bawah.
        g.setPaint(new GradientPaint(0, (float) by, goldBright, 0, (float) (by + bh), goldDeep));
        g.fill(new Rectangle2D.Double(s1, by, strapW, bh));
        g.fill(new Rectangle2D.Double(s2, by, strapW, bh));
        g.fill(new Rectangle2D.Double(bx, by + bh - Math.max(2.5, bh * 0.16), bw, Math.max(2.5, bh * 0.16)));
        if (open) {
            g.fill(new Rectangle2D.Double(bx, by, bw, Math.max(3, bh * 0.18)));
        }
        g.setColor(ink);
        g.draw(new Line2D.Double(s1, by, s1, by + bh));
        g.draw(new Line2D.Double(s1 + strapW, by, s1 + strapW, by + bh));
        g.draw(new Line2D.Double(s2, by, s2, by + bh));
        g.draw(new Line2D.Double(s2 + strapW, by, s2 + strapW, by + bh));
        g.setClip(old);
        g.setStroke(outline);
        g.setColor(ink);
        g.draw(body);

        if (!open) {
            // Tutup lengkung tertutup dengan celah cahaya emas mengintip dari dalam.
            double lidW = bw * 1.04;
            double lidH = s * 0.30;
            double lx = cx - lidW * 0.5;
            double ly = by - lidH + s * 0.04;
            RoundRectangle2D.Double lid = new RoundRectangle2D.Double(lx, ly, lidW, lidH, lidW * 0.28, lidH * 0.85);
            g.setPaint(new GradientPaint(0, (float) ly, Theme.mix(woodLight, Color.WHITE, 0.14), 0, (float) (ly + lidH),
                    woodMid));
            g.fill(lid);
            old = g.getClip();
            g.clip(lid);
            g.setColor(new Color(255, 240, 200, 62));
            g.fill(new Ellipse2D.Double(lx + lidW * 0.08, ly + lidH * 0.06, lidW * 0.84, lidH * 0.34));
            g.setPaint(new GradientPaint(0, (float) ly, goldBright, 0, (float) (ly + lidH), goldDeep));
            g.fill(new Rectangle2D.Double(s1, ly, strapW, lidH));
            g.fill(new Rectangle2D.Double(s2, ly, strapW, lidH));
            g.fill(new Rectangle2D.Double(lx, ly + lidH - Math.max(2.5, lidH * 0.22), lidW,
                    Math.max(2.5, lidH * 0.22)));
            g.setColor(ink);
            g.setStroke(new BasicStroke(Math.max(0.8f, sw * 0.48f)));
            g.draw(new Line2D.Double(s1, ly, s1, ly + lidH));
            g.draw(new Line2D.Double(s1 + strapW, ly, s1 + strapW, ly + lidH));
            g.draw(new Line2D.Double(s2, ly, s2, ly + lidH));
            g.draw(new Line2D.Double(s2 + strapW, ly, s2 + strapW, ly + lidH));
            g.setClip(old);
            g.setStroke(outline);
            g.setColor(ink);
            g.draw(lid);

            // Celah cahaya emas tipis di bibir tutup peti.
            g.setStroke(
                    new BasicStroke((float) Math.max(1.3, s * 0.032), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(255, 246, 178, 240));
            g.draw(new Line2D.Double(bx + s * 0.05, by + s * 0.015, bx + bw - s * 0.05, by + s * 0.015));
        }

        // Pelat kunci emas tengah + lubang kunci.
        double lw = bw * 0.20;
        double lh = bh * 0.46;
        double lpx = cx - lw * 0.5;
        double lpy = by - lh * (open ? 0.16 : 0.34);
        RoundRectangle2D.Double clasp = new RoundRectangle2D.Double(lpx, lpy, lw, lh, lw * 0.42, lw * 0.42);
        g.setPaint(new GradientPaint(0, (float) lpy, goldBright, 0, (float) (lpy + lh), goldDeep));
        g.fill(clasp);
        g.setStroke(new BasicStroke(Math.max(0.9f, sw * 0.65f)));
        g.setColor(ink);
        g.draw(clasp);
        double kr = Math.max(1.1, lw * 0.18);
        g.fill(new Ellipse2D.Double(cx - kr, lpy + lh * 0.34 - kr, kr * 2, kr * 2));
        g.fill(new Rectangle2D.Double(cx - kr * 0.55, lpy + lh * 0.34, kr * 1.1, lh * 0.34));

        // Kilau bintang emas 4-ujung kecil di sudut peti (untuk versi papan).
        if (!open) {
            paintSparkleStar(g, cx - bw * 0.36, by - s * 0.24, s * 0.11, new Color(255, 250, 204));
            paintSparkleStar(g, cx + bw * 0.42, by - s * 0.12, s * 0.075, new Color(255, 232, 130));
        }
    }

    private static void paintGem(Graphics2D g, double cx, double cy, double r, Color col, Color ink, float sw) {
        Path2D.Double gem = new Path2D.Double();
        gem.moveTo(cx, cy - r);
        gem.lineTo(cx + r * 0.78, cy);
        gem.lineTo(cx, cy + r * 0.78);
        gem.lineTo(cx - r * 0.78, cy);
        gem.closePath();
        g.setPaint(new GradientPaint((float) (cx - r), (float) (cy - r), Theme.mix(col, Color.WHITE, 0.5),
                (float) (cx + r), (float) (cy + r), Theme.mix(col, Color.BLACK, 0.3)));
        g.fill(gem);
        g.setColor(new Color(255, 255, 255, 190));
        g.fill(new Ellipse2D.Double(cx - r * 0.28, cy - r * 0.48, r * 0.34, r * 0.24));
        g.setStroke(new BasicStroke(Math.max(0.8f, sw), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(ink);
        g.draw(gem);
    }

    static void paintSparkleStar(Graphics2D g, double cx, double cy, double r, Color color) {
        double in = r * 0.24;
        Path2D.Double star = new Path2D.Double();
        star.moveTo(cx, cy - r);
        star.quadTo(cx + in * 0.6, cy - in * 0.6, cx + r, cy);
        star.quadTo(cx + in * 0.6, cy + in * 0.6, cx, cy + r);
        star.quadTo(cx - in * 0.6, cy + in * 0.6, cx - r, cy);
        star.quadTo(cx - in * 0.6, cy - in * 0.6, cx, cy - r);
        star.closePath();
        g.setColor(color);
        g.fill(star);
    }

    private static void paintExitDoorArt(Graphics2D g, double cx, double cy, double s, LevelTheme theme) {
        float sw = (float) Theme.clamp(s * 0.030, 1.0, 2.0);
        BasicStroke outline = new BasicStroke(sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        Color ink = new Color(20, 14, 12, 232);

        double fw = s * 0.72;
        double fh = s * 0.78;
        double fx = cx - fw * 0.5;
        double fy = cy - fh * 0.54;
        double baseY = fy + fh;

        // Bayangan lembut + tumpahan cahaya pintu di lantai ambang bawah.
        g.setColor(new Color(0, 0, 0, 115));
        g.fill(new Ellipse2D.Double(cx - fw * 0.60, baseY - s * 0.05, fw * 1.20, s * 0.18));
        Color spill = theme == LevelTheme.SURFACE ? new Color(205, 255, 132, 82)
                : theme == LevelTheme.LAVA_ZONE ? new Color(255, 186, 72, 108)
                        : Theme.alpha(Theme.ACCENT, 88);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, baseY + s * 0.04), (float) (fw * 0.62),
                new float[] { 0f, 1f }, new Color[] { spill, Theme.alpha(spill, 0) }));
        g.fill(new Ellipse2D.Double(cx - fw * 0.62, baseY - s * 0.08, fw * 1.24, s * 0.28));

        Path2D.Double outerArch = archPath(fx, fy, fw, fh);
        double inset = fw * 0.145;
        double iw = fw - inset * 2;
        double ih = fh - inset - s * 0.05;
        double ix = fx + inset;
        double iy = fy + inset;
        Path2D.Double innerArch = archPath(ix, iy, iw, ih);

        if (theme == LevelTheme.SURFACE) {
            // Gerbang lengkung batu berlumut + daun pintu kayu ganda berengsel besi.
            g.setPaint(new GradientPaint(0, (float) fy, new Color(168, 172, 158), 0, (float) baseY,
                    new Color(92, 96, 86)));
            g.fill(outerArch);
            Shape old = g.getClip();
            g.clip(outerArch);
            g.setColor(new Color(48, 52, 44, 120));
            g.setStroke(new BasicStroke(Math.max(0.8f, sw * 0.55f)));
            for (int i = 1; i <= 3; i++) {
                double ly = fy + fh * (0.28 + i * 0.18);
                g.draw(new Line2D.Double(fx, ly, fx + fw, ly));
            }
            // Lumut hijau lembut di bahu kiri & puncak lengkung batu.
            g.setColor(new Color(118, 194, 78, 225));
            g.fill(new Ellipse2D.Double(fx - fw * 0.05, fy - fh * 0.04, fw * 0.44, fh * 0.22));
            g.setColor(new Color(148, 218, 96, 215));
            g.fill(new Ellipse2D.Double(fx + fw * 0.58, fy + fh * 0.04, fw * 0.34, fh * 0.16));
            g.setClip(old);

            // Daun pintu kayu hangat + celah cahaya hangat di tengah.
            g.setPaint(new GradientPaint(0, (float) iy, new Color(176, 114, 58), 0, (float) (iy + ih),
                    new Color(96, 56, 24)));
            g.fill(innerArch);
            old = g.getClip();
            g.clip(innerArch);
            g.setColor(new Color(62, 34, 14, 130));
            g.setStroke(new BasicStroke(Math.max(0.8f, sw * 0.5f)));
            g.draw(new Line2D.Double(ix + iw * 0.25, iy, ix + iw * 0.25, iy + ih));
            g.draw(new Line2D.Double(ix + iw * 0.75, iy, ix + iw * 0.75, iy + ih));
            // Strip engsel besi datar.
            g.setColor(new Color(58, 56, 62));
            g.fill(new Rectangle2D.Double(ix, iy + ih * 0.36, iw, Math.max(2, s * 0.055)));
            g.fill(new Rectangle2D.Double(ix, iy + ih * 0.74, iw, Math.max(2, s * 0.055)));
            // Celah cahaya hijau-emas keluar dari balik pintu.
            g.setStroke(new BasicStroke((float) Math.max(1.8, s * 0.055)));
            g.setColor(new Color(224, 255, 168, 235));
            g.draw(new Line2D.Double(cx, iy + ih * 0.04, cx, iy + ih));
            g.setClip(old);

            // Gagang cincin kuning emas.
            double hr = Math.max(1.4, s * 0.040);
            g.setColor(new Color(255, 220, 102));
            g.fill(new Ellipse2D.Double(cx - iw * 0.17 - hr, iy + ih * 0.55 - hr, hr * 2, hr * 2));
            g.fill(new Ellipse2D.Double(cx + iw * 0.17 - hr, iy + ih * 0.55 - hr, hr * 2, hr * 2));
        } else if (theme == LevelTheme.UNDERGROUND) {
            // Pintu gua berbingkai batu pahat & balok kayu tambang + jendela bercahaya biru
            // kristal.
            g.setPaint(new GradientPaint(0, (float) fy, new Color(118, 128, 146), 0, (float) baseY,
                    new Color(50, 56, 68)));
            g.fill(outerArch);
            g.setPaint(new GradientPaint(0, (float) iy, new Color(76, 58, 44), 0, (float) (iy + ih),
                    new Color(40, 30, 22)));
            g.fill(innerArch);

            // Balok kusen kayu kokoh di kiri, kanan, dan atas.
            double beam = Math.max(2.2, fw * 0.12);
            g.setColor(new Color(120, 82, 50));
            g.fill(new RoundRectangle2D.Double(ix - beam * 0.35, iy + ih * 0.24, beam, ih * 0.76, 2, 2));
            g.fill(new RoundRectangle2D.Double(ix + iw - beam * 0.65, iy + ih * 0.24, beam, ih * 0.76, 2, 2));
            g.fill(new RoundRectangle2D.Double(fx + fw * 0.06, iy + ih * 0.19, fw * 0.88, beam * 0.9, 3, 3));

            // Jendela lengkung bercahaya biru kristal di bagian atas pintu + terali tipis.
            double ww = iw * 0.56;
            double wh = ih * 0.34;
            Path2D.Double win = archPath(cx - ww * 0.5, iy + ih * 0.34, ww, wh);
            g.setPaint(new GradientPaint(0, (float) (iy + ih * 0.34), new Color(235, 249, 255),
                    0, (float) (iy + ih * 0.68), new Color(84, 186, 255)));
            g.fill(win);
            g.setStroke(new BasicStroke(Math.max(0.8f, sw * 0.55f)));
            g.setColor(new Color(34, 42, 56));
            g.draw(new Line2D.Double(cx, iy + ih * 0.34, cx, iy + ih * 0.68));
            g.draw(win);

            // Lentera biru kecil menggantung di puncak kusen.
            double lr = Math.max(1.8, s * 0.052);
            g.setColor(new Color(224, 247, 255));
            g.fill(new Ellipse2D.Double(cx - lr, iy + ih * 0.11 - lr, lr * 2, lr * 2));
        } else if (theme == LevelTheme.UNDERGROUND_CITY) {
            // Gerbang kuil kuno-neon ungu indigo dengan pintu geser bercelah cyan
            // berpendar.
            RoundRectangle2D.Double frame = new RoundRectangle2D.Double(fx, fy, fw, fh, fw * 0.26, fw * 0.26);
            g.setPaint(new GradientPaint(0, (float) fy, new Color(128, 100, 178), 0, (float) baseY,
                    new Color(46, 32, 80)));
            g.fill(frame);
            RoundRectangle2D.Double door = new RoundRectangle2D.Double(ix, iy + s * 0.02, iw, ih - s * 0.02, iw * 0.16,
                    iw * 0.16);
            g.setPaint(new GradientPaint(0, (float) iy, new Color(42, 34, 72), 0, (float) (iy + ih),
                    new Color(18, 14, 38)));
            g.fill(door);

            // Trim neon cyan di bingkai & garis vertikal bercahaya di celah pintu geser.
            g.setStroke(new BasicStroke((float) Math.max(1.3, s * 0.036)));
            g.setColor(new Color(60, 242, 255, 220));
            g.draw(door);
            g.setStroke(new BasicStroke((float) Math.max(2.6, s * 0.075)));
            g.setColor(new Color(60, 242, 255, 110));
            g.draw(new Line2D.Double(cx, door.y + 2, cx, door.getMaxY() - 2));
            g.setStroke(new BasicStroke((float) Math.max(1.3, s * 0.034)));
            g.setColor(new Color(230, 254, 255));
            g.draw(new Line2D.Double(cx, door.y + 2, cx, door.getMaxY() - 2));

            // Panel ukiran chevron neon tipis pada daun kiri/kanan.
            g.setStroke(
                    new BasicStroke((float) Math.max(1.0, s * 0.024), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(126, 246, 255, 170));
            double midY = door.getCenterY();
            g.draw(new Line2D.Double(ix + iw * 0.18, midY - ih * 0.14, ix + iw * 0.34, midY));
            g.draw(new Line2D.Double(ix + iw * 0.34, midY, ix + iw * 0.18, midY + ih * 0.14));
            g.draw(new Line2D.Double(ix + iw * 0.82, midY - ih * 0.14, ix + iw * 0.66, midY));
            g.draw(new Line2D.Double(ix + iw * 0.66, midY, ix + iw * 0.82, midY + ih * 0.14));

            // Batu kunci berlian neon di puncak gerbang.
            double kr = Math.max(2.2, s * 0.062);
            Path2D.Double key = new Path2D.Double();
            key.moveTo(cx, fy + inset * 0.55 - kr);
            key.lineTo(cx + kr, fy + inset * 0.55);
            key.lineTo(cx, fy + inset * 0.55 + kr);
            key.lineTo(cx - kr, fy + inset * 0.55);
            key.closePath();
            g.setColor(new Color(224, 254, 255));
            g.fill(key);

            g.setStroke(outline);
            g.setColor(ink);
            g.draw(frame);
            paintDoorStep(g, cx, baseY, fw * 1.08, Math.max(3, s * 0.095), new Color(118, 92, 168),
                    new Color(40, 26, 70), outline, ink);
            return;
        } else if (theme == LevelTheme.LAVA_ZONE) {
            // Portal lengkung obsidian gelap retak bara yang terbuka ke cahaya emas-magma
            // menyala.
            g.setPaint(
                    new GradientPaint(0, (float) fy, new Color(88, 68, 74), 0, (float) baseY, new Color(28, 16, 18)));
            g.fill(outerArch);
            Shape old = g.getClip();
            g.clip(outerArch);
            g.setStroke(new BasicStroke(Math.max(1.0f, sw * 0.65f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(255, 118, 36, 215));
            g.draw(new Line2D.Double(fx + fw * 0.10, fy + fh * 0.34, fx + fw * 0.24, fy + fh * 0.46));
            g.draw(new Line2D.Double(fx + fw * 0.90, fy + fh * 0.52, fx + fw * 0.74, fy + fh * 0.66));
            g.draw(new Line2D.Double(cx - fw * 0.06, fy, cx + fw * 0.05, iy));
            g.setClip(old);

            // Isi gerbang portal bara-emas terang agar sangat menonjol di zona lava.
            g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, iy + ih * 0.54), (float) (ih * 0.68),
                    new float[] { 0f, 0.48f, 0.85f, 1f },
                    new Color[] { new Color(255, 250, 220), new Color(255, 198, 72),
                            new Color(255, 92, 24), new Color(138, 22, 10) }));
            g.fill(innerArch);
            g.setStroke(new BasicStroke(Math.max(1.1f, sw * 0.65f)));
            g.setColor(new Color(255, 224, 128, 225));
            g.draw(innerArch);
        } else {
            // Mode bebas / klasik: gerbang batu kuno berpendar cyan terang.
            g.setPaint(new GradientPaint(0, (float) fy, new Color(134, 150, 174), 0, (float) baseY,
                    new Color(48, 58, 76)));
            g.fill(outerArch);
            g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, iy + ih * 0.55), (float) (ih * 0.7),
                    new float[] { 0f, 0.55f, 1f },
                    new Color[] { Theme.ACCENT_CORE, Theme.ACCENT, Theme.ACCENT_DEEP }));
            g.fill(innerArch);
        }

        // Kontur luar & dalam bergaya cartoon realistis + anak tangga ambang pintu.
        g.setStroke(outline);
        g.setColor(ink);
        g.draw(outerArch);
        g.setStroke(new BasicStroke(Math.max(0.9f, sw * 0.65f)));
        g.draw(innerArch);
        Color stepTop = theme == LevelTheme.LAVA_ZONE ? new Color(110, 74, 68) : Theme.WALL_TOP_LIGHT;
        Color stepBot = theme == LevelTheme.LAVA_ZONE ? new Color(36, 16, 14) : Theme.WALL_FACE_BOTTOM;
        paintDoorStep(g, cx, baseY, fw * 1.10, Math.max(3, s * 0.095), stepTop, stepBot, outline, ink);
    }

    private static Path2D.Double archPath(double x, double y, double w, double h) {
        double r = w * 0.5;
        Path2D.Double p = new Path2D.Double();
        p.moveTo(x, y + h);
        p.lineTo(x, y + r);
        p.append(new Arc2D.Double(x, y, w, w, 180, -180, Arc2D.OPEN), true);
        p.lineTo(x + w, y + h);
        p.closePath();
        return p;
    }

    private static void paintDoorStep(Graphics2D g, double cx, double baseY, double w, double h,
            Color top, Color bot, BasicStroke outline, Color ink) {
        RoundRectangle2D.Double step = new RoundRectangle2D.Double(cx - w * 0.5, baseY - h * 0.55, w, h, h * 0.55,
                h * 0.55);
        g.setPaint(new GradientPaint(0, (float) step.y, top, 0, (float) step.getMaxY(), bot));
        g.fill(step);
        g.setStroke(outline);
        g.setColor(ink);
        g.draw(step);
    }

    public void paintExit(Graphics2D g, Cell exit, double t) {
        if (exitDoorSprite == null)
            return;
        double cx = ox + (exit.col() + 0.5) * cell;
        double cy = oy + (exit.row() + 0.5) * cell;
        double pulse = 0.68 + 0.32 * (0.5 + 0.5 * Math.sin(t * 2.4));
        Composite old = g.getComposite();
        g.setComposite(Theme.alphaComposite(pulse));
        g.drawImage(exitGlowSprite, (int) Math.round(cx - exitGlowSize * 0.5),
                (int) Math.round(cy - exitGlowSize * 0.5), exitGlowSize, exitGlowSize, null);
        g.setComposite(old);
        g.drawImage(exitDoorSprite, (int) Math.round(cx - exitDoorSize * 0.5),
                (int) Math.round(cy - exitDoorSize * 0.54), exitDoorSize, exitDoorSize, null);
    }

    private void ensureHintStrokes() {
        if (hintStrokeCell == cell)
            return;
        hintStrokeCell = cell;
        int cap = BasicStroke.CAP_ROUND;
        int join = BasicStroke.JOIN_ROUND;
        hintWideStroke = new BasicStroke((float) (cell * 0.34), cap, join);
        hintMidStroke = new BasicStroke((float) (cell * 0.14), cap, join);
        hintCoreStroke = new BasicStroke((float) Math.max(1.5, cell * 0.045), cap, join);
        hintDash = (float) Math.max(3, cell * 0.10);
        hintDashGap = hintDash * 3.2f;
        hintDashStrokeW = (float) Math.max(1.5, cell * 0.05);
        hintDashPattern = new float[] { hintDash, hintDashGap };
    }

    /**
     * BFS route drawn as an amber light line. {@code revealed} is how many cells
     * (fractional)
     * have appeared so far; {@code alpha} handles the fade-out.
     */
    public void paintHint(Graphics2D g, List<Cell> path, double revealed, double alpha, double t) {
        if (path == null || path.size() < 2 || alpha <= 0)
            return;
        ensureHintStrokes();
        int last = path.size() - 1;
        double shown = Math.min(revealed, last);
        int full = (int) Math.floor(shown);
        double frac = shown - full;

        hintLine.reset();
        Cell c0 = path.get(0);
        double hx = centerX(c0);
        double hy = centerY(c0);
        hintLine.moveTo(hx, hy);
        for (int i = 1; i <= full; i++) {
            Cell ci = path.get(i);
            hx = centerX(ci);
            hy = centerY(ci);
            hintLine.lineTo(hx, hy);
        }
        if (full < last && frac > 0) {
            Cell ca = path.get(full);
            Cell cb = path.get(full + 1);
            double ax = centerX(ca), ay = centerY(ca);
            hx = ax + (centerX(cb) - ax) * frac;
            hy = ay + (centerY(cb) - ay) * frac;
            hintLine.lineTo(hx, hy);
        }

        Composite oldComp = g.getComposite();
        g.setColor(Theme.HINT);
        g.setStroke(hintWideStroke);
        g.setComposite(Theme.alphaComposite(0.095 * alpha));
        g.draw(hintLine);
        g.setStroke(hintMidStroke);
        g.setComposite(Theme.alphaComposite(0.24 * alpha));
        g.draw(hintLine);
        g.setStroke(hintCoreStroke);
        g.setComposite(Theme.alphaComposite(0.84 * alpha));
        g.draw(hintLine);

        double period = hintDash * 4.2;
        float phase = (float) (period - (t * cell * 1.4) % period);
        g.setStroke(new BasicStroke(hintDashStrokeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, hintDashPattern,
                phase));
        g.setColor(HINT_CORE);
        g.setComposite(Theme.alphaComposite(0.75 * alpha));
        g.draw(hintLine);

        g.setColor(Theme.HINT);
        g.setComposite(Theme.alphaComposite(0.94 * alpha));
        for (int i = 1; i <= full; i++) {
            Cell ci = path.get(i);
            double pop = Theme.easeOutBack(Theme.clamp((revealed - i) / 1.6, 0, 1));
            double r = cell * 0.075 * pop;
            scratchOval.setFrame(centerX(ci) - r, centerY(ci) - r, r * 2, r * 2);
            g.fill(scratchOval);
        }

        double hp = 0.5 + 0.5 * Math.sin(t * 7);
        double hr = cell * (0.14 + 0.05 * hp);
        g.setComposite(Theme.alphaComposite(0.28 * alpha));
        scratchOval.setFrame(hx - hr, hy - hr, hr * 2, hr * 2);
        g.fill(scratchOval);
        g.setComposite(oldComp);
    }

    /**
     * Jejak langkah pemain di-cache ke {@link BufferedImage} dan hanya digambar
     * ulang saat
     * pemain benar-benar berpindah sel atau reset.
     */
    public void paintTrail(Graphics2D g, List<Cell> trail, java.util.Set<Cell> visited) {
        if (cachedMaze == null || trail == null || trail.isEmpty())
            return;
        int tSize = trail.size();
        int vSize = visited == null ? 0 : visited.size();
        Cell head = trail.get(tSize - 1);
        if (tSize <= 1 && vSize <= 1) {
            cachedTrailSize = -1;
            cachedVisitedSize = -1;
            cachedTrailHead = null;
            trailLayer = null;
            return;
        }

        int boardW = cachedMaze.width() * cell;
        int boardH = cachedMaze.height() * cell;
        if (trailLayer == null || tSize != cachedTrailSize || vSize != cachedVisitedSize
                || !head.equals(cachedTrailHead)) {
            cachedTrailSize = tSize;
            cachedVisitedSize = vSize;
            cachedTrailHead = head;
            double scale = cachedScaleKey / 100.0;
            trailLayer = newLayer(g.getDeviceConfiguration(), boardW, boardH, scale);
            Graphics2D tg = trailLayer.createGraphics();
            Theme.quality(tg);
            tg.scale(scale, scale);
            renderTrailLayer(tg, trail, visited);
            tg.dispose();
        }
        g.drawImage(trailLayer, (int) ox, (int) oy, boardW, boardH, null);
    }

    private void renderTrailLayer(Graphics2D g, List<Cell> trail, java.util.Set<Cell> visited) {
        java.util.Set<Cell> onTrail = new java.util.HashSet<>(trail);
        double x = cell * 0.11;
        g.setStroke(new BasicStroke((float) Math.max(1.2, cell * 0.04), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Theme.alpha(Theme.TEXT_MUTED, 95));
        if (visited != null) {
            for (Cell c : visited) {
                if (onTrail.contains(c))
                    continue;
                double px = (c.col() + 0.5) * cell;
                double py = (c.row() + 0.5) * cell;
                g.draw(new Line2D.Double(px - x, py - x, px + x, py + x));
                g.draw(new Line2D.Double(px - x, py + x, px + x, py - x));
            }
        }
        if (trail.size() >= 2) {
            Path2D.Double line = new Path2D.Double();
            Cell p0 = trail.get(0);
            line.moveTo((p0.col() + 0.5) * cell, (p0.row() + 0.5) * cell);
            for (int i = 1; i < trail.size(); i++) {
                Cell pi = trail.get(i);
                line.lineTo((pi.col() + 0.5) * cell, (pi.row() + 0.5) * cell);
            }
            int cap = BasicStroke.CAP_ROUND;
            int join = BasicStroke.JOIN_ROUND;
            g.setStroke(new BasicStroke((float) (cell * 0.22), cap, join));
            g.setColor(Theme.alpha(Theme.ACCENT, 22));
            g.draw(line);
            g.setStroke(new BasicStroke((float) Math.max(1.2, cell * 0.038), cap, join));
            g.setColor(Theme.alpha(Theme.ACCENT, 92));
            g.draw(line);
        }
        int n = trail.size();
        for (int i = 0; i < n - 1; i++) {
            double k = n <= 2 ? 1 : (double) i / (n - 2);
            Cell pi = trail.get(i);
            double px = (pi.col() + 0.5) * cell;
            double py = (pi.row() + 0.5) * cell;
            double r = cell * (0.045 + 0.025 * k);
            g.setColor(Theme.alpha(Theme.ACCENT, (int) (95 + 115 * k)));
            g.fill(new Ellipse2D.Double(px - r, py - r, r * 2, r * 2));
        }
    }

    private double centerX(Cell c) {
        return ox + (c.col() + 0.5) * cell;
    }

    private double centerY(Cell c) {
        return oy + (c.row() + 0.5) * cell;
    }
}
