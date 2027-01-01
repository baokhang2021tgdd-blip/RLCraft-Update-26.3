package dev.rlcraft.extreme.core.util;

import dev.rlcraft.extreme.RLCraftPlugin;
import org.bukkit.NamespacedKey;

/** Centralized {@link NamespacedKey}s so PDC tags never collide across modules or with other plugins. */
public final class Keys {

    public static NamespacedKey ITEM_ID;
    public static NamespacedKey ITEM_USES;
    public static NamespacedKey WATER_QUALITY;
    public static NamespacedKey MOB_ID;
    public static NamespacedKey MOB_BOSS;
    public static NamespacedKey MOB_DUNGEON;
    public static NamespacedKey MOB_EVENT;
    public static NamespacedKey PLACED_BLOCKS;
    public static NamespacedKey DUNGEON_CHEST;
    public static NamespacedKey DUNGEON_TRAP;
    public static NamespacedKey DUNGEON_ID;
    public static NamespacedKey WEAPON_COOLDOWN_PREFIX;

    private static RLCraftPlugin plugin;

    private Keys() {
    }

    public static void init(RLCraftPlugin instance) {
        plugin = instance;
        ITEM_ID = key("item_id");
        ITEM_USES = key("item_uses");
        WATER_QUALITY = key("water_quality");
        MOB_ID = key("mob_id");
        MOB_BOSS = key("mob_boss");
        MOB_DUNGEON = key("mob_dungeon");
        MOB_EVENT = key("mob_event");
        PLACED_BLOCKS = key("placed_blocks");
        DUNGEON_CHEST = key("dungeon_chest");
        DUNGEON_TRAP = key("dungeon_trap");
        DUNGEON_ID = key("dungeon_id");
        WEAPON_COOLDOWN_PREFIX = key("cd");
    }

    public static NamespacedKey key(String path) {
        if (plugin == null) {
            return new NamespacedKey("rlcraft", path);
        }
        return new NamespacedKey(plugin, path);
    }
}
