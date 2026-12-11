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

/**
 * Konfigurasi palet warna visual untuk setiap zona level.
 * Dipisahkan dari logika game agar tema mudah ditambah atau diubah.
 */
public enum LevelTheme {
        SURFACE(
                        "Permukaan / Tanah",
                        "Zona 1 · Level 1–2",
                        "Jejak tanah liat di antara dinding rumput segar",
                        // Background
                        new Color(35, 59, 42),
                        new Color(22, 38, 27),
                        new Color(11, 20, 14),
                        // Surfaces
                        new Color(22, 34, 24, 228),
                        new Color(14, 21, 15, 238),
                        new Color(196, 235, 174, 28),
                        // Floor (tanah)
                        new Color(74, 55, 40),
                        new Color(48, 34, 24),
                        new Color(235, 210, 175, 24),
                        new Color(162, 214, 128, 42),
                        // Walls (rumput di atas, tanah di sisi depan)
                        new Color(111, 168, 82),
                        new Color(70, 115, 50),
                        new Color(122, 84, 56),
                        new Color(75, 50, 32),
                        new Color(196, 238, 152, 135),
                        new Color(42, 68, 28, 65),
                        new Color(18, 24, 14, 185),
                        // Text
                        new Color(242, 245, 236),
                        new Color(184, 199, 174),
                        new Color(124, 143, 114),
                        new Color(16, 32, 11),
                        // Accent & hint
                        new Color(140, 230, 103),
                        new Color(59, 140, 42),
                        new Color(242, 255, 232),
                        new Color(255, 210, 76),
                        // Level Select banner tint
                        new Color(38, 68, 42, 210),
                        new Color(21, 36, 24, 225)),
        UNDERGROUND(
                        "Gua Bawah Tanah",
                        "Zona 2 · Level 3–4",
                        "Lorong batu gelap dan lembap jauh di bawah permukaan",
                        // Background
                        new Color(35, 41, 51),
                        new Color(20, 24, 32),
                        new Color(8, 10, 14),
                        // Surfaces
                        new Color(19, 23, 30, 230),
                        new Color(11, 13, 18, 240),
                        new Color(186, 204, 228, 22),
                        // Floor (batu gua)
                        new Color(29, 34, 43),
                        new Color(15, 18, 24),
                        new Color(175, 190, 212, 18),
                        new Color(190, 205, 225, 18),
                        // Walls (granit redup)
                        new Color(110, 118, 133),
                        new Color(71, 78, 91),
                        new Color(54, 60, 71),
                        new Color(29, 33, 41),
                        new Color(182, 194, 212, 95),
                        new Color(20, 24, 32, 90),
                        new Color(4, 5, 8, 195),
                        // Text
                        new Color(228, 232, 240),
                        new Color(153, 163, 181),
                        new Color(98, 108, 125),
                        new Color(12, 24, 36),
                        // Accent & hint
                        new Color(108, 196, 255),
                        new Color(42, 110, 166),
                        new Color(235, 247, 255),
                        new Color(255, 184, 76),
                        // Level Select banner tint
                        new Color(34, 42, 56, 210),
                        new Color(17, 21, 29, 225)),
        UNDERGROUND_CITY(
                        "Kota Bawah Tanah",
                        "Zona 3 · Level 5–6",
                        "Reruntuhan bata tua berukir dengan cahaya neon kuno",
                        // Background
                        new Color(37, 27, 61),
                        new Color(21, 16, 38),
                        new Color(9, 6, 18),
                        // Surfaces
                        new Color(23, 17, 41, 230),
                        new Color(13, 9, 24, 240),
                        new Color(186, 136, 255, 32),
                        // Floor (ubin kota tua)
                        new Color(31, 24, 54),
                        new Color(17, 13, 32),
                        new Color(178, 128, 255, 28),
                        new Color(60, 242, 255, 44),
                        // Walls (bata ungu tua + celah neon cyan)
                        new Color(106, 82, 148),
                        new Color(67, 50, 102),
                        new Color(55, 38, 89),
                        new Color(30, 20, 54),
                        new Color(196, 138, 255, 135),
                        new Color(42, 224, 248, 56),
                        new Color(10, 6, 22, 200),
                        // Text
                        new Color(239, 234, 255),
                        new Color(178, 165, 212),
                        new Color(117, 104, 153),
                        new Color(6, 29, 38),
                        // Accent & hint
                        new Color(60, 242, 255),
                        new Color(14, 140, 168),
                        new Color(232, 254, 255),
                        new Color(255, 224, 92),
                        // Level Select banner tint
                        new Color(45, 31, 78, 212),
                        new Color(21, 14, 39, 228)),
        LAVA_ZONE(
                        "Zona Lava",
                        "Zona 4 · Level 7–8",
                        "Dinding obsidian retak di atas aliran bara menyala",
                        // Background
                        new Color(59, 22, 15),
                        new Color(33, 11, 8),
                        new Color(14, 4, 3),
                        // Surfaces
                        new Color(34, 14, 11, 230),
                        new Color(19, 8, 6, 240),
                        new Color(255, 118, 56, 36),
                        // Floor (basal gelap hangat)
                        new Color(46, 20, 16),
                        new Color(25, 9, 7),
                        new Color(255, 118, 48, 30),
                        new Color(255, 96, 36, 56),
                        // Walls (obsidian + celah magma)
                        new Color(92, 72, 76),
                        new Color(56, 42, 46),
                        new Color(74, 34, 28),
                        new Color(34, 13, 11),
                        new Color(255, 136, 68, 178),
                        new Color(255, 88, 28, 122),
                        new Color(8, 2, 2, 215),
                        // Text
                        new Color(255, 240, 232),
                        new Color(209, 164, 150),
                        new Color(143, 100, 88),
                        new Color(38, 10, 2),
                        // Accent & hint
                        new Color(255, 107, 43),
                        new Color(184, 41, 20),
                        new Color(255, 242, 214),
                        new Color(255, 240, 102),
                        // Level Select banner tint
                        new Color(72, 24, 16, 212),
                        new Color(32, 10, 7, 228));

        public final String zoneName;
        public final String rangeLabel;
        public final String description;

        public final Color bgCenter, bgMid, bgEdge;
        public final Color panel, panelInset, panelBorder;
        public final Color floorCenter, floorEdge, floorGrid, floorRim;
        public final Color wallTopLight, wallTopDark, wallFaceTop, wallFaceBottom, wallRim, wallMortar, wallOutline;
        public final Color text, textMuted, textDim, textOnAccent;
        public final Color accent, accentDeep, accentCore, hint;
        public final Color bannerTop, bannerBottom;

        LevelTheme(
                        String zoneName, String rangeLabel, String description,
                        Color bgCenter, Color bgMid, Color bgEdge,
                        Color panel, Color panelInset, Color panelBorder,
                        Color floorCenter, Color floorEdge, Color floorGrid, Color floorRim,
                        Color wallTopLight, Color wallTopDark, Color wallFaceTop, Color wallFaceBottom,
                        Color wallRim, Color wallMortar, Color wallOutline,
                        Color text, Color textMuted, Color textDim, Color textOnAccent,
                        Color accent, Color accentDeep, Color accentCore, Color hint,
                        Color bannerTop, Color bannerBottom) {
                this.zoneName = zoneName;
                this.rangeLabel = rangeLabel;
                this.description = description;
                this.bgCenter = bgCenter;
                this.bgMid = bgMid;
                this.bgEdge = bgEdge;
                this.panel = panel;
                this.panelInset = panelInset;
                this.panelBorder = panelBorder;
                this.floorCenter = floorCenter;
                this.floorEdge = floorEdge;
                this.floorGrid = floorGrid;
                this.floorRim = floorRim;
                this.wallTopLight = wallTopLight;
                this.wallTopDark = wallTopDark;
                this.wallFaceTop = wallFaceTop;
                this.wallFaceBottom = wallFaceBottom;
                this.wallRim = wallRim;
                this.wallMortar = wallMortar;
                this.wallOutline = wallOutline;
                this.text = text;
                this.textMuted = textMuted;
                this.textDim = textDim;
                this.textOnAccent = textOnAccent;
                this.accent = accent;
                this.accentDeep = accentDeep;
                this.accentCore = accentCore;
                this.hint = hint;
                this.bannerTop = bannerTop;
                this.bannerBottom = bannerBottom;
        }
}
