package dev.rlcraft.extreme.dungeon;

import java.util.List;
import java.util.Set;

/** Definition of one admin-supplied {@code .nbt} dungeon structure from {@code structures.yml}. */
public record DungeonDefinition(
        String id,
        String fileName,
        String displayName,
        Set<String> worlds,
        Set<String> biomes,
        boolean underground,
        int minY,
        int maxY,
        double chunkChance,
        String miniBossId,
        String finalBossId,
        List<LootEntry> loot
) {
    public record LootEntry(String itemId, int minAmount, int maxAmount, double chance) {
    }
}
