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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class GameState {
    private final Maze maze;
    private final PathFinder finder;
    private Cell player;
    private int moves;

    /**
     * Current trail from the start to the player (a stack: last element = player).
     */
    private final List<Cell> history = new ArrayList<>();
    /**
     * Every cell ever stepped on since the last reset, including abandoned
     * branches.
     */
    private final Set<Cell> visited = new LinkedHashSet<>();

    public GameState(Maze maze, PathFinder finder) {
        this.maze = maze;
        this.finder = finder;
        reset();
    }

    public Maze maze() {
        return maze;
    }

    public Cell player() {
        return player;
    }

    public int moves() {
        return moves;
    }

    public boolean won() {
        return player.equals(maze.exit());
    }

    public void reset() {
        player = maze.start();
        moves = 0;
        history.clear();
        history.add(player);
        visited.clear();
        visited.add(player);
    }

    /** Return true only when the move is applied. */
    public boolean move(int dr, int dc) {
        if (won()) {
            return false;
        }

        Cell next = player.offset(dr, dc);
        if (maze.neighbours(player).contains(next)) {
            // Walking back onto the previous trail cell counts as backtracking.
            if (history.size() >= 2 && history.get(history.size() - 2).equals(next)) {
                history.remove(history.size() - 1);
            } else {
                history.add(next);
            }
            visited.add(next);
            player = next;
            moves++;
            return true;
        }

        return false;
    }

    /**
     * Steps back to the previous cell on the trail. Return true only when applied.
     */
    public boolean backtrack() {
        if (won() || history.size() < 2) {
            return false;
        }
        history.remove(history.size() - 1);
        player = history.get(history.size() - 1);
        moves++;
        return true;
    }

    public boolean canBacktrack() {
        return !won() && history.size() >= 2;
    }

    /** Trail from the start to the player, oldest first. */
    public List<Cell> history() {
        return Collections.unmodifiableList(history);
    }

    /** All cells stepped on since the last reset. */
    public Set<Cell> visited() {
        return Collections.unmodifiableSet(visited);
    }

    public List<Cell> route() {
        return finder.path(maze, player, maze.exit());
    }

    // fitur week 3: nama arah buat hint, biar pemain ga cuma liat tanda +
    // null kalau ga ada langkah berikutnya (udah di exit / exit ga kejangkau)
    public String hintDirection() {
        List<Cell> r = route();
        if (r.size() < 2) {
            return null;
        }
        Cell next = r.get(1);
        if (next.row() < player.row())
            return "atas";
        if (next.row() > player.row())
            return "bawah";
        if (next.col() < player.col())
            return "kiri";
        return "kanan";
    }
}
