package dev.rlcraft.extreme.mob;

import org.bukkit.entity.EntityType;

import java.util.List;
import java.util.Set;

/** Immutable definition of a custom mob loaded from {@code mobs.yml}. */
public record CustomMobDefinition(
        String id,
        MobTier tier,
        EntityType entityType,
        String displayName,
        double health,
        double damage,
        double speed,
        double scale,
        double knockbackResistance,
        double xpReward,
        List<SkillSpec> skills,
        List<DropSpec> drops,
        Set<String> worlds,
        Set<String> biomes,
        boolean nightOnly,
        double spawnChance,
        int minY,
        int maxY,
        int despawnSeconds,
        boolean glowing,
        boolean bossBar,
        List<String> phaseNames
) {
    public record SkillSpec(String id, int cooldownSeconds, double chance, double maxRange, double power, String summonId) {
    }

    public record DropSpec(String itemId, int minAmount, int maxAmount, double chance) {
    }
}
