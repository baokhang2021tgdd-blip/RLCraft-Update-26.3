package dev.rlcraft.extreme.survival.firstaid;

import dev.rlcraft.extreme.core.util.Numbers;

import java.util.EnumMap;
import java.util.Map;

/**
 * Pure damage distribution & overflow math for First Aid's 8 body regions.
 * Kept free of Bukkit classes so every rule can be unit tested directly.
 */
public final class BodyHealthMath {

    public record DamageResult(boolean fatal, Map<BodyPart, Double> remaining) {
    }

    private BodyHealthMath() {
    }

    /**
     * Applies {@code amount} of damage to {@code target}, overflowing any excess damage up the
     * chain (Foot -> Leg -> Body, Arm -> Body). Returns {@code fatal = true} when HEAD or BODY
     * reaches 0.
     */
    public static DamageResult applyDamage(Map<BodyPart, Double> current,
                                           Map<BodyPart, Double> maxMap,
                                           BodyPart target,
                                           double amount) {
        Map<BodyPart, Double> next = new EnumMap<>(BodyPart.class);
        for (BodyPart p : BodyPart.values()) {
            double max = maxMap.getOrDefault(p, p.defaultMaxHp());
            next.put(p, Numbers.clamp(current.getOrDefault(p, max), 0.0, max));
        }
        double remainingDmg = Math.max(0.0, amount);
        BodyPart cursor = target;
        while (cursor != null && remainingDmg > 1e-6) {
            double hp = next.get(cursor);
            if (hp > 0.0) {
                double absorbed = Math.min(hp, remainingDmg);
                next.put(cursor, Math.max(0.0, hp - absorbed));
                remainingDmg -= absorbed;
            }
            cursor = cursor.overflowParent();
        }
        boolean fatal = next.get(BodyPart.HEAD) <= 1e-6 || next.get(BodyPart.BODY) <= 1e-6;
        return new DamageResult(fatal, next);
    }

    /** Maps a normalized hit height [0..1] (0 = feet, 1 = top of head) to a target body part. */
    public static BodyPart partForHitHeight(double normalizedHeight, boolean rightSide) {
        double h = Numbers.clamp(normalizedHeight, 0.0, 1.0);
        if (h >= 0.78) {
            return BodyPart.HEAD;
        }
        if (h >= 0.48) {
            // Torso & arms zone
            return BodyPart.BODY;
        }
        if (h >= 0.22) {
            return rightSide ? BodyPart.RIGHT_LEG : BodyPart.LEFT_LEG;
        }
        return rightSide ? BodyPart.RIGHT_FOOT : BodyPart.LEFT_FOOT;
    }

    /** Lowest HP ratio across all 8 regions (0..1). */
    public static double worstRatio(Map<BodyPart, Double> current, Map<BodyPart, Double> maxMap) {
        double worst = 1.0;
        for (BodyPart p : BodyPart.values()) {
            double max = Math.max(0.1, maxMap.getOrDefault(p, p.defaultMaxHp()));
            double ratio = current.getOrDefault(p, max) / max;
            if (ratio < worst) {
                worst = ratio;
            }
        }
        return Numbers.clamp(worst, 0.0, 1.0);
    }
}
