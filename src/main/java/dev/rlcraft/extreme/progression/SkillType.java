package dev.rlcraft.extreme.progression;

import java.util.Locale;

/** The 8 RPG skills matching RLCraft 2.9.3 Reskillable. */
public enum SkillType {
    ATTACK("Chiến đấu", "⚔", "<red>"),
    DEFENSE("Phòng thủ", "🛡", "<gold>"),
    MINING("Khai khoáng", "⛏", "<aqua>"),
    GATHERING("Thu thập", "🌿", "<green>"),
    FARMING("Nông nghiệp", "🌾", "<yellow>"),
    BUILDING("Xây dựng", "🧱", "<gray>"),
    AGILITY("Nhanh nhẹn", "🏹", "<white>"),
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
        String key = raw.trim().toUpperCase(Locale.ROOT);
        if ("COMBAT".equals(key)) {
            return ATTACK; // Backwards-compatibility for legacy admin configs
        }
        try {
            return valueOf(key);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
