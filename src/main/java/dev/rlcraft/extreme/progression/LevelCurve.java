package dev.rlcraft.extreme.progression;

/** Pure XP ↔ level curve used by ProgressionModule and unit tests. */
public final class LevelCurve {

    private final double baseXp;
    private final double exponent;
    private final int maxLevel;

    public LevelCurve(double baseXp, double exponent, int maxLevel) {
        this.baseXp = Math.max(10.0, baseXp);
        this.exponent = Math.max(1.0, exponent);
        this.maxLevel = Math.max(1, maxLevel);
    }

    public int maxLevel() {
        return maxLevel;
    }

    /** Total cumulative XP required to reach {@code level} (level 1 = 0 XP). */
    public double xpForLevel(int level) {
        if (level <= 1) {
            return 0.0;
        }
        double total = 0.0;
        for (int lv = 1; lv < Math.min(level, maxLevel); lv++) {
            total += xpToNext(lv);
        }
        return total;
    }

    /** XP required to advance from {@code level} to {@code level + 1}. */
    public double xpToNext(int level) {
        return Math.round(baseXp * Math.pow(Math.max(1, level), exponent));
    }

    public int levelForXp(double xp) {
        if (xp <= 0.0) {
            return 1;
        }
        int level = 1;
        double remaining = xp;
        while (level < maxLevel) {
            double needed = xpToNext(level);
            if (remaining < needed) {
                break;
            }
            remaining -= needed;
            level++;
        }
        return level;
    }

    /** Progress fraction 0.0..1.0 within the current level. */
    public double progress(double xp) {
        int level = levelForXp(xp);
        if (level >= maxLevel) {
            return 1.0;
        }
        double start = xpForLevel(level);
        double need = xpToNext(level);
        return Math.max(0.0, Math.min(1.0, (xp - start) / need));
    }
}
