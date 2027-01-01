package dev.rlcraft.extreme.progression;

import dev.rlcraft.extreme.core.util.Keys;
import org.bukkit.Chunk;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashSet;
import java.util.Set;

/**
 * Lightweight anti-farm tracker stored per-chunk in PDC so player-placed ores/logs don't grant XP.
 * Packs block coordinates (x&15, y, z&15) into a compact int array; capped per chunk to avoid bloat.
 */
final class PlacedBlockTracker {

    private static final int MAX_PER_CHUNK = 512;

    private PlacedBlockTracker() {
    }

    static void markPlaced(Block block) {
        if (block == null) {
            return;
        }
        Chunk chunk = block.getChunk();
        PersistentDataContainer pdc = chunk.getPersistentDataContainer();
        int packed = pack(block.getX() & 15, block.getY(), block.getZ() & 15);
        int[] existing = pdc.get(Keys.PLACED_BLOCKS, PersistentDataType.INTEGER_ARRAY);
        if (existing == null) {
            pdc.set(Keys.PLACED_BLOCKS, PersistentDataType.INTEGER_ARRAY, new int[]{packed});
            return;
        }
        for (int value : existing) {
            if (value == packed) {
                return;
            }
        }
        if (existing.length >= MAX_PER_CHUNK) {
            // Drop oldest entries if a chunk has an extreme amount of placed ores/logs.
            int[] shifted = new int[MAX_PER_CHUNK];
            System.arraycopy(existing, 1, shifted, 0, MAX_PER_CHUNK - 1);
            shifted[MAX_PER_CHUNK - 1] = packed;
            pdc.set(Keys.PLACED_BLOCKS, PersistentDataType.INTEGER_ARRAY, shifted);
            return;
        }
        int[] grown = new int[existing.length + 1];
        System.arraycopy(existing, 0, grown, 0, existing.length);
        grown[existing.length] = packed;
        pdc.set(Keys.PLACED_BLOCKS, PersistentDataType.INTEGER_ARRAY, grown);
    }

    /** Returns true if the block was player-placed and removes its entry. */
    static boolean consumeIfPlaced(Block block) {
        if (block == null) {
            return false;
        }
        Chunk chunk = block.getChunk();
        PersistentDataContainer pdc = chunk.getPersistentDataContainer();
        int[] existing = pdc.get(Keys.PLACED_BLOCKS, PersistentDataType.INTEGER_ARRAY);
        if (existing == null || existing.length == 0) {
            return false;
        }
        int packed = pack(block.getX() & 15, block.getY(), block.getZ() & 15);
        int idx = -1;
        for (int i = 0; i < existing.length; i++) {
            if (existing[i] == packed) {
                idx = i;
                break;
            }
        }
        if (idx < 0) {
            return false;
        }
        if (existing.length == 1) {
            pdc.remove(Keys.PLACED_BLOCKS);
        } else {
            int[] shrunk = new int[existing.length - 1];
            System.arraycopy(existing, 0, shrunk, 0, idx);
            System.arraycopy(existing, idx + 1, shrunk, idx, existing.length - idx - 1);
            pdc.set(Keys.PLACED_BLOCKS, PersistentDataType.INTEGER_ARRAY, shrunk);
        }
        return true;
    }

    private static int pack(int lx, int y, int lz) {
        return ((lx & 0xF) << 20) | ((lz & 0xF) << 16) | ((y + 1024) & 0xFFFF);
    }

    static Set<String> trackedMaterials() {
        Set<String> s = new HashSet<>();
        s.add("ORE");
        s.add("LOG");
        return s;
    }
}
