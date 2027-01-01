package dev.rlcraft.extreme.core.world;

import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Global world filter so RLCraft can coexist with world-management plugins (lobby, creative, minigame
 * worlds). Worlds are matched by name (case-insensitive) which stays stable across Multiverse reloads.
 */
public final class WorldFilter {

    public enum Mode { BLACKLIST, WHITELIST }

    private final Set<String> names = ConcurrentHashMap.newKeySet();
    private volatile Mode mode = Mode.BLACKLIST;

    public void load(FileConfiguration config) {
        String raw = config.getString("worlds.mode", "blacklist").toUpperCase(Locale.ROOT);
        try {
            mode = Mode.valueOf(raw);
        } catch (IllegalArgumentException e) {
            mode = Mode.BLACKLIST;
        }
        names.clear();
        for (String name : config.getStringList("worlds.list")) {
            names.add(name.toLowerCase(Locale.ROOT));
        }
    }

    public boolean allowed(World world) {
        if (world == null) {
            return false;
        }
        boolean listed = names.contains(world.getName().toLowerCase(Locale.ROOT));
        return mode == Mode.WHITELIST ? listed : !listed;
    }

    public Mode mode() {
        return mode;
    }

    public Set<String> names() {
        return Set.copyOf(names);
    }
}
