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
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.font.TextAttribute;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Single source of truth for the look of Maze Escape: palette, type, metrics
 * and motion.
 * Mood: an ancient stone labyrinth at night, lit by one cold cyan light.
 * One accent (cyan) + one special colour reserved for hints (amber); everything
 * else is blue-grey.
 */
public final class Theme {
    private Theme() {
    }

    // ---------------------------------------------------------------- Active theme
    private static LevelTheme activeTheme;
    private static int themeVersion;

    public static LevelTheme activeTheme() {
        return activeTheme;
    }

    public static int themeVersion() {
        return themeVersion;
    }

    /**
     * Menerapkan palet warna dari {@link LevelTheme} ke seluruh komponen visual.
     */
    public static void apply(LevelTheme palette) {
        if (palette == null) {
            resetDefault();
            return;
        }
        activeTheme = palette;
        BG_CENTER = palette.bgCenter;
        BG_MID = palette.bgMid;
        BG_EDGE = palette.bgEdge;
        PANEL = palette.panel;
        PANEL_INSET = palette.panelInset;
        PANEL_BORDER = palette.panelBorder;
        FLOOR_CENTER = palette.floorCenter;
        FLOOR_EDGE = palette.floorEdge;
        FLOOR_GRID = palette.floorGrid;
        FLOOR_RIM = palette.floorRim;
        WALL_TOP_LIGHT = palette.wallTopLight;
        WALL_TOP_DARK = palette.wallTopDark;
        WALL_FACE_TOP = palette.wallFaceTop;
        WALL_FACE_BOTTOM = palette.wallFaceBottom;
        WALL_RIM = palette.wallRim;
        WALL_MORTAR = palette.wallMortar;
        WALL_OUTLINE = palette.wallOutline;
        TEXT = palette.text;
        TEXT_MUTED = palette.textMuted;
        TEXT_DIM = palette.textDim;
        TEXT_ON_ACCENT = palette.textOnAccent;
        ACCENT = palette.accent;
        ACCENT_DEEP = palette.accentDeep;
        ACCENT_CORE = palette.accentCore;
        HINT = palette.hint;
        themeVersion++;
    }

    /**
     * Mengembalikan palet warna bawaan (digunakan di Main Menu, Level Select, dan
     * Mode Bebas).
     */
    public static void resetDefault() {
        activeTheme = null;
        BG_CENTER = new Color(26, 36, 52);
        BG_MID = new Color(14, 19, 29);
        BG_EDGE = new Color(6, 8, 13);
        PANEL = new Color(16, 21, 31, 225);
        PANEL_INSET = new Color(9, 12, 19, 235);
        PANEL_BORDER = new Color(255, 255, 255, 13);
        FLOOR_CENTER = new Color(17, 22, 32);
        FLOOR_EDGE = new Color(9, 12, 18);
        FLOOR_GRID = new Color(190, 210, 235, 18);
        FLOOR_RIM = new Color(255, 255, 255, 10);
        WALL_TOP_LIGHT = new Color(126, 141, 164);
        WALL_TOP_DARK = new Color(84, 98, 121);
        WALL_FACE_TOP = new Color(56, 67, 87);
        WALL_FACE_BOTTOM = new Color(30, 37, 51);
        WALL_RIM = new Color(214, 226, 242, 120);
        WALL_MORTAR = new Color(28, 35, 50, 70);
        WALL_OUTLINE = new Color(3, 5, 9, 170);
        TEXT = new Color(232, 237, 245);
        TEXT_MUTED = new Color(139, 152, 174);
        TEXT_DIM = new Color(86, 99, 121);
        TEXT_ON_ACCENT = new Color(6, 22, 28);
        ACCENT = new Color(84, 222, 236);
        ACCENT_DEEP = new Color(22, 132, 152);
        ACCENT_CORE = new Color(236, 254, 255);
        HINT = new Color(255, 184, 76);
        themeVersion++;
    }

    // ---------------------------------------------------------------- Background
    public static Color BG_CENTER = new Color(26, 36, 52);
    public static Color BG_MID = new Color(14, 19, 29);
    public static Color BG_EDGE = new Color(6, 8, 13);
    public static final Color VIGNETTE = new Color(0, 0, 0, 165);

    // ---------------------------------------------------------------- Surfaces
    public static Color PANEL = new Color(16, 21, 31, 225);
    public static Color PANEL_INSET = new Color(9, 12, 19, 235);
    public static Color PANEL_BORDER = new Color(255, 255, 255, 13);
    public static final Color PANEL_HIGHLIGHT = new Color(255, 255, 255, 9);
    public static final Color SHADOW = new Color(0, 0, 0);
    public static final Color SCRIM = new Color(5, 7, 11);

    // ---------------------------------------------------------------- Maze floor
    public static Color FLOOR_CENTER = new Color(17, 22, 32);
    public static Color FLOOR_EDGE = new Color(9, 12, 18);
    public static Color FLOOR_GRID = new Color(190, 210, 235, 18);
    public static Color FLOOR_RIM = new Color(255, 255, 255, 10);

    // ---------------------------------------------------------------- Maze walls
    // (stone)
    public static Color WALL_TOP_LIGHT = new Color(126, 141, 164);
    public static Color WALL_TOP_DARK = new Color(84, 98, 121);
    public static Color WALL_FACE_TOP = new Color(56, 67, 87);
    public static Color WALL_FACE_BOTTOM = new Color(30, 37, 51);
    public static Color WALL_RIM = new Color(214, 226, 242, 120);
    public static Color WALL_MORTAR = new Color(28, 35, 50, 70);
    public static Color WALL_OUTLINE = new Color(3, 5, 9, 170);
    public static final Color WALL_SHADOW = new Color(0, 0, 0, 175);

    // ---------------------------------------------------------------- Text
    public static Color TEXT = new Color(232, 237, 245);
    public static Color TEXT_MUTED = new Color(139, 152, 174);
    public static Color TEXT_DIM = new Color(86, 99, 121);
    public static Color TEXT_ON_ACCENT = new Color(6, 22, 28);

    // ---------------------------------------------------------------- Accents
    /** The single accent: player, exit portal, primary button, focus, rating. */
    public static Color ACCENT = new Color(84, 222, 236);
    public static Color ACCENT_DEEP = new Color(22, 132, 152);
    public static Color ACCENT_CORE = new Color(236, 254, 255);
    /** Reserved exclusively for hints. */
    public static Color HINT = new Color(255, 184, 76);

    // ---------------------------------------------------------------- Type
    public static final String FONT_FAMILY = pickFamily("Segoe UI", "Inter", "SF Pro Text", "Helvetica Neue", "Dialog");
    public static final Font TITLE = font(Font.BOLD, 30f);
    public static final Font SUBTITLE = font(Font.PLAIN, 13f);
    public static final Font STAT_NUMBER = font(Font.BOLD, 26f);
    public static final Font STAT_LABEL = tracked(font(Font.PLAIN, 11f), 0.04f);
    public static final Font BUTTON = font(Font.BOLD, 13f);
    public static final Font SEGMENT = font(Font.BOLD, 13f);
    public static final Font META = font(Font.PLAIN, 12f);
    public static final Font STATUS = font(Font.PLAIN, 13f);
    public static final Font KEYCAP = font(Font.BOLD, 11f);
    public static final Font KEY_LABEL = font(Font.PLAIN, 12f);
    public static final Font OVERLAY_TITLE = font(Font.BOLD, 40f);
    public static final Font OVERLAY_NUMBER = font(Font.BOLD, 28f);

    // ---------------------------------------------------------------- Metrics
    public static final int RADIUS_PANEL = 18;
    public static final int RADIUS_BUTTON = 10;
    public static final int RADIUS_KEYCAP = 6;
    public static final int GAP = 14;
    public static final int HEADER_H = 58;
    public static final int TOOLBAR_H = 50;
    public static final int FOOTER_H = 46;
    public static final int CONTROL_H = 34;
    /** Share of the board panel the maze tries to fill. */
    public static final double BOARD_FILL = 0.90;

    // ---------------------------------------------------------------- Motion
    // (seconds)
    public static final double MOVE_DURATION = 0.12;
    public static final double BUMP_DURATION = 0.17;
    public static final double TRAIL_LIFE = 0.38;
    public static final double HINT_STEP = 0.045;
    public static final double HINT_MAX_REVEAL = 1.1;
    public static final double HINT_HOLD = 4.0;
    public static final double HINT_FADE = 0.9;
    public static final double MAZE_TRANSITION = 0.45;
    public static final double STATUS_FADE = 0.28;
    public static final double OVERLAY_DELAY = 0.85;
    public static final double OVERLAY_IN = 0.40;

    // ---------------------------------------------------------------- Helpers
    public static Font font(int style, float size) {
        return new Font(FONT_FAMILY, style, 1).deriveFont(style, size);
    }

    public static Font tracked(Font base, float tracking) {
        return base.deriveFont(Map.of(TextAttribute.TRACKING, tracking));
    }

    public static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), clamp(a, 0, 255));
    }

    public static Color alpha(Color c, double factor) {
        return alpha(c, (int) Math.round(c.getAlpha() * clamp(factor, 0, 1)));
    }

    public static Color mix(Color a, Color b, double t) {
        double k = clamp(t, 0, 1);
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * k),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * k),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * k),
                (int) Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * k));
    }

    // ---------------------------------------------------------------- Shared
    // cached strokes & composites
    public static final BasicStroke STROKE_1 = new BasicStroke(1f);
    public static final BasicStroke STROKE_1_1 = new BasicStroke(1.1f);
    public static final BasicStroke STROKE_1_25 = new BasicStroke(1.25f);
    public static final BasicStroke STROKE_1_5 = new BasicStroke(1.5f);
    public static final BasicStroke STROKE_2 = new BasicStroke(2f);

    private static final AlphaComposite[] ALPHA_LUT = buildAlphaLut(64);

    private static AlphaComposite[] buildAlphaLut(int steps) {
        AlphaComposite[] lut = new AlphaComposite[steps + 1];
        for (int i = 0; i <= steps; i++) {
            lut[i] = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, i / (float) steps);
        }
        return lut;
    }

    /**
     * Mengembalikan {@link AlphaComposite} dari tabel pra-alokasi agar bebas
     * alokasi per frame.
     */
    public static AlphaComposite alphaComposite(double alpha) {
        int idx = (int) Math.round(clamp(alpha, 0, 1) * (ALPHA_LUT.length - 1));
        return ALPHA_LUT[idx];
    }

    /**
     * Membuat offscreen image yang selaras dengan format pixel layar aktif (lebih
     * cepat saat blit).
     */
    public static BufferedImage compatibleImage(GraphicsConfiguration gc, int w, int h, int transparency) {
        int pw = Math.max(1, w);
        int ph = Math.max(1, h);
        if (gc != null) {
            return gc.createCompatibleImage(pw, ph, transparency);
        }
        int type = transparency == Transparency.OPAQUE ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB_PRE;
        return new BufferedImage(pw, ph, type);
    }

    /**
     * Rendering hints ringan untuk loop per frame (mengutamakan kecepatan blit
     * cache).
     */
    public static void fastFrame(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_SPEED);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_SPEED);
        g.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_SPEED);
    }

    public static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
    }

    public static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public static double easeOutCubic(double t) {
        double k = 1 - clamp(t, 0, 1);
        return 1 - k * k * k;
    }

    public static double easeInOutCubic(double t) {
        double k = clamp(t, 0, 1);
        return k < 0.5 ? 4 * k * k * k : 1 - Math.pow(-2 * k + 2, 3) / 2;
    }

    public static double easeOutBack(double t) {
        double k = clamp(t, 0, 1) - 1;
        double s = 1.70158;
        return 1 + (s + 1) * k * k * k + s * k * k;
    }

    /** Frame-rate independent exponential approach toward a target. */
    public static double approach(double current, double target, double speed, double dt) {
        return target + (current - target) * Math.exp(-speed * dt);
    }

    private static String pickFamily(String... preferred) {
        Set<String> available;
        try {
            available = new HashSet<>(Arrays.asList(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        } catch (Throwable t) {
            return Font.SANS_SERIF;
        }
        for (String name : preferred) {
            if (available.contains(name))
                return name;
        }
        return Font.SANS_SERIF;
    }
}
