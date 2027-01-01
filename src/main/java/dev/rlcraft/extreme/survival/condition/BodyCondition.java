package dev.rlcraft.extreme.survival.condition;

/** Body conditions supported by the survival engine. */
public enum BodyCondition {
    BLEEDING("Chảy máu", "🩸", "<red>"),
    INFECTION("Nhiễm trùng", "☣", "<dark_green>"),
    EXHAUSTION("Kiệt sức", "⚡", "<yellow>"),
    POISONING("Ngộ độc", "☠", "<green>"),
    PARASITES("Ký sinh trùng", "☤", "<dark_purple>");

    private final String displayName;
    private final String icon;
    private final String colorTag;

    BodyCondition(String displayName, String icon, String colorTag) {
        this.displayName = displayName;
        this.icon = icon;
        this.colorTag = colorTag;
    }

    public String displayName() {
        return displayName;
    }

    public String icon() {
        return icon;
    }

    public String colorTag() {
        return colorTag;
    }

    public static BodyCondition parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
