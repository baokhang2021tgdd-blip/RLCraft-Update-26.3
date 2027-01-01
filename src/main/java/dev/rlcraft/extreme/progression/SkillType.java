package dev.rlcraft.extreme.progression;

import java.util.Locale;

/** The five RPG skills tracked by RLCraft. */
public enum SkillType {
    COMBAT("Chiến đấu", "⚔", "<red>"),
    MINING("Khai khoáng", "⛏", "<aqua>"),
    GATHERING("Thu thập", "🌿", "<green>"),
    DEFENSE("Phòng thủ", "🛡", "<gold>"),
    MAGIC("Ma pháp", "✦", "<light_purple>");

    private final String displayName;
    private final String icon;
    private final String colorTag;

    SkillType(String displayName, String icon, String colorTag) {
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

    public static SkillType parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
