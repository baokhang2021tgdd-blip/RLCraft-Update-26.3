package dev.rlcraft.extreme.item;

import org.bukkit.Material;

import java.util.List;
import java.util.Map;

/** Immutable definition of a custom item parsed from {@code items.yml}. */
public record CustomItem(
        String id,
        String category,
        Material material,
        String displayName,
        List<String> lore,
        Rarity rarity,
        int customModelData,
        boolean glint,
        boolean unbreakable,
        int maxStackSize,
        int maxUses,
        double attackDamage,
        double attackSpeed,
        double armor,
        double armorToughness,
        double insulation,
        double cooling,
        Map<String, Integer> requirements,
        String ability,
        double abilityPower,
        int cooldownSeconds,
        String action,
        double actionValue,
        int actionDurationSeconds,
        Map<String, Object> recipe
) {
    public boolean isConsumable() {
        return action != null && !action.isBlank();
    }

    public boolean hasAbility() {
        return ability != null && !ability.isBlank();
    }
}
