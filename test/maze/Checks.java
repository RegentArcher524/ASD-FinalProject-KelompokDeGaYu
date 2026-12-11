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

public final class Checks {
    static void require(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    // cek rute: ujung2nya bener, tiap langkah tetangga, panjangnya sesuai
    static void checkRoute(Maze m, List<Cell> route, Cell from, Cell to, int moves, String label) {
        require(route.size() == moves + 1, label + ": jumlah langkah");
        require(route.get(0).equals(from), label + ": awal rute");
        require(route.get(route.size() - 1).equals(to), label + ": akhir rute");
        for (int i = 0; i + 1 < route.size(); i++) {
            require(m.neighbours(route.get(i)).contains(route.get(i + 1)), label + ": langkah ke-" + i);
        }
    }

    public static void main(String[] args) {
        Maze m = new Maze("S#E", "...");
        GameState g = new GameState(m, new BfsFinder());
        require(!m.open(new Cell(0, 1)), "wall");
        require(!m.open(new Cell(-1, 0)), "boundary");
        require(m.open(m.exit()), "exit is walkable");
        require(g.moves() == 0 && g.player().equals(m.start()), "initial state");
        System.out.println("Supplied model checks passed.");
        if (args.length == 0) return;
        require(m.neighbours(m.start()).equals(List.of(new Cell(1, 0))), "A: neighbours");
        require(!g.move(0, 1) && g.moves() == 0, "B: wall leaves state unchanged");
        require(g.move(1, 0) && g.moves() == 1, "B: legal move");
        g.reset();
        List<Cell> route = g.route();
        require(route.size() == 5 && route.get(0).equals(m.start())
                && route.get(4).equals(m.exit()), "C: four-step detour");
        System.out.println("First three milestones passed.");

        week2();
        System.out.println("Week 2 checks passed.");

        week3();
        System.out.println("Week 3 checks passed.");
    }

    static void week2() {
        BfsFinder bfs = new BfsFinder();

        // S#E / ... -> muter 4 langkah
        Maze detour = new Maze("S#E", "...");
        GameState g = new GameState(detour, bfs);
        checkRoute(detour, g.route(), detour.start(), detour.exit(), 4, "detour");
        require(g.route().get(1).equals(new Cell(1, 0)), "detour: hint dari (0,0) ke bawah");

        // minta hint berkali2 ga boleh ngubah posisi & moves
        g.route();
        g.route();
        require(g.player().equals(detour.start()) && g.moves() == 0, "detour: hint ga ngubah state");

        // jalan ke (1,1), hint harus ke kanan
        g.move(1, 0);
        g.move(0, 1);
        require(g.player().equals(new Cell(1, 1)), "detour: posisi (1,1)");
        List<Cell> r = g.route();
        checkRoute(detour, r, new Cell(1, 1), detour.exit(), 2, "detour dari (1,1)");
        require(r.get(1).equals(new Cell(1, 2)), "detour: hint dari (1,1) ke kanan");
        require(g.moves() == 2, "detour: moves tetap 2 setelah hint");

        // S. / .E ada cycle, harus tetep berhenti, 2 langkah
        Maze loop = new Maze("S.", ".E");
        List<Cell> lr = bfs.path(loop, loop.start(), loop.exit());
        checkRoute(loop, lr, loop.start(), loop.exit(), 2, "loop");
        Cell first = lr.get(1);
        require(first.equals(new Cell(0, 1)) || first.equals(new Cell(1, 0)), "loop: langkah pertama legal");

        // S#E satu baris -> ga ada jalan
        Maze blocked = new Maze("S#E");
        require(bfs.path(blocked, blocked.start(), blocked.exit()).isEmpty(), "blocked: rute kosong");

        // titik awal = tujuan -> singleton, 0 langkah
        Cell c = new Cell(1, 1);
        require(bfs.path(detour, c, c).equals(List.of(c)), "endpoint sama: singleton");

        // SE satu baris
        Maze se = new Maze("SE");
        GameState s = new GameState(se, bfs);
        require(!s.move(0, -1) && s.moves() == 0, "SE: kiri ga ngaruh");
        require(!s.move(1, 1) && s.moves() == 0, "SE: diagonal ga ngaruh");
        require(s.move(0, 1) && s.won() && s.moves() == 1, "SE: kanan menang");
        require(!s.move(0, -1) && s.moves() == 1 && s.won(), "SE: setelah menang ga bisa gerak");
        s.reset();
        require(s.player().equals(se.start()) && s.moves() == 0, "SE: restart");

        // rute di peta DEMO juga harus valid
        Maze demo = MazeApp.DEMO;
        List<Cell> dr = bfs.path(demo, demo.start(), demo.exit());
        require(!dr.isEmpty(), "demo: ada rute");
        checkRoute(demo, dr, demo.start(), demo.exit(), dr.size() - 1, "demo");
    }

    static void week3() {
        BfsFinder bfs = new BfsFinder();
        Maze m = new Maze("S#E", "...");
        GameState g = new GameState(m, bfs);
        require("bawah".equals(g.hintDirection()), "W3: dari start arahnya bawah");
        g.move(1, 0);
        g.move(0, 1);
        require("kanan".equals(g.hintDirection()), "W3: dari (1,1) arahnya kanan");
        require(g.player().equals(new Cell(1, 1)) && g.moves() == 2, "W3: hint ga ngubah state");

        // exit ga kejangkau -> null
        GameState blocked = new GameState(new Maze("S#E"), bfs);
        require(blocked.hintDirection() == null, "W3: buntu ga ada arah");

        // udah menang -> null
        GameState se = new GameState(new Maze("SE"), bfs);
        se.move(0, 1);
        require(se.won() && se.hintDirection() == null, "W3: udah di exit ga ada arah");
    }
}