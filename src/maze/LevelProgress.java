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

import java.util.HashMap;
import java.util.Map;
import java.util.prefs.Preferences;

/**
 * Menyimpan progres pembukaan (unlock) level dan rekor bintang terbaik per
 * level.
 * Secara default hanya Level 1 yang terbuka; progres disimpan otomatis memakai
 * {@link Preferences}.
 */
public final class LevelProgress {
    private static final String KEY_UNLOCKED = "highest_unlocked_level";
    private static final String KEY_STARS_PREFIX = "level_stars_";
    private static final String KEY_INTRO_SEEN = "opening_intro_seen";

    private final int totalLevels;
    private final Preferences prefs;
    private int highestUnlocked = 1;
    private boolean introSeen;
    private final Map<Integer, Integer> bestStars = new HashMap<>();

    /** Membuat penyimpanan progres persisten (tersimpan walau aplikasi ditutup). */
    public LevelProgress(int totalLevels) {
        this(totalLevels, Preferences.userNodeForPackage(LevelProgress.class));
    }

    /**
     * Konstruktor opsional tanpa persistensi (pass {@code null}) untuk kebutuhan
     * pengujian.
     */
    LevelProgress(int totalLevels, Preferences prefs) {
        this.totalLevels = Math.max(1, totalLevels);
        this.prefs = prefs;
        load();
    }

    public int highestUnlocked() {
        return highestUnlocked;
    }

    public boolean isIntroSeen() {
        return introSeen;
    }

    public void markIntroSeen() {
        if (introSeen)
            return;
        introSeen = true;
        if (prefs != null) {
            prefs.putBoolean(KEY_INTRO_SEEN, true);
            flush();
        }
    }

    public boolean isUnlocked(int levelNumber) {
        return levelNumber >= 1 && levelNumber <= highestUnlocked;
    }

    public boolean isCompleted(int levelNumber) {
        return bestStars(levelNumber) > 0;
    }

    public int bestStars(int levelNumber) {
        return bestStars.getOrDefault(levelNumber, 0);
    }

    public int totalStars() {
        int sum = 0;
        for (int i = 1; i <= totalLevels; i++) {
            sum += bestStars(i);
        }
        return sum;
    }

    public int maxStars() {
        return totalLevels * 3;
    }

    public int completedCount() {
        int count = 0;
        for (int i = 1; i <= totalLevels; i++) {
            if (isCompleted(i))
                count++;
        }
        return count;
    }

    /**
     * Mencatat penyelesaian level, menyimpan bintang terbaik, dan membuka level
     * berikutnya.
     * Mengembalikan {@code true} jika aksi ini baru saja membuka level baru.
     */
    public boolean completeLevel(int levelNumber, int starsEarned) {
        if (levelNumber < 1 || levelNumber > totalLevels) {
            return false;
        }
        int clampedStars = Theme.clamp(starsEarned, 1, 3);
        int prevStars = bestStars(levelNumber);
        if (clampedStars > prevStars) {
            bestStars.put(levelNumber, clampedStars);
            if (prefs != null) {
                prefs.putInt(KEY_STARS_PREFIX + levelNumber, clampedStars);
            }
        }
        boolean unlockedNext = false;
        if (levelNumber >= highestUnlocked && levelNumber < totalLevels) {
            highestUnlocked = levelNumber + 1;
            unlockedNext = true;
            if (prefs != null) {
                prefs.putInt(KEY_UNLOCKED, highestUnlocked);
            }
        }
        flush();
        return unlockedNext;
    }

    /** Mengembalikan progres ke awal (hanya Level 1 terbuka). */
    public void reset() {
        highestUnlocked = 1;
        introSeen = false;
        bestStars.clear();
        if (prefs != null) {
            prefs.putInt(KEY_UNLOCKED, 1);
            prefs.remove(KEY_INTRO_SEEN);
            for (int i = 1; i <= totalLevels; i++) {
                prefs.remove(KEY_STARS_PREFIX + i);
            }
            flush();
        }
    }

    private void load() {
        if (prefs == null)
            return;
        highestUnlocked = Theme.clamp(prefs.getInt(KEY_UNLOCKED, 1), 1, totalLevels);
        introSeen = prefs.getBoolean(KEY_INTRO_SEEN, false);
        for (int i = 1; i <= totalLevels; i++) {
            int s = Theme.clamp(prefs.getInt(KEY_STARS_PREFIX + i, 0), 0, 3);
            if (s > 0)
                bestStars.put(i, s);
        }
    }

    private void flush() {
        if (prefs == null)
            return;
        try {
            prefs.flush();
        } catch (Exception ignored) {
            // Progres tetap tersimpan di memori sesi berjalan jika storage sistem menolak
            // flush.
        }
    }
}
