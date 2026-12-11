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

import java.awt.CardLayout;
import java.awt.Dimension;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Pengelola navigasi layar berbasis state ({@link GameScreen}: MENU,
 * LEVEL_SELECT, PLAYING, WIN).
 * Membungkus {@link GamePanel} lama sebagai lapisan luar agar logika inti maze
 * tetap utuh.
 */
public final class ScreenManager extends JPanel implements GamePanel.LevelCallbacks {
    private static final String CARD_MENU = "MENU";
    private static final String CARD_INTRO = "INTRO";
    private static final String CARD_LEVEL_SELECT = "LEVEL_SELECT";
    private static final String CARD_PLAY = "PLAY";
    private static final String CARD_ENDING = "ENDING";

    private final CardLayout cards = new CardLayout();
    private final LevelProgress progress = new LevelProgress(LevelRepository.count());

    private final MainMenuPanel menuPanel;
    private final OpeningScenePanel openingPanel;
    private final LevelSelectPanel levelSelectPanel;
    private final GamePanel gamePanel;
    private final WinOverlayPanel winOverlay;
    private final EndingPanel endingPanel;
    private Timer endingDelayTimer;

    private GameScreen currentScreen = GameScreen.MENU;
    private LevelData currentLevel;

    public ScreenManager() {
        setLayout(cards);
        setOpaque(true);
        setPreferredSize(new Dimension(1180, 820));

        menuPanel = new MainMenuPanel(progress, this::handleStartFromMenu, this::startFreePlay);
        levelSelectPanel = new LevelSelectPanel(progress, this::startLevel, this::showMenu, this::showOpeningScene);
        openingPanel = new OpeningScenePanel(this::finishOpeningScene, levelSelectPanel::captureTransitionFrame);
        gamePanel = new GamePanel(new GameState(MazeApp.DEMO, new BfsFinder()));
        gamePanel.setLevelCallbacks(this);
        winOverlay = new WinOverlayPanel(this::nextLevel, this::replayLevel, this::showLevelSelect);
        endingPanel = new EndingPanel(progress, this::showLevelSelect, this::showMenu);

        // JLayeredPane dipakai agar pop-up WIN tampil langsung di atas papan game
        // beserta efek konfetinya.
        JLayeredPane playLayer = new JLayeredPane() {
            @Override
            public void doLayout() {
                int w = getWidth();
                int h = getHeight();
                gamePanel.setBounds(0, 0, w, h);
                winOverlay.setBounds(0, 0, w, h);
            }
        };
        playLayer.add(gamePanel, JLayeredPane.DEFAULT_LAYER);
        playLayer.add(winOverlay, JLayeredPane.PALETTE_LAYER);

        add(menuPanel, CARD_MENU);
        add(openingPanel, CARD_INTRO);
        add(levelSelectPanel, CARD_LEVEL_SELECT);
        add(playLayer, CARD_PLAY);
        add(endingPanel, CARD_ENDING);

        showMenu();
    }

    public GameScreen currentScreen() {
        return currentScreen;
    }

    private void cancelEndingDelay() {
        if (endingDelayTimer != null) {
            endingDelayTimer.stop();
            endingDelayTimer = null;
        }
    }

    private void handleStartFromMenu() {
        // Putar cerita pembuka otomatis saat pemain menekan "Start" untuk pertama kali.
        if (!progress.isIntroSeen()) {
            showOpeningScene();
        } else {
            showLevelSelect();
        }
    }

    private void finishOpeningScene() {
        progress.markIntroSeen();
        levelSelectPanel.triggerArrivalPulse();
        showLevelSelect();
    }

    public void showOpeningScene() {
        cancelEndingDelay();
        currentScreen = GameScreen.INTRO;
        Theme.resetDefault();
        setBackground(Theme.BG_EDGE);
        winOverlay.hideWin();
        endingPanel.setActive(false);
        gamePanel.setInputEnabled(false);
        gamePanel.setLoopRunning(false);
        menuPanel.setActive(false);
        levelSelectPanel.setActive(false);
        openingPanel.setActive(true);
        cards.show(this, CARD_INTRO);
        SwingUtilities.invokeLater(openingPanel::requestFocusInWindow);
    }

    public void showMenu() {
        cancelEndingDelay();
        currentScreen = GameScreen.MENU;
        currentLevel = null;
        Theme.resetDefault();
        setBackground(Theme.BG_EDGE);
        winOverlay.hideWin();
        openingPanel.setActive(false);
        endingPanel.setActive(false);
        gamePanel.setInputEnabled(false);
        gamePanel.setLoopRunning(false);
        levelSelectPanel.setActive(false);
        menuPanel.setActive(true);
        cards.show(this, CARD_MENU);
        SwingUtilities.invokeLater(menuPanel::requestFocusInWindow);
    }

    public void showLevelSelect() {
        cancelEndingDelay();
        currentScreen = GameScreen.LEVEL_SELECT;
        Theme.resetDefault();
        setBackground(Theme.BG_EDGE);
        winOverlay.hideWin();
        openingPanel.setActive(false);
        endingPanel.setActive(false);
        gamePanel.setInputEnabled(false);
        gamePanel.setLoopRunning(false);
        menuPanel.setActive(false);
        levelSelectPanel.setActive(true);
        cards.show(this, CARD_LEVEL_SELECT);
        SwingUtilities.invokeLater(levelSelectPanel::requestFocusInWindow);
    }

    public void startLevel(LevelData level) {
        if (!progress.isUnlocked(level.number())) {
            return;
        }
        cancelEndingDelay();
        currentLevel = level;
        currentScreen = GameScreen.PLAYING;
        // Terapkan palet warna tema sesuai zona level yang dipilih.
        Theme.apply(level.theme());
        setBackground(Theme.BG_EDGE);

        menuPanel.setActive(false);
        openingPanel.setActive(false);
        levelSelectPanel.setActive(false);
        endingPanel.setActive(false);
        winOverlay.hideWin();
        gamePanel.startLevel(level);
        gamePanel.setLoopRunning(true);
        gamePanel.setInputEnabled(true);
        cards.show(this, CARD_PLAY);
        SwingUtilities.invokeLater(gamePanel::requestFocusInWindow);
    }

    public void startFreePlay() {
        cancelEndingDelay();
        currentLevel = null;
        currentScreen = GameScreen.PLAYING;
        Theme.resetDefault();
        setBackground(Theme.BG_EDGE);

        menuPanel.setActive(false);
        openingPanel.setActive(false);
        levelSelectPanel.setActive(false);
        endingPanel.setActive(false);
        winOverlay.hideWin();
        gamePanel.startFreePlay();
        gamePanel.setLoopRunning(true);
        gamePanel.setInputEnabled(true);
        cards.show(this, CARD_PLAY);
        SwingUtilities.invokeLater(gamePanel::requestFocusInWindow);
    }

    /**
     * Membuka layar penutup & End Credits khusus setelah level terakhir selesai.
     */
    public void showEnding(LevelData level, int moves, int optimalMoves, int hintsUsed, int stars) {
        cancelEndingDelay();
        currentScreen = GameScreen.ENDING;
        winOverlay.hideWin();
        menuPanel.setActive(false);
        openingPanel.setActive(false);
        levelSelectPanel.setActive(false);
        gamePanel.setInputEnabled(false);
        gamePanel.setLoopRunning(false);
        endingPanel.showEnding(level, moves, optimalMoves, hintsUsed, stars);
        cards.show(this, CARD_ENDING);
        SwingUtilities.invokeLater(endingPanel::requestFocusInWindow);
    }

    private void nextLevel() {
        if (currentLevel != null && LevelRepository.hasNext(currentLevel.number())) {
            startLevel(LevelRepository.get(currentLevel.number() + 1));
        }
    }

    private void replayLevel() {
        if (currentLevel == null)
            return;
        currentScreen = GameScreen.PLAYING;
        winOverlay.hideWin();
        gamePanel.restart();
        gamePanel.setInputEnabled(true);
        SwingUtilities.invokeLater(gamePanel::requestFocusInWindow);
    }

    @Override
    public void onLevelWon(LevelData level, int moves, int optimalMoves, int hintsUsed, int stars) {
        // Kunci input papan game selama perayaan berlangsung.
        gamePanel.setInputEnabled(false);
        boolean unlockedNext = progress.completeLevel(level.number(), stars);
        boolean hasNext = LevelRepository.hasNext(level.number());
        if (!hasNext) {
            // Level terakhir: beri jeda singkat untuk selebrasi konfeti lalu buka layar
            // Ending & End Credits.
            currentScreen = GameScreen.ENDING;
            cancelEndingDelay();
            endingDelayTimer = new Timer(850, e -> showEnding(level, moves, optimalMoves, hintsUsed, stars));
            endingDelayTimer.setRepeats(false);
            endingDelayTimer.start();
            return;
        }
        currentScreen = GameScreen.WIN;
        winOverlay.showWin(level, moves, optimalMoves, hintsUsed, stars, true, unlockedNext);
        SwingUtilities.invokeLater(winOverlay::requestFocusInWindow);
    }

    @Override
    public void onBackRequested() {
        if (currentLevel != null) {
            showLevelSelect();
        } else {
            showMenu();
        }
    }
}
