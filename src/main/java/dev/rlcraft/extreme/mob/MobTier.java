package dev.rlcraft.extreme.mob;

import java.util.Locale;

/** Custom mob tier classification. */
public enum MobTier {
    BASIC("Thường", "<gray>"),
    ELITE("Tinh anh", "<gold>"),
    BOSS("Trùm", "<gradient:#ff4d4d:#8b0000>");

    private final String displayName;
    private final String colorTag;

    MobTier(String displayName, String colorTag) {
        this.displayName = displayName;
        this.colorTag = colorTag;
    }

    public String displayName() {
        return displayName;
    }

    public String colorTag() {
        return colorTag;
    }

    public static MobTier parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return BASIC;
        }
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return BASIC;
        }
    }
}
