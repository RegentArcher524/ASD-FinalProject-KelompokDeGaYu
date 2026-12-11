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

import java.awt.Dimension;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/** Entry point. Run with: {@code java -cp out maze.MazeApp} */
public final class MazeApp {
    static final Maze DEMO = new Maze("S..#...", ".#.#.#.", "...#.#.", ".#...#E", ".......");

    private MazeApp() {
    }

    public static void main(String[] args) {
        // Crisp text on platforms that honour it.
        System.setProperty("awt.useSystemAAFontSettings", "on");

        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Maze Escape | ES234317");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.getContentPane().setBackground(Theme.BG_EDGE);
            frame.setContentPane(new ScreenManager());
            frame.pack();
            frame.setMinimumSize(new Dimension(1000, 700));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
