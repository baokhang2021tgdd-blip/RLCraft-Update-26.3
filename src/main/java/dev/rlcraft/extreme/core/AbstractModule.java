package dev.rlcraft.extreme.core;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.player.PlayerTicker;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/**
 * Base class that tracks every listener, task, service and player ticker a module registers so that
 * {@link #disable()} can release all of them, even if the module's own cleanup throws.
 */
public abstract class AbstractModule implements Module {

    protected final RLCraftPlugin plugin;
    private final String id;
    private final String displayName;
    private final List<Listener> listeners = new ArrayList<>();
    private final List<Class<?>> services = new ArrayList<>();
    private boolean enabled;

    protected AbstractModule(RLCraftPlugin plugin, String id, String displayName) {
        this.plugin = plugin;
        this.id = id;
        this.displayName = displayName;
    }

    @Override
    public final String id() {
        return id;
    }

    @Override
    public final String displayName() {
        return displayName;
    }

    @Override
    public final boolean isEnabled() {
        return enabled;
    }

    @Override
    public final void enable() throws Exception {
        try {
            onEnable();
            enabled = true;
        } catch (Exception | LinkageError e) {
            releaseResources();
            throw e instanceof Exception ex ? ex : new IllegalStateException(e);
        }
    }

    @Override
    public final void disable() {
        if (!enabled) {
            return;
        }
        try {
            onDisable();
        } catch (Throwable t) {
            plugin.getLogger().log(Level.WARNING, "Lỗi khi tắt module " + id, t);
        } finally {
            releaseResources();
            enabled = false;
        }
    }

    @Override
    public final void reload() {
        try {
            onReload();
        } catch (Throwable t) {
            plugin.getLogger().log(Level.WARNING, "Lỗi khi reload module " + id, t);
        }
    }

    @Override
    public List<String> debugInfo() {
        return List.of("enabled=" + enabled, "listeners=" + listeners.size(),
                "tasks=" + plugin.tasks().count(id));
    }

    private void releaseResources() {
        for (Listener listener : listeners) {
            HandlerList.unregisterAll(listener);
        }
        listeners.clear();
        plugin.tasks().cancelOwner(id);
        plugin.playerTicks().unregisterOwner(id);
        for (Class<?> type : services) {
            plugin.services().unregister(type);
        }
        services.clear();
    }

    protected abstract void onEnable() throws Exception;

    protected void onDisable() {
    }

    protected void onReload() {
    }

    protected final void listen(Listener listener) {
        Bukkit.getPluginManager().registerEvents(listener, plugin);
        listeners.add(listener);
    }

    protected final BukkitTask repeat(long delayTicks, long periodTicks, Runnable runnable) {
        return plugin.tasks().repeat(id, delayTicks, periodTicks, runnable);
    }

    protected final BukkitTask later(long delayTicks, Runnable runnable) {
        return plugin.tasks().later(id, delayTicks, runnable);
    }

    protected final void ticker(PlayerTicker ticker) {
        plugin.playerTicks().register(id, ticker);
    }

    protected final <T> void provide(Class<T> type, T implementation) {
        plugin.services().register(type, implementation);
        services.add(type);
    }

    /** The module's section in config.yml (never null). */
    protected final ConfigurationSection section() {
        ConfigurationSection section = plugin.configs().bundle().main().getConfigurationSection(id);
        return section != null ? section : new MemoryConfiguration();
    }

    protected final void debug(String message) {
        plugin.debug().log(id, () -> message);
    }

    protected final boolean debugging() {
        return plugin.debug().isEnabled(id);
    }
}
