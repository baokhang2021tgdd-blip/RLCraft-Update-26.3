package dev.rlcraft.extreme;

import dev.rlcraft.extreme.command.RLCraftCommand;
import dev.rlcraft.extreme.core.ModuleManager;
import dev.rlcraft.extreme.core.ServiceRegistry;
import dev.rlcraft.extreme.core.config.ConfigBundle;
import dev.rlcraft.extreme.core.config.ConfigLoadException;
import dev.rlcraft.extreme.core.config.ConfigService;
import dev.rlcraft.extreme.core.debug.DebugService;
import dev.rlcraft.extreme.core.message.MessageService;
import dev.rlcraft.extreme.core.player.PlayerTickService;
import dev.rlcraft.extreme.core.task.TaskService;
import dev.rlcraft.extreme.core.util.Keys;
import dev.rlcraft.extreme.core.world.WorldFilter;
import dev.rlcraft.extreme.data.PlayerDataManager;
import dev.rlcraft.extreme.item.ItemRegistry;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;

/**
 * Plugin bootstrap. Owns the always-on core services and the {@link ModuleManager}
 * that toggles gameplay modules independently.
 */
public final class RLCraftPlugin extends JavaPlugin {

    private ConfigService configService;
    private MessageService messages;
    private TaskService tasks;
    private DebugService debug;
    private WorldFilter worldFilter;
    private ServiceRegistry services;
    private PlayerDataManager dataManager;
    private PlayerTickService playerTicks;
    private ItemRegistry itemRegistry;
    private ModuleManager modules;
    private boolean coreReady;

    @Override
    public void onEnable() {
        long start = System.nanoTime();
        Keys.init(this);

        configService = new ConfigService(this);
        try {
            configService.loadInitial();
        } catch (ConfigLoadException e) {
            getLogger().severe("Không thể tải cấu hình: " + e.getMessage());
            getLogger().severe("Plugin sẽ tự tắt để bảo vệ server. Sửa file và khởi động lại.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        try {
            tasks = new TaskService(this);
            messages = new MessageService(this);
            messages.load(configService.bundle());
            debug = new DebugService(this);
            debug.load(configService.bundle().main());
            worldFilter = new WorldFilter();
            worldFilter.load(configService.bundle().main());
            services = new ServiceRegistry();

            dataManager = new PlayerDataManager(this);
            dataManager.start();

            playerTicks = new PlayerTickService(this);
            playerTicks.start();

            itemRegistry = new ItemRegistry(this);
            itemRegistry.load(configService.bundle().items());

            modules = new ModuleManager(this);
            modules.registerDefaults();
            modules.enableConfigured();

            registerCommand();
            coreReady = true;
        } catch (Throwable t) {
            getLogger().log(Level.SEVERE, "Lỗi nghiêm trọng khi khởi động RLCraft, plugin sẽ tự tắt.", t);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        long ms = (System.nanoTime() - start) / 1_000_000L;
        getLogger().info("RLCraft " + getPluginMeta().getVersion() + " đã bật (" + ms + " ms). Lưu trữ: "
                + dataManager.storageDescription() + ". Module: " + modules.enabledSummary());
    }

    @Override
    public void onDisable() {
        if (modules != null) {
            modules.disableAll();
        }
        if (playerTicks != null) {
            playerTicks.stop();
        }
        if (dataManager != null) {
            dataManager.shutdown();
        }
        if (tasks != null) {
            tasks.cancelAll();
        }
        if (services != null) {
            services.clear();
        }
        if (messages != null) {
            messages.clearRuntimeState();
        }
        coreReady = false;
    }

    private void registerCommand() {
        PluginCommand command = getCommand("rlcraft");
        if (command == null) {
            getLogger().severe("Lệnh /rlcraft không có trong plugin.yml!");
            return;
        }
        RLCraftCommand executor = new RLCraftCommand(this);
        command.setExecutor(executor);
        command.setTabCompleter(executor);
    }

    /**
     * Safe reload: config files are parsed into a new bundle first; only if every file is valid
     * are services and modules switched over. Player data is never touched and no file is written.
     *
     * @return null on success, otherwise a human readable reason
     */
    public String reloadEverything() {
        ConfigBundle bundle;
        try {
            bundle = configService.reload();
        } catch (ConfigLoadException e) {
            getLogger().warning("Reload bị huỷ, giữ nguyên cấu hình cũ: " + e.getMessage());
            return e.getMessage();
        }
        messages.load(bundle);
        debug.load(bundle.main());
        worldFilter.load(bundle.main());
        dataManager.reloadSettings(bundle.main());
        itemRegistry.load(bundle.items());
        modules.applyReload();
        return null;
    }

    public boolean isCoreReady() {
        return coreReady;
    }

    public ConfigService configs() {
        return configService;
    }

    public MessageService messages() {
        return messages;
    }

    public TaskService tasks() {
        return tasks;
    }

    public DebugService debug() {
        return debug;
    }

    public WorldFilter worlds() {
        return worldFilter;
    }

    public ServiceRegistry services() {
        return services;
    }

    public PlayerDataManager data() {
        return dataManager;
    }

    public PlayerTickService playerTicks() {
        return playerTicks;
    }

    public ItemRegistry items() {
        return itemRegistry;
    }

    public ModuleManager modules() {
        return modules;
    }
}
