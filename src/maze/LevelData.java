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

/**
 * Representasi satu level maze secara modular: nomor urut, nama, tema zona, dan
 * layout grid.
 */
public record LevelData(int number, String name, LevelTheme theme, String... layout) {
    public int width() {
        return layout[0].length();
    }

    public int height() {
        return layout.length;
    }

    public Maze toMaze() {
        return new Maze(layout);
    }

    public String subtitle() {
        return "Level " + number + " · " + name + "  ·  " + theme.zoneName;
    }
}
