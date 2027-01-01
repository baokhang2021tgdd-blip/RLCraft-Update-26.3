package dev.rlcraft.extreme.item;

import java.util.Locale;

/** Six rarity tiers supported by custom items and drops. */
public enum Rarity {
    COMMON("Phổ thông", "<gray>", 0),
    UNCOMMON("Không phổ biến", "<green>", 1),
    RARE("Hiếm", "<aqua>", 2),
    EPIC("Sử thi", "<light_purple>", 3),
    LEGENDARY("Huyền thoại", "<gold>", 4),
    MYTHIC("Thần thoại", "<gradient:#ff4d4d:#ffae42>", 5);

    private final String displayName;
    private final String colorTag;
    private final int tier;

    Rarity(String displayName, String colorTag, int tier) {
        this.displayName = displayName;
        this.colorTag = colorTag;
        this.tier = tier;
    }

    public String displayName() {
        return displayName;
    }

    public String colorTag() {
        return colorTag;
    }

    public int tier() {
        return tier;
    }

    public String formattedTag() {
        if (this == MYTHIC) {
            return colorTag + displayName + "</gradient>";
        }
        return colorTag + displayName;
    }

    public static Rarity parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return COMMON;
        }
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return COMMON;
        }
    }
}
