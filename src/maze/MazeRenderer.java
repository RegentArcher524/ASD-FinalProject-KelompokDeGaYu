package maze;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.util.List;
import java.util.Random;

/**
 * Draws the maze board. The static parts (floor, wall shadows, start rune, stone walls) are
 * rendered once into two cached {@link BufferedImage} layers and only rebuilt when the maze,
 * the cell size or the display scale changes. Everything animated is drawn per frame on top.
 */
public final class MazeRenderer {
    // Layout (logical pixels).
    private int cell = 32;
    private double ox, oy;

    // Cached layers.
    private BufferedImage floorLayer, wallLayer;
    private Maze cachedMaze;
    private int cachedCell = -1;
    private double cachedScale = -1;
    private int pad;

    // Cross-fade between the old and the new board.
    private BufferedImage prevFloor, prevWall;
    private double prevX, prevY, prevW, prevH;
    private double transition = 1;

    // ------------------------------------------------------------------ layout
    /** Sizes cells so the maze fills ~90% of {@code area} while staying square and centred. */
    public void layout(Rectangle2D area, Maze maze) {
        double byW = area.getWidth() * Theme.BOARD_FILL / maze.width();
        double byH = area.getHeight() * Theme.BOARD_FILL / maze.height();
        cell = Math.max(8, (int) Math.floor(Math.min(byW, byH)));
        ox = Math.round(area.getCenterX() - maze.width() * cell / 2.0);
        oy = Math.round(area.getCenterY() - maze.height() * cell / 2.0);
    }

    public double cell() { return cell; }
    public double originX() { return ox; }
    public double originY() { return oy; }

    public Point2D.Double boardCenter(Maze maze) {
        return new Point2D.Double(ox + maze.width() * cell / 2.0, oy + maze.height() * cell / 2.0);
    }

    // ------------------------------------------------------------------ transitions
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
        if (prevFloor == null || transition >= 1) return;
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

    // ------------------------------------------------------------------ cached layers
    public void paintFloor(Graphics2D g, Maze maze, double deviceScale) {
        ensureLayers(maze, deviceScale);
        drawLayer(g, floorLayer, maze);
    }

    public void paintWalls(Graphics2D g, Maze maze, double deviceScale) {
        ensureLayers(maze, deviceScale);
        drawLayer(g, wallLayer, maze);
    }

    private void drawLayer(Graphics2D g, BufferedImage layer, Maze maze) {
        int w = maze.width() * cell + pad * 2;
        int h = maze.height() * cell + pad * 2;
        g.drawImage(layer, (int) ox - pad, (int) oy - pad, w, h, null);
    }

    private void ensureLayers(Maze maze, double scale) {
        if (maze == cachedMaze && cell == cachedCell && scale == cachedScale && floorLayer != null) return;
        cachedMaze = maze;
        cachedCell = cell;
        cachedScale = scale;
        pad = Math.max(10, (int) Math.ceil(cell * 0.6));

        int w = maze.width() * cell + pad * 2;
        int h = maze.height() * cell + pad * 2;
        Area walls = wallArea(maze, cell);

        floorLayer = newLayer(w, h, scale);
        Graphics2D fg = floorLayer.createGraphics();
        Theme.quality(fg);
        fg.scale(scale, scale);
        fg.translate(pad, pad);
        paintFloorLayer(fg, maze, walls);
        fg.dispose();
        paintWallShadow(floorLayer, walls, scale);

        wallLayer = newLayer(w, h, scale);
        Graphics2D wg = wallLayer.createGraphics();
        Theme.quality(wg);
        wg.scale(scale, scale);
        wg.translate(pad, pad);
        paintWallLayer(wg, maze, walls);
        wg.dispose();
    }

    private static BufferedImage newLayer(int w, int h, double scale) {
        return new BufferedImage((int) Math.ceil(w * scale), (int) Math.ceil(h * scale), BufferedImage.TYPE_INT_ARGB_PRE);
    }

    /** All wall cells merged into one solid silhouette so neighbouring walls read as one mass. */
    private static Area wallArea(Maze maze, int c) {
        Area area = new Area();
        for (int r = 0; r < maze.height(); r++) {
            int run = -1;
            for (int col = 0; col <= maze.width(); col++) {
                boolean wall = col < maze.width() && !maze.open(new Cell(r, col));
                if (wall && run < 0) run = col;
                if (!wall && run >= 0) {
                    area.add(new Area(new Rectangle2D.Double(run * c, r * c, (col - run) * c, c)));
                    run = -1;
                }
            }
        }
        return area;
    }

    private void paintFloorLayer(Graphics2D g, Maze maze, Area walls) {
        int w = maze.width() * cell;
        int h = maze.height() * cell;
        double corner = Math.max(6, cell * 0.18);
        RoundRectangle2D base = new RoundRectangle2D.Double(0, 0, w, h, corner, corner);

        g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, h / 2.0), (float) (Math.max(w, h) * 0.75),
                new float[] { 0f, 1f }, new Color[] { Theme.FLOOR_CENTER, Theme.FLOOR_EDGE }));
        g.fill(base);

        // Barely-there grid: enough to read distance, never enough to compete with the walls.
        g.setStroke(new BasicStroke(1f));
        g.setColor(Theme.FLOOR_GRID);
        for (int r = 1; r < maze.height(); r++) g.draw(new Line2D.Double(0, r * cell, w, r * cell));
        for (int c = 1; c < maze.width(); c++) g.draw(new Line2D.Double(c * cell, 0, c * cell, h));

        g.setColor(Theme.FLOOR_RIM);
        g.draw(new RoundRectangle2D.Double(-0.5, -0.5, w + 1, h + 1, corner, corner));

        // Contact shadow: a tight, crisp darkening right where stone meets floor.
        g.setColor(new Color(0, 0, 0, 110));
        g.fill(walls.createTransformedArea(AffineTransform.getTranslateInstance(0, Math.max(1.5, cell * 0.05))));

        paintStartRune(g, maze.start());
    }

    private void paintStartRune(Graphics2D g, Cell start) {
        double cx = (start.col() + 0.5) * cell;
        double cy = (start.row() + 0.5) * cell;
        double r = cell * 0.31;
        float sw = (float) Math.max(1, cell * 0.024);
        g.setColor(Theme.alpha(Theme.TEXT_MUTED, 70));
        g.setStroke(new BasicStroke(sw));
        g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        double r2 = r * 0.62;
        g.setStroke(new BasicStroke(sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1,
                new float[] { (float) (cell * 0.05), (float) (cell * 0.06) }, 0));
        g.setColor(Theme.alpha(Theme.TEXT_MUTED, 50));
        g.draw(new Ellipse2D.Double(cx - r2, cy - r2, r2 * 2, r2 * 2));
        g.setStroke(new BasicStroke(sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Theme.alpha(Theme.TEXT_MUTED, 70));
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2;
            g.draw(new Line2D.Double(cx + Math.cos(a) * r * 1.08, cy + Math.sin(a) * r * 1.08,
                    cx + Math.cos(a) * r * 1.28, cy + Math.sin(a) * r * 1.28));
        }
    }

    /** Soft drop shadow: the wall silhouette offset down-right, then Gaussian-blurred. */
    private void paintWallShadow(BufferedImage target, Area walls, double scale) {
        BufferedImage shadow = new BufferedImage(target.getWidth(), target.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D sg = shadow.createGraphics();
        Theme.quality(sg);
        sg.scale(scale, scale);
        sg.translate(pad, pad);
        sg.setColor(Theme.WALL_SHADOW);
        sg.fill(walls.createTransformedArea(AffineTransform.getTranslateInstance(cell * 0.08, cell * 0.16)));
        sg.dispose();

        int radius = (int) Theme.clamp(Math.round(cell * 0.16 * scale), 2, 16);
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
        for (int i = 0; i < size; i++) k[i] /= (float) sum;
        ConvolveOp horizontal = new ConvolveOp(new Kernel(size, 1, k), ConvolveOp.EDGE_NO_OP, null);
        ConvolveOp vertical = new ConvolveOp(new Kernel(1, size, k), ConvolveOp.EDGE_NO_OP, null);
        return vertical.filter(horizontal.filter(src, null), null);
    }

    private void paintWallLayer(Graphics2D g, Maze maze, Area walls) {
        int w = maze.width() * cell;
        int h = maze.height() * cell;
        double depth = Math.max(3, Math.round(cell * 0.22));

        // Top face = wall cells minus the strip whose underside is exposed (that strip is the front face).
        Area top = new Area(walls);
        top.intersect(walls.createTransformedArea(AffineTransform.getTranslateInstance(0, -depth)));

        // 1. Front faces: a vertical stone face wherever the cell below is open floor.
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                if (maze.open(new Cell(r, c))) continue;
                if (r + 1 < maze.height() && !maze.open(new Cell(r + 1, c))) continue;
                double y = (r + 1) * cell - depth;
                g.setPaint(new GradientPaint(0, (float) y, Theme.WALL_FACE_TOP, 0, (float) (y + depth), Theme.WALL_FACE_BOTTOM));
                g.fill(new Rectangle2D.Double(c * cell, y, cell, depth));
                // Vertical mortar joint on the face.
                g.setColor(Theme.alpha(Theme.WALL_MORTAR, 90));
                g.draw(new Line2D.Double(c * cell + cell * ((r % 2 == 0) ? 0.5 : 0.0), y + 1,
                        c * cell + cell * ((r % 2 == 0) ? 0.5 : 0.0), y + depth - 1));
            }
        }

        // 2. Top face: moonlight from the upper-left.
        g.setPaint(new GradientPaint(0, 0, Theme.WALL_TOP_LIGHT, w * 0.6f, h, Theme.WALL_TOP_DARK));
        g.fill(top);

        Shape oldClip = g.getClip();
        g.clip(top);

        // 3. Per-block tonal variation so the stone does not look like flat plastic.
        Random rng = new Random(31L * maze.width() + 17L * maze.height() + maze.start().hashCode() * 7L);
        double half = cell / 2.0;
        for (int row2 = 0; row2 < maze.height() * 2; row2++) {
            double shift = (row2 % 2 == 0) ? 0 : -half;
            for (double bx = shift; bx < w; bx += cell) {
                int tone = rng.nextInt(26) - 13;
                g.setColor(tone > 0 ? new Color(255, 255, 255, tone) : new Color(0, 0, 0, -tone * 2));
                g.fill(new Rectangle2D.Double(bx, row2 * half, cell, half));
            }
        }

        // 4. Running-bond mortar lines with a 1px catch-light under each joint (carved look).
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

        // 5. Fine grain speckle.
        int specks = Math.max(6, cell * cell / 45);
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                if (maze.open(new Cell(r, c))) continue;
                for (int i = 0; i < specks; i++) {
                    double sx = c * cell + rng.nextDouble() * cell;
                    double sy = r * cell + rng.nextDouble() * cell;
                    double s = 0.8 + rng.nextDouble() * 1.4;
                    g.setColor(rng.nextBoolean() ? new Color(255, 255, 255, 12) : new Color(0, 0, 0, 22));
                    g.fill(new Ellipse2D.Double(sx, sy, s, s));
                }
            }
        }
        g.setClip(oldClip);

        // 6. Bevel: bright rim on edges facing the light, soft catch-light where top meets face.
        double rim = Math.max(1.2, cell * 0.045);
        Area topRim = new Area(top);
        topRim.subtract(top.createTransformedArea(AffineTransform.getTranslateInstance(0, rim)));
        g.setColor(Theme.WALL_RIM);
        g.fill(topRim);

        Area leftRim = new Area(top);
        leftRim.subtract(top.createTransformedArea(AffineTransform.getTranslateInstance(rim * 0.8, 0)));
        g.setColor(Theme.alpha(Theme.WALL_RIM, 45));
        g.fill(leftRim);

        Area lip = new Area(top);
        lip.subtract(top.createTransformedArea(AffineTransform.getTranslateInstance(0, -1.2)));
        g.setColor(new Color(255, 255, 255, 30));
        g.fill(lip);

        // 7. Crisp silhouette so walls separate cleanly from the dark floor.
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(Theme.WALL_OUTLINE);
        g.draw(walls);
    }

    // ------------------------------------------------------------------ animated pieces
    public void paintExit(Graphics2D g, Cell exit, double t) {
        double cx = ox + (exit.col() + 0.5) * cell;
        double cy = oy + (exit.row() + 0.5) * cell;
        double pulse = 0.5 + 0.5 * Math.sin(t * 2.2);
        double R = cell * 0.36;

        float glowR = (float) (cell * (0.95 + 0.08 * pulse));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), glowR, new float[] { 0f, 0.4f, 1f },
                new Color[] { Theme.alpha(Theme.ACCENT, (int) (85 + 30 * pulse)), Theme.alpha(Theme.ACCENT, 26),
                    Theme.alpha(Theme.ACCENT, 0) }));
        g.fill(new Ellipse2D.Double(cx - glowR, cy - glowR, glowR * 2, glowR * 2));

        // The dark well of the gate.
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) R, new float[] { 0f, 0.7f, 1f },
                new Color[] { new Color(8, 34, 42), new Color(6, 16, 22), Theme.alpha(Theme.ACCENT_DEEP, 160) }));
        g.fill(new Ellipse2D.Double(cx - R, cy - R, R * 2, R * 2));

        Composite oldComposite = g.getComposite();
        // Outer gate: three arcs turning slowly clockwise.
        g.setStroke(new BasicStroke((float) Math.max(1.5, cell * 0.05), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Theme.alpha(Theme.ACCENT, 230));
        double startDeg = -t * 38;
        for (int i = 0; i < 3; i++) {
            g.draw(new Arc2D.Double(cx - R, cy - R, R * 2, R * 2, startDeg + i * 120, 78, Arc2D.OPEN));
        }
        // Inner ring: six short arcs turning the other way.
        double r2 = R * 0.66;
        g.setStroke(new BasicStroke((float) Math.max(1, cell * 0.026), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Theme.alpha(Theme.ACCENT, 150));
        for (int i = 0; i < 6; i++) {
            g.draw(new Arc2D.Double(cx - r2, cy - r2, r2 * 2, r2 * 2, t * 60 + i * 60, 34, Arc2D.OPEN));
        }
        // Orbiting motes.
        for (int i = 0; i < 3; i++) {
            double a = t * 1.7 + i * Math.PI * 2 / 3;
            double mr = cell * 0.035;
            double mx = cx + Math.cos(a) * R * 0.84;
            double my = cy + Math.sin(a) * R * 0.84;
            g.setColor(Theme.alpha(Theme.ACCENT_CORE, 220));
            g.fill(new Ellipse2D.Double(mx - mr, my - mr, mr * 2, mr * 2));
        }
        // Breathing core.
        float coreR = (float) (R * (0.34 + 0.08 * pulse));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), coreR, new float[] { 0f, 0.45f, 1f },
                new Color[] { Theme.ACCENT_CORE, Theme.alpha(Theme.ACCENT, 200), Theme.alpha(Theme.ACCENT, 0) }));
        g.fill(new Ellipse2D.Double(cx - coreR, cy - coreR, coreR * 2, coreR * 2));
        g.setComposite(oldComposite);
    }

    /**
     * BFS route drawn as an amber light line. {@code revealed} is how many cells (fractional)
     * have appeared so far; {@code alpha} handles the fade-out.
     */
    public void paintHint(Graphics2D g, List<Cell> path, double revealed, double alpha, double t) {
        if (path == null || path.size() < 2 || alpha <= 0) return;
        int last = path.size() - 1;
        double shown = Math.min(revealed, last);
        int full = (int) Math.floor(shown);
        double frac = shown - full;

        Path2D.Double line = new Path2D.Double();
        Point2D.Double p0 = center(path.get(0));
        line.moveTo(p0.x, p0.y);
        Point2D.Double head = p0;
        for (int i = 1; i <= full; i++) {
            head = center(path.get(i));
            line.lineTo(head.x, head.y);
        }
        if (full < last && frac > 0) {
            Point2D.Double a = center(path.get(full));
            Point2D.Double b = center(path.get(full + 1));
            head = new Point2D.Double(a.x + (b.x - a.x) * frac, a.y + (b.y - a.y) * frac);
            line.lineTo(head.x, head.y);
        }

        int cap = BasicStroke.CAP_ROUND;
        int join = BasicStroke.JOIN_ROUND;
        g.setStroke(new BasicStroke((float) (cell * 0.34), cap, join));
        g.setColor(Theme.alpha(Theme.HINT, (int) (24 * alpha)));
        g.draw(line);
        g.setStroke(new BasicStroke((float) (cell * 0.14), cap, join));
        g.setColor(Theme.alpha(Theme.HINT, (int) (60 * alpha)));
        g.draw(line);
        g.setStroke(new BasicStroke((float) Math.max(1.5, cell * 0.045), cap, join));
        g.setColor(Theme.alpha(Theme.HINT, (int) (215 * alpha)));
        g.draw(line);
        // Light flowing toward the exit.
        float dash = (float) Math.max(3, cell * 0.10);
        double period = dash * 4.2;
        float phase = (float) (period - (t * cell * 1.4) % period); // must stay >= 0
        g.setStroke(new BasicStroke((float) Math.max(1.5, cell * 0.05), cap, join, 1,
                new float[] { dash, dash * 3.2f }, phase));
        g.setColor(Theme.alpha(new Color(255, 236, 200), (int) (190 * alpha)));
        g.draw(line);

        for (int i = 1; i <= full; i++) {
            Point2D.Double p = center(path.get(i));
            double pop = Theme.easeOutBack(Theme.clamp((revealed - i) / 1.6, 0, 1));
            double r = cell * 0.075 * pop;
            g.setColor(Theme.alpha(Theme.HINT, (int) (240 * alpha)));
            g.fill(new Ellipse2D.Double(p.x - r, p.y - r, r * 2, r * 2));
        }

        double hp = 0.5 + 0.5 * Math.sin(t * 7);
        double hr = cell * (0.14 + 0.05 * hp);
        g.setColor(Theme.alpha(Theme.HINT, (int) (70 * alpha)));
        g.fill(new Ellipse2D.Double(head.x - hr, head.y - hr, hr * 2, hr * 2));
    }

    /**
     * Breadcrumbs of where the player has walked. Cells on the current trail are joined by a
     * soft cyan line with dots; cells the player backtracked out of get a small dim cross.
     */
    public void paintTrail(Graphics2D g, List<Cell> trail, java.util.Set<Cell> visited) {
        if (trail == null || trail.isEmpty()) return;
        java.util.Set<Cell> onTrail = new java.util.HashSet<>(trail);

        // Abandoned cells (visited, then backtracked out of).
        double x = cell * 0.11;
        g.setStroke(new BasicStroke((float) Math.max(1.2, cell * 0.04), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Theme.alpha(Theme.TEXT_MUTED, 90));
        for (Cell c : visited) {
            if (onTrail.contains(c)) continue;
            Point2D.Double p = center(c);
            g.draw(new Line2D.Double(p.x - x, p.y - x, p.x + x, p.y + x));
            g.draw(new Line2D.Double(p.x - x, p.y + x, p.x + x, p.y - x));
        }

        if (trail.size() >= 2) {
            Path2D.Double line = new Path2D.Double();
            Point2D.Double p0 = center(trail.get(0));
            line.moveTo(p0.x, p0.y);
            for (int i = 1; i < trail.size(); i++) {
                Point2D.Double p = center(trail.get(i));
                line.lineTo(p.x, p.y);
            }
            int cap = BasicStroke.CAP_ROUND;
            int join = BasicStroke.JOIN_ROUND;
            g.setStroke(new BasicStroke((float) (cell * 0.22), cap, join));
            g.setColor(Theme.alpha(Theme.ACCENT, 18));
            g.draw(line);
            g.setStroke(new BasicStroke((float) Math.max(1.2, cell * 0.035), cap, join));
            g.setColor(Theme.alpha(Theme.ACCENT, 85));
            g.draw(line);
        }

        // Dots get brighter toward the player so the direction of travel reads at a glance.
        int n = trail.size();
        for (int i = 0; i < n - 1; i++) {
            double k = n <= 2 ? 1 : (double) i / (n - 2);
            Point2D.Double p = center(trail.get(i));
            double r = cell * (0.045 + 0.025 * k);
            g.setColor(Theme.alpha(Theme.ACCENT, (int) (90 + 110 * k)));
            g.fill(new Ellipse2D.Double(p.x - r, p.y - r, r * 2, r * 2));
        }
    }

    private Point2D.Double center(Cell c) {
        return new Point2D.Double(ox + (c.col() + 0.5) * cell, oy + (c.row() + 0.5) * cell);
    }
}
