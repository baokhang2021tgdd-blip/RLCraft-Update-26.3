package dev.rlcraft.extreme.core.debug;

import dev.rlcraft.extreme.RLCraftPlugin;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Per-module debug logging. Categories come from {@code debug.modules} and can be toggled at runtime with
 * {@code /rlcraft debug <module>}. Admins that toggle a category also receive its lines in chat.
 * Messages are built lazily (Supplier) so disabled debug costs nothing.
 */
public final class DebugService {

    private final RLCraftPlugin plugin;
    private final Set<String> categories = ConcurrentHashMap.newKeySet();
    private final Set<UUID> watchers = ConcurrentHashMap.newKeySet();
    private volatile boolean toConsole = true;

    public DebugService(RLCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public void load(FileConfiguration config) {
        categories.clear();
        for (String category : config.getStringList("debug.modules")) {
            categories.add(category.toLowerCase(Locale.ROOT));
        }
        toConsole = config.getBoolean("debug.console", true);
    }

    public boolean isEnabled(String category) {
        return !categories.isEmpty() && (categories.contains(category) || categories.contains("all"));
    }

    /** @return true if the category is enabled after toggling */
    public boolean toggle(String category, Player watcher) {
        String key = category.toLowerCase(Locale.ROOT);
        boolean enabled;
        if (categories.contains(key)) {
            categories.remove(key);
            enabled = false;
        } else {
            categories.add(key);
            enabled = true;
        }
        if (watcher != null) {
            if (categories.isEmpty()) {
                watchers.remove(watcher.getUniqueId());
            } else {
                watchers.add(watcher.getUniqueId());
            }
        }
        return enabled;
    }

    public void log(String category, Supplier<String> message) {
        if (!isEnabled(category)) {
            return;
        }
        String line = "[debug/" + category + "] " + message.get();
        if (toConsole) {
            plugin.getLogger().info(line);
        }
        if (watchers.isEmpty()) {
            return;
        }
        Runnable deliver = () -> {
            for (UUID id : watchers) {
                Player player = Bukkit.getPlayer(id);
                if (player != null && player.hasPermission("rlcraft.debug")) {
                    player.sendMessage(plugin.messages().parse("<dark_gray>[<gray>dbg</gray>]</dark_gray> <gray><line></gray>",
                            dev.rlcraft.extreme.core.message.MessageService.ph("line", line)));
                }
            }
        };
        plugin.tasks().sync(deliver);
    }

    public Set<String> categories() {
        return Collections.unmodifiableSet(categories);
    }

    public void removeWatcher(UUID id) {
        watchers.remove(id);
    }
}
