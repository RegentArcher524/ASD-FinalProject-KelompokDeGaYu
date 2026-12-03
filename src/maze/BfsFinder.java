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

        while (!queue.isEmpty()) {
            Cell current = queue.poll();
            // sampe tujuan dia stop
            if (current.equals(to)) {
                break;
            }
            // nge cek sekitarnya
            for (Cell next : maze.neighbours(current)) {
                // kalo belum pernah
                if (!parent.containsKey(next)) {
                    parent.put(next, current);
                    queue.add(next);
                }
            }
        }
        // kalo gaada tujuan atau tujuan tidak ketemu
        if (!parent.containsKey(to)) {
            return List.of();
        }
        // isi dulu jejak dari tujuan
        List<Cell> route = new ArrayList<>();
        for (Cell c = to; c != null; c = parent.get(c)) {
            route.add(c);
        }
        // balikin urutan karena start dari tujuan bukan dari titik awal
        Collections.reverse(route);
        return route;
    }
}