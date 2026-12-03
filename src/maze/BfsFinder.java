package maze;

import java.util.*;

public final class BfsFinder implements PathFinder {

    // TODO C: FIFO frontier, discovery record, parents, then route reconstruction.

    @Override
    public List<Cell> path(Maze maze, Cell from, Cell to) {
        // buat berhentiin
        if (from.equals(to)) {
            return List.of(from);
        }

        Queue<Cell> queue = new LinkedList<>();
        Map<Cell, Cell> parent = new HashMap<>();
        // iterasi 0
        queue.add(from);
        parent.put(from, null);

    }
}