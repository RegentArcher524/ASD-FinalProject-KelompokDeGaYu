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
