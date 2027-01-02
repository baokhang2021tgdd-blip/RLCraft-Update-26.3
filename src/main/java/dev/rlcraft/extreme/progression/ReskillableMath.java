package dev.rlcraft.extreme.progression;

import java.util.Map;

/**
 * Pure math helpers reproducing the bytecode-verified formulas from
 * {@code Reskillable-1.12.2-1.13.0.jar} (SHA-256: 4f753070e7614790141717277dea0548533894fe32ad4b131c7511cb19bd0305)
 * configured with RLCraft v2.9.3 {@code config/reskillable.cfg}.
 */
public final class ReskillableMath {

    /** RLCraft v2.9.3 reskillable.cfg override (mod default is 3). */
    public static final int DEFAULT_BASE_LEVEL_COST = 1;
    /** RLCraft v2.9.3 reskillable.cfg Level Cap. */
    public static final int DEFAULT_LEVEL_CAP = 32;
    /** RLCraft v2.9.3 reskillable.cfg Skill Point Interval. */
    public static final int DEFAULT_SKILL_POINT_INTERVAL = 2;
    /** RLCraft v2.9.3 reskillable.cfg Level Staggering: [1|1]. */
    public static final Map<Integer, Integer> DEFAULT_LEVEL_STAGGERING = Map.of(1, 1);

    private ReskillableMath() {
    }

    /**
     * Exact {@code Skill#getLevelUpCost(int)}:
     * {@code max(0, baseLevelCost + sum(value where key < currentLevel + 1))}.
     * In RLCraft v2.9.3 ({@code base=1}, {@code staggering={1:1}}), every level 1..31 costs {@code 2}.
     */
    public static int levelUpCost(int currentLevel, int baseLevelCost, Map<Integer, Integer> levelStaggering) {
        int extra = 0;
        if (levelStaggering != null) {
            for (Map.Entry<Integer, Integer> e : levelStaggering.entrySet()) {
                if (e.getKey() != null && e.getValue() != null && e.getKey() < currentLevel + 1) {
                    extra += e.getValue();
                }
            }
        }
        return Math.max(0, baseLevelCost + extra);
    }

    /** Convenience overload using verified RLCraft v2.9.3 defaults. */
    public static int levelUpCost(int currentLevel) {
        return levelUpCost(currentLevel, DEFAULT_BASE_LEVEL_COST, DEFAULT_LEVEL_STAGGERING);
    }

    /** Exact {@code PlayerSkillInfo#isCapped()}. */
    public static boolean isCapped(int level, int levelCap) {
        return level >= levelCap;
    }

    /** Exact {@code Skill#getRank(int)}: {@code (8 * level) / levelCap}. */
    public static int rank(int level, int levelCap) {
        if (levelCap <= 0) {
            return 0;
        }
        return (8 * Math.max(0, Math.min(level, levelCap))) / levelCap;
    }

    /** Exact skill points gained when advancing from {@code oldLevel} to {@code newLevel}. */
    public static int skillPointsGained(int oldLevel, int newLevel, int interval) {
        if (interval <= 0 || newLevel <= oldLevel) {
            return 0;
        }
        return (newLevel / interval) - (oldLevel / interval);
    }

    /**
     * Exact vanilla Minecraft total XP points required to reach {@code level}
     * (matches {@code ExperienceHelper#getExperienceForLevel(int)}).
     */
    public static int experienceForLevel(int level) {
        if (level <= 0) {
            return 0;
        }
        if (level <= 16) {
            return level * level + 6 * level;
        }
        if (level <= 31) {
            return (int) (2.5 * level * level - 40.5 * level + 360);
        }
        return (int) (4.5 * level * level - 162.5 * level + 2220);
    }

    /**
     * Exact {@code ExperienceHelper#getPlayerXP(EntityPlayer)}:
     * {@code getExperienceForLevel(level) + (int)(exp * expToLevel)}.
     * Avoids relying on Bukkit/Paper's {@code Player#getTotalExperience()} which can be stale.
     */
    public static int currentPlayerXp(int level, float expProgress, int expToLevel) {
        int base = experienceForLevel(Math.max(0, level));
        float clampedProgress = Math.max(0.0f, Math.min(1.0f, expProgress));
        return base + (int) (clampedProgress * Math.max(0, expToLevel));
    }

    /**
     * Drains {@code experienceForLevel(costLevels)} XP points when {@code playerLevel >= costLevels},
     * matching {@code MessageLevelUp#handleMessage}. Returns the new total XP, or {@code -1} if insufficient.
     */
    public static int drainXpForPurchase(int playerTotalXp, int playerLevel, int costLevels) {
        if (costLevels < 0 || playerLevel < costLevels) {
            return -1;
        }
        int drain = experienceForLevel(costLevels);
        return Math.max(0, playerTotalXp - drain);
    }

    /** Purchase evaluation result for deterministic testing and thread-safe handler logic. */
    public enum PurchaseResult {
        SUCCESS,
        INVALID_SKILL,
        ALREADY_CAPPED,
        INSUFFICIENT_XP
    }

    public static PurchaseResult evaluatePurchase(boolean validSkill, int currentLevel, int levelCap,
                                                  int playerLevel, int costLevels, boolean creative) {
        if (!validSkill) {
            return PurchaseResult.INVALID_SKILL;
        }
        if (isCapped(currentLevel, levelCap)) {
            return PurchaseResult.ALREADY_CAPPED;
        }
        if (!creative && playerLevel < costLevels) {
            return PurchaseResult.INSUFFICIENT_XP;
        }
        return PurchaseResult.SUCCESS;
    }
}
