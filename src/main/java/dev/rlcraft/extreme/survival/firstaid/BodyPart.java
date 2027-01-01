package dev.rlcraft.extreme.survival.firstaid;

import java.util.Locale;

/**
 * The 8 body regions from RLCraft's First Aid mod.
 * Default max HP matches First Aid's scaled 4–6 HP regions (Head/Body are fatal when depleted).
 */
public enum BodyPart {
    HEAD("Đầu", 4.0, true, null, 4),
    BODY("Thân", 6.0, true, null, 13),
    LEFT_ARM("Tay Trái", 4.0, false, BODY, 12),
    RIGHT_ARM("Tay Phải", 4.0, false, BODY, 14),
    LEFT_LEG("Chân Trái", 4.0, false, BODY, 21),
    RIGHT_LEG("Chân Phải", 4.0, false, BODY, 23),
    LEFT_FOOT("Bàn Chân Trái", 4.0, false, LEFT_LEG, 20),
    RIGHT_FOOT("Bàn Chân Phải", 4.0, false, RIGHT_LEG, 24);

    private final String displayName;
    private final double defaultMaxHp;
    private final boolean critical;
    private final BodyPart overflowParent;
    private final int guiSlot;

    BodyPart(String displayName, double defaultMaxHp, boolean critical, BodyPart overflowParent, int guiSlot) {
        this.displayName = displayName;
        this.defaultMaxHp = defaultMaxHp;
        this.critical = critical;
        this.overflowParent = overflowParent;
        this.guiSlot = guiSlot;
    }

    public String displayName() {
        return displayName;
    }

    public double defaultMaxHp() {
        return defaultMaxHp;
    }

    public boolean critical() {
        return critical;
    }

    public BodyPart overflowParent() {
        return overflowParent;
    }

    public int guiSlot() {
        return guiSlot;
    }

    public static BodyPart parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return BodyPart.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
