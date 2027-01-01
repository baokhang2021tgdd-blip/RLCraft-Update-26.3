package dev.rlcraft.extreme.core.util;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Locale;

/**
 * Safe potion effect helpers: never overwrites a stronger or much longer effect applied by another
 * plugin or vanilla potion, and resolves effect names through {@link Registry#EFFECT}.
 */
public final class EffectUtil {

    private EffectUtil() {
    }

    public static PotionEffectType resolve(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        NamespacedKey key = normalized.contains(":")
                ? NamespacedKey.fromString(normalized)
                : NamespacedKey.minecraft(normalized);
        if (key == null) {
            return null;
        }
        return Registry.EFFECT.get(key);
    }

    /**
     * Applies an effect only if the entity does not already have a stronger one, or the same amplifier
     * with a longer duration remaining.
     */
    public static void applySafe(LivingEntity entity, PotionEffectType type, int durationTicks, int amplifier) {
        if (entity == null || type == null || durationTicks <= 0 || amplifier < 0) {
            return;
        }
        PotionEffect existing = entity.getPotionEffect(type);
        if (existing != null) {
            if (existing.getAmplifier() > amplifier) {
                return;
            }
            if (existing.getAmplifier() == amplifier && existing.getDuration() > durationTicks + 10) {
                return;
            }
        }
        entity.addPotionEffect(new PotionEffect(type, durationTicks, amplifier, true, false, true));
    }

    public static void applyVisible(LivingEntity entity, PotionEffectType type, int durationTicks, int amplifier) {
        if (entity == null || type == null || durationTicks <= 0 || amplifier < 0) {
            return;
        }
        PotionEffect existing = entity.getPotionEffect(type);
        if (existing != null && existing.getAmplifier() > amplifier) {
            return;
        }
        entity.addPotionEffect(new PotionEffect(type, durationTicks, amplifier, false, true, true));
    }
}
