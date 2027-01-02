package dev.rlcraft.extreme.survival.temperature;

import org.bukkit.World;

/**
 * Four seasons modeled after RLCraft's Serene Seasons integration with SimpleDifficulty.
 * Derived deterministically from {@link World#getFullTime()} with zero extra persistence needed.
 */
public enum Season {
    SPRING("Xuân", "<green>", 0.0),
    SUMMER("Hạ", "<gold>", 5.0),
    AUTUMN("Thu", "<yellow>", 0.0),
    WINTER("Đông", "<aqua>", -14.0);

    public static final int TICKS_PER_DAY = 24_000;
    /** sereneseasons/seasons.cfg: Sub Season Duration = 7 * 3 sub-seasons = 21 days per season. */
    public static final int DEFAULT_DAYS_PER_SEASON = 21;

    private final String displayName;
    private final String colorTag;
    private final double defaultTempOffset;

    Season(String displayName, String colorTag, double defaultTempOffset) {
        this.displayName = displayName;
        this.colorTag = colorTag;
        this.defaultTempOffset = defaultTempOffset;
    }

    public String displayName() {
        return displayName;
    }

    public String colorTag() {
        return colorTag;
    }

    public double defaultTempOffset() {
        return defaultTempOffset;
    }

    public static Season ofDay(long worldDay, int daysPerSeason) {
        int span = Math.max(1, daysPerSeason);
        int idx = (int) (Math.floorDiv(Math.max(0L, worldDay), span) % 4);
        return values()[idx];
    }

    public static Season ofWorld(World world, int daysPerSeason) {
        if (world == null || world.getEnvironment() != World.Environment.NORMAL) {
            return SPRING;
        }
        return ofDay(world.getFullTime() / TICKS_PER_DAY, daysPerSeason);
    }

    public static int dayInSeason(World world, int daysPerSeason) {
        int span = Math.max(1, daysPerSeason);
        long day = world == null ? 0L : Math.max(0L, world.getFullTime() / TICKS_PER_DAY);
        return (int) (day % span) + 1;
    }
}
