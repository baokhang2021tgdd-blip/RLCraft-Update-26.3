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
     * Pure decision helper for {@link #applySafe}: returns true only if applying {@code newAmp}/{@code newDur}
     * will not overwrite a stronger or meaningfully longer external effect.
     */
    public static boolean shouldApplySafe(boolean hasExisting, int existingAmp, int existingDur, int newDur, int newAmp) {
        if (newDur <= 0 || newAmp < 0) {
            return false;
        }
        if (!hasExisting) {
            return true;
        }
        if (existingAmp > newAmp) {
            return false;
        }
        return !(existingAmp == newAmp && existingDur > newDur + 10);
    }

    /**
     * Pure decision helper for plugin-owned effect cleanup: removes an effect ONLY when owned by the
     * caller and it is still a short ambient effect (never stripping stronger/longer external effects).
     */
    public static boolean shouldRemoveOwned(boolean isOwned, boolean hasExisting, int existingDur, boolean existingAmbient, int ownedMaxDur) {
        return isOwned && hasExisting && existingAmbient && existingDur <= ownedMaxDur;
    }

    /**
     * Applies an effect only if the entity does not already have a stronger one, or the same amplifier
     * with a longer duration remaining.
     *
     * @return true if the effect was applied (caller may record ownership)
     */
    public static boolean applySafe(LivingEntity entity, PotionEffectType type, int durationTicks, int amplifier) {
        if (entity == null || type == null || durationTicks <= 0 || amplifier < 0) {
            return false;
        }
        PotionEffect existing = entity.getPotionEffect(type);
        boolean canApply = existing == null
                ? shouldApplySafe(false, 0, 0, durationTicks, amplifier)
                : shouldApplySafe(true, existing.getAmplifier(), existing.getDuration(), durationTicks, amplifier);
        if (!canApply) {
            return false;
        }
        entity.addPotionEffect(new PotionEffect(type, durationTicks, amplifier, true, false, true));
        return true;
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
