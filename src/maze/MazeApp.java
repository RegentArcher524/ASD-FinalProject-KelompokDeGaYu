package maze;

import java.awt.Dimension;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/** Entry point. Run with: {@code java -cp out maze.MazeApp} */
public final class MazeApp {
    static final Maze DEMO = new Maze("S..#...", ".#.#.#.", "...#.#.", ".#...#E", ".......");

    private MazeApp() {}

    public static void main(String[] args) {
        // Crisp text on platforms that honour it.
        System.setProperty("awt.useSystemAAFontSettings", "on");

        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Maze Escape | ES234317");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.getContentPane().setBackground(Theme.BG_EDGE);
            frame.setContentPane(new GamePanel(new GameState(DEMO, new BfsFinder())));
            frame.pack();
            frame.setMinimumSize(new Dimension(1000, 700));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
