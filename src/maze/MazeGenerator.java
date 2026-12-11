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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Random;

/**
 * Generates dynamic, guaranteed-solvable mazes with varied walls, braided
 * paths,
 * and randomized start/exit positions.
 */
public final class MazeGenerator {
    private static final int[][] DIRS = { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } };
    private static final Random RNG = new Random();

    public enum Preset {
        DEMO("Classic Demo (7x5)", 5, 7, true),
        COMPACT("Dynamic Small (9x7)", 7, 9, false),
        STANDARD("Dynamic Medium (13x9)", 9, 13, false),
        LARGE("Dynamic Large (17x11)", 11, 17, false);

        private final String label;
        private final int rows;
        private final int cols;
        private final boolean fixedDemo;

        Preset(String label, int rows, int cols, boolean fixedDemo) {
            this.label = label;
            this.rows = rows;
            this.cols = cols;
            this.fixedDemo = fixedDemo;
        }

        public boolean isFixedDemo() {
            return fixedDemo;
        }

        public int rows() {
            return rows;
        }

        public int cols() {
            return cols;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private MazeGenerator() {
    }

    public static Maze create(Preset preset) {
        if (preset.isFixedDemo()) {
            return MazeApp.DEMO;
        }
        return generate(preset.rows(), preset.cols());
    }

    /**
     * Builds an odd-dimension full-bleed maze with randomized corridors, controlled
     * loops
     * (so BFS has meaningful junctions), and far-apart dynamic start & exit cells.
     */
    public static Maze generate(int height, int width) {
        int rows = Math.max(5, height % 2 == 0 ? height + 1 : height);
        int cols = Math.max(5, width % 2 == 0 ? width + 1 : width);

        char[][] grid = new char[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                grid[r][c] = '#';
            }
        }

        // Start carving from a random even cell
        int startR = RNG.nextInt((rows + 1) / 2) * 2;
        int startC = RNG.nextInt((cols + 1) / 2) * 2;
        grid[startR][startC] = '.';

        List<int[]> stack = new ArrayList<>();
        stack.add(new int[] { startR, startC });

        while (!stack.isEmpty()) {
            int[] cur = stack.get(stack.size() - 1);
            List<int[]> unvisited = new ArrayList<>();
            for (int[] d : DIRS) {
                int nr = cur[0] + d[0] * 2;
                int nc = cur[1] + d[1] * 2;
                if (nr >= 0 && nr < rows && nc >= 0 && nc < cols && grid[nr][nc] == '#') {
                    unvisited.add(new int[] { nr, nc, cur[0] + d[0], cur[1] + d[1] });
                }
            }
            if (unvisited.isEmpty()) {
                stack.remove(stack.size() - 1);
            } else {
                int[] pick = unvisited.get(RNG.nextInt(unvisited.size()));
                grid[pick[2]][pick[3]] = '.';
                grid[pick[0]][pick[1]] = '.';
                stack.add(new int[] { pick[0], pick[1] });
            }
        }

        // Open ~16% of internal separating walls to create loops and alternate routes
        // for BFS
        List<int[]> removableWalls = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (grid[r][c] != '#')
                    continue;
                boolean horizontalBridge = c > 0 && c + 1 < cols && grid[r][c - 1] == '.' && grid[r][c + 1] == '.';
                boolean verticalBridge = r > 0 && r + 1 < rows && grid[r - 1][c] == '.' && grid[r + 1][c] == '.';
                if (horizontalBridge ^ verticalBridge) {
                    removableWalls.add(new int[] { r, c });
                }
            }
        }
        Collections.shuffle(removableWalls, RNG);
        int extraOpenings = Math.max(1, (int) Math.round(removableWalls.size() * 0.16));
        for (int i = 0; i < Math.min(extraOpenings, removableWalls.size()); i++) {
            int[] w = removableWalls.get(i);
            grid[w[0]][w[1]] = '.';
        }

        // Pick dynamic Start (prefer perimeter open cells for natural entrance feel)
        List<Cell> openCells = collectOpen(grid);
        List<Cell> edgeOpen = new ArrayList<>();
        for (Cell cell : openCells) {
            if (cell.row() == 0 || cell.row() == rows - 1 || cell.col() == 0 || cell.col() == cols - 1) {
                edgeOpen.add(cell);
            }
        }
        List<Cell> startPool = edgeOpen.isEmpty() ? openCells : edgeOpen;
        Cell start = startPool.get(RNG.nextInt(startPool.size()));

        // Pick dynamic Exit among the farthest reachable cells from Start
        Cell exit = pickFarCell(grid, start, null);

        grid[start.row()][start.col()] = 'S';
        grid[exit.row()][exit.col()] = 'E';
        return toMaze(grid);
    }

    /**
     * Dynamically relocates the exit E to a different reachable open cell while
     * keeping walls intact.
     */
    public static Maze relocateExit(Maze current) {
        char[][] grid = extractGrid(current);
        Cell start = current.start();
        Cell oldExit = current.exit();
        grid[oldExit.row()][oldExit.col()] = '.';
        grid[start.row()][start.col()] = '.';

        Cell newExit = pickFarCell(grid, start, oldExit);
        grid[start.row()][start.col()] = 'S';
        grid[newExit.row()][newExit.col()] = 'E';
        return toMaze(grid);
    }

    private static char[][] extractGrid(Maze maze) {
        int rows = maze.height();
        int cols = maze.width();
        char[][] grid = new char[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                Cell p = new Cell(r, c);
                grid[r][c] = maze.open(p) ? '.' : '#';
            }
        }
        return grid;
    }

    private static List<Cell> collectOpen(char[][] grid) {
        List<Cell> cells = new ArrayList<>();
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[0].length; c++) {
                if (grid[r][c] != '#') {
                    cells.add(new Cell(r, c));
                }
            }
        }
        return cells;
    }

    private static Cell pickFarCell(char[][] grid, Cell origin, Cell avoid) {
        int rows = grid.length;
        int cols = grid[0].length;
        Map<Cell, Integer> dist = new HashMap<>();
        Queue<Cell> q = new ArrayDeque<>();
        dist.put(origin, 0);
        q.add(origin);

        int maxDist = 0;
        while (!q.isEmpty()) {
            Cell cur = q.poll();
            int d = dist.get(cur);
            if (d > maxDist)
                maxDist = d;
            for (int[] dir : DIRS) {
                int nr = cur.row() + dir[0];
                int nc = cur.col() + dir[1];
                if (nr >= 0 && nr < rows && nc >= 0 && nc < cols && grid[nr][nc] != '#') {
                    Cell next = new Cell(nr, nc);
                    if (!dist.containsKey(next)) {
                        dist.put(next, d + 1);
                        q.add(next);
                    }
                }
            }
        }

        int threshold = Math.max(1, (int) Math.floor(maxDist * 0.72));
        List<Cell> candidates = new ArrayList<>();
        for (Map.Entry<Cell, Integer> entry : dist.entrySet()) {
            Cell cell = entry.getKey();
            if (!cell.equals(origin) && !cell.equals(avoid) && entry.getValue() >= threshold) {
                candidates.add(cell);
            }
        }
        if (candidates.isEmpty()) {
            for (Cell cell : dist.keySet()) {
                if (!cell.equals(origin) && !cell.equals(avoid)) {
                    candidates.add(cell);
                }
            }
        }
        if (candidates.isEmpty()) {
            return avoid != null ? avoid : origin;
        }
        return candidates.get(RNG.nextInt(candidates.size()));
    }

    private static Maze toMaze(char[][] grid) {
        String[] lines = new String[grid.length];
        for (int r = 0; r < grid.length; r++) {
            lines[r] = new String(grid[r]);
        }
        return new Maze(lines);
    }
}
