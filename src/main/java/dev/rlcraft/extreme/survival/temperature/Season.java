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

    public enum SubSeason {
        EARLY("Đầu"),
        MID("Giữa"),
        LATE("Cuối");

        private final String displayName;

        SubSeason(String displayName) {
            this.displayName = displayName;
        }

        public String displayName() {
            return displayName;
        }
    }

    /**
     * Exact verified sub-season temperature modifiers from RLCraft v2.9.3
     * {@code config/simpledifficulty.cfg} ("serene seasons" section).
     */
    public double tempOffset(SubSeason subSeason) {
        if (subSeason == null) {
            return defaultTempOffset;
        }
        return switch (this) {
            case SPRING -> switch (subSeason) {
                case EARLY -> -3.0;
                case MID -> 0.0;
                case LATE -> 2.0;
            };
            case SUMMER -> switch (subSeason) {
                case EARLY -> 3.0;
                case MID -> 5.0;
                case LATE -> 3.0;
            };
            case AUTUMN -> switch (subSeason) {
                case EARLY -> 2.0;
                case MID -> 0.0;
                case LATE -> -3.0;
            };
            case WINTER -> switch (subSeason) {
                case EARLY -> -7.0;
                case MID -> -14.0;
                case LATE -> -7.0;
            };
        };
    }

    public static Season ofDay(long worldDay, int daysPerSeason) {
        int span = Math.max(1, daysPerSeason);
        int idx = (int) (Math.floorDiv(Math.max(0L, worldDay), span) % 4);
        return values()[idx];
    }

    public static SubSeason subSeasonOfDay(long worldDay, int daysPerSeason) {
        int span = Math.max(1, daysPerSeason);
        long dayInSeason = Math.floorMod(Math.max(0L, worldDay), span);
        int subIdx = (int) Math.min(2L, (dayInSeason * 3L) / span);
        return SubSeason.values()[subIdx];
    }

    public static double tempOffsetOfDay(long worldDay, int daysPerSeason) {
        Season s = ofDay(worldDay, daysPerSeason);
        SubSeason sub = subSeasonOfDay(worldDay, daysPerSeason);
        return s.tempOffset(sub);
    }

    public static Season ofWorld(World world, int daysPerSeason) {
        if (world == null || world.getEnvironment() != World.Environment.NORMAL) {
            return SPRING;
        }
        return ofDay(world.getFullTime() / TICKS_PER_DAY, daysPerSeason);
    }

    public static SubSeason subSeasonOfWorld(World world, int daysPerSeason) {
        if (world == null || world.getEnvironment() != World.Environment.NORMAL) {
            return SubSeason.EARLY;
        }
        return subSeasonOfDay(world.getFullTime() / TICKS_PER_DAY, daysPerSeason);
    }

    public static double tempOffsetOfWorld(World world, int daysPerSeason) {
        if (world == null || world.getEnvironment() != World.Environment.NORMAL) {
            return 0.0;
        }
        return tempOffsetOfDay(world.getFullTime() / TICKS_PER_DAY, daysPerSeason);
    }

    public static int dayInSeason(World world, int daysPerSeason) {
        int span = Math.max(1, daysPerSeason);
        long day = world == null ? 0L : Math.max(0L, world.getFullTime() / TICKS_PER_DAY);
        return (int) (day % span) + 1;
    }
}
