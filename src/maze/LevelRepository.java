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

import java.util.List;

/**
 * Katalog terpusat berisi seluruh data peta level.
 * Untuk menambah level baru, cukup tambahkan satu entri {@link LevelData} di
 * list {@code LEVELS}.
 */
public final class LevelRepository {
        private static final List<LevelData> LEVELS = List.of(
                        // Zona 1: Permukaan / Tanah (Level 1–2)
                        new LevelData(1, "Padang Awal", LevelTheme.SURFACE,
                                        "S..#...",
                                        ".#.#.#.",
                                        "...#.#.",
                                        ".#...#E",
                                        "......."),
                        new LevelData(2, "Jalan Setapak", LevelTheme.SURFACE,
                                        "S...#...#",
                                        ".##.#.#.#",
                                        "..#...#..",
                                        "#.##.###.",
                                        "#....#...",
                                        ".###.#.##",
                                        ".....#..E"),

                        // Zona 2: Gua Bawah Tanah (Level 3–4)
                        new LevelData(3, "Mulut Gua", LevelTheme.UNDERGROUND,
                                        "S.#.......#",
                                        "..#.#####.#",
                                        "#.#.#...#..",
                                        "#...#.#.##.",
                                        ".####.#....",
                                        ".#....####.",
                                        "...##.....E"),
                        new LevelData(4, "Lorong Gelap", LevelTheme.UNDERGROUND,
                                        "S..#......#",
                                        "##.#.####.#",
                                        "...#.#....#",
                                        ".#####.###.",
                                        ".#.....#..#",
                                        ".#.###.#.##",
                                        ".#.#...#...",
                                        "...#.#####.",
                                        "##.#......E"),

                        // Zona 3: Kota Bawah Tanah (Level 5–6)
                        new LevelData(5, "Gerbang Kuno", LevelTheme.UNDERGROUND_CITY,
                                        "S.#.....#...#",
                                        "..#.###.#.#.#",
                                        "#.#.#...#.#..",
                                        "#...#.###.##.",
                                        ".####.#...#..",
                                        ".#....#.#.#.#",
                                        ".#.####.#...#",
                                        ".#......####.",
                                        "...####.....E"),
                        new LevelData(6, "Distrik Neon", LevelTheme.UNDERGROUND_CITY,
                                        "...............",
                                        ".#.#####.#.###.",
                                        ".#.......#.#.#.",
                                        ".##....###...#.",
                                        ".....#...#.#.#.",
                                        ".###.###.#.#.#.",
                                        "...#...#.....#.",
                                        "##.###.#######.",
                                        "S#...#.....#.E.",
                                        ".###.#.#.#.#.#.",
                                        ".......#...#..."),

                        // Zona 4: Zona Lava (Level 7–8)
                        new LevelData(7, "Tebing Obsidian", LevelTheme.LAVA_ZONE,
                                        "S.#.....#.......#",
                                        "..#.###.#.#####.#",
                                        "#.#.#...#.#...#..",
                                        "#...#.###.#.#.##.",
                                        "###.#.....#.#....",
                                        "#...#######.####.",
                                        "###.#.....#....#.",
                                        "..#.#.###.####.#.",
                                        "#.#.#...#.#....#.",
                                        "#...###...#.####.",
                                        "#######.###.....E"),
                        new LevelData(8, "Inti Magma", LevelTheme.LAVA_ZONE,
                                        "...#.....#S........",
                                        "##.....#E#.######..",
                                        ".....#...#.#.......",
                                        ".#.#.#######.#####.",
                                        "...#.#.......#.....",
                                        ".#.#.#.#######.#.##",
                                        ".#...#...#.#.......",
                                        ".##.####.#.#.#.###.",
                                        ".....#...#.#.#.....",
                                        "####.#.###.#.#.###.",
                                        ".#...#.#.....#.#...",
                                        ".#...#.#.#####...##",
                                        ".......#..........."));

        private LevelRepository() {
        }

        public static List<LevelData> all() {
                return LEVELS;
        }

        public static int count() {
                return LEVELS.size();
        }

        public static LevelData get(int levelNumber) {
                return LEVELS.get(levelNumber - 1);
        }

        public static boolean hasNext(int levelNumber) {
                return levelNumber >= 1 && levelNumber < LEVELS.size();
        }
}
