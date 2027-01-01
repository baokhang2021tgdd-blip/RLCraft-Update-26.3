package dev.rlcraft.extreme.data;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.data.storage.DataStore;
import dev.rlcraft.extreme.data.storage.DatabaseExecutor;
import dev.rlcraft.extreme.data.storage.SqliteDataStore;
import dev.rlcraft.extreme.data.storage.YamlDataStore;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * Owns the in-memory player cache, async SQLite/YAML persistence, autosave and safe fallback.
 * If SQLite fails to open, the error is logged clearly and the server keeps running either on YAML
 * fallback or in read-only/memory mode.
 */
public final class PlayerDataManager implements Listener {

    private final RLCraftPlugin plugin;
    private final Map<UUID, PlayerProfile> cache = new ConcurrentHashMap<>();
    private DatabaseExecutor executor;
    private volatile DataStore store;
    private volatile boolean readOnly;
    private volatile String lastError;
    private BukkitTask autosaveTask;
    private int autosaveMinutes = 5;

    public PlayerDataManager(RLCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        executor = new DatabaseExecutor(plugin.getLogger());
        FileConfiguration config = plugin.configs().bundle().main();
        autosaveMinutes = Math.max(1, config.getInt("storage.autosave-minutes", 5));
        openStore(config);

        Bukkit.getPluginManager().registerEvents(this, plugin);
        scheduleAutosave();

        // Handle players already online (shouldn't happen on clean boot, guards against /reload).
        for (Player player : Bukkit.getOnlinePlayers()) {
            cache.putIfAbsent(player.getUniqueId(), new PlayerProfile(player.getUniqueId(), player.getName()));
        }
    }

    private void openStore(FileConfiguration config) {
        String type = config.getString("storage.type", "sqlite").toLowerCase(Locale.ROOT);
        boolean fallbackToYaml = config.getBoolean("storage.fallback-to-yaml", true);
        Path dataDir = plugin.getDataFolder().toPath();

        if (type.equals("yaml")) {
            try {
                YamlDataStore yaml = new YamlDataStore(dataDir, false);
                yaml.open();
                store = yaml;
                readOnly = false;
                return;
            } catch (Exception e) {
                lastError = "Không khởi tạo được YAML storage: " + e.getMessage();
                plugin.getLogger().log(Level.SEVERE, lastError, e);
                readOnly = true;
                return;
            }
        }

        String fileName = config.getString("storage.sqlite-file", "data.db");
        Path dbFile = dataDir.resolve(fileName);
        SqliteDataStore sqlite = new SqliteDataStore(dbFile, plugin.getLogger());
        try {
            Future<?> init = executor.submit(() -> {
                sqlite.open();
                return null;
            });
            init.get(15, TimeUnit.SECONDS);
            store = sqlite;
            readOnly = false;
            lastError = null;
        } catch (Exception e) {
            Throwable root = e.getCause() != null ? e.getCause() : e;
            lastError = root.getMessage();
            sqlite.close();
            plugin.getLogger().severe("========================================================");
            plugin.getLogger().severe("[DB] KHÔNG THỂ MỞ SQLITE (" + dbFile + ")");
            plugin.getLogger().severe("[DB] Nguyên nhân: " + lastError);
            if (root instanceof IllegalStateException) {
                plugin.getLogger().severe("[DB] Phát hiện schema mới hơn plugin -> bật chế độ CHỈ BỘ NHỚ để không ghi đè dữ liệu.");
                readOnly = true;
                return;
            }
            if (fallbackToYaml) {
                try {
                    YamlDataStore yaml = new YamlDataStore(dataDir, true);
                    yaml.open();
                    store = yaml;
                    readOnly = false;
                    plugin.getLogger().warning("[DB] Đã tự động chuyển sang lưu trữ YAML dự phòng. Server vẫn hoạt động bình thường.");
                } catch (Exception yamlErr) {
                    plugin.getLogger().log(Level.SEVERE, "[DB] YAML dự phòng cũng thất bại -> chuyển sang chế độ chỉ bộ nhớ (không lưu).", yamlErr);
                    readOnly = true;
                }
            } else {
                plugin.getLogger().severe("[DB] fallback-to-yaml=false -> chuyển sang chế độ chỉ bộ nhớ (không lưu).");
                readOnly = true;
            }
            plugin.getLogger().severe("========================================================");
        }
    }

    public void reloadSettings(FileConfiguration config) {
        int newMinutes = Math.max(1, config.getInt("storage.autosave-minutes", 5));
        if (newMinutes != autosaveMinutes) {
            autosaveMinutes = newMinutes;
            scheduleAutosave();
        }
    }

    private void scheduleAutosave() {
        if (autosaveTask != null) {
            autosaveTask.cancel();
        }
        long period = autosaveMinutes * 60L * 20L;
        autosaveTask = plugin.tasks().repeat("data-autosave", period, period, this::saveAllDirtyAsync);
    }

    public void shutdown() {
        if (autosaveTask != null) {
            autosaveTask.cancel();
            autosaveTask = null;
        }
        if (store != null && !readOnly && executor != null) {
            List<ProfileSnapshot> snapshots = collectSnapshots(false);
            if (!snapshots.isEmpty()) {
                executor.submit("final-flush", () -> {
                    try {
                        store.saveProfiles(snapshots);
                        plugin.getLogger().info("[DB] Đã lưu " + snapshots.size() + " hồ sơ người chơi khi tắt plugin.");
                    } catch (Exception e) {
                        plugin.getLogger().log(Level.SEVERE, "[DB] Lỗi khi lưu dữ liệu cuối cùng: " + e.getMessage(), e);
                    }
                });
            }
        }
        if (executor != null) {
            executor.shutdownAndWait(10);
        }
        if (store != null) {
            store.close();
            store = null;
        }
        cache.clear();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            return;
        }
        UUID uuid = event.getUniqueId();
        String name = event.getName();
        DataStore current = store;
        if (current == null) {
            cache.put(uuid, new PlayerProfile(uuid, name));
            return;
        }
        try {
            Future<Optional<ProfileSnapshot>> future = executor.submit(() -> current.loadProfile(uuid));
            Optional<ProfileSnapshot> loaded = future.get(5, TimeUnit.SECONDS);
            PlayerProfile profile = loaded.map(PlayerProfile::fromSnapshot)
                    .orElseGet(() -> new PlayerProfile(uuid, name));
            profile.setLastName(name);
            cache.put(uuid, profile);
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "[DB] Không tải được hồ sơ " + name + ", tạo tạm trong bộ nhớ: " + e.getMessage());
            cache.put(uuid, new PlayerProfile(uuid, name));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        cache.computeIfAbsent(player.getUniqueId(), id -> new PlayerProfile(id, player.getName()))
                .setLastName(player.getName());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        PlayerProfile profile = cache.remove(player.getUniqueId());
        plugin.debug().removeWatcher(player.getUniqueId());
        if (profile != null && store != null && !readOnly) {
            ProfileSnapshot snapshot = profile.snapshot();
            DataStore current = store;
            executor.submit("save-" + player.getName(), () -> {
                try {
                    current.saveProfile(snapshot);
                } catch (Exception e) {
                    plugin.getLogger().log(Level.WARNING, "[DB] Lỗi lưu hồ sơ " + player.getName() + ": " + e.getMessage());
                }
            });
        }
    }

    public void saveAllDirtyAsync() {
        DataStore current = store;
        if (current == null || readOnly) {
            return;
        }
        List<ProfileSnapshot> snapshots = collectSnapshots(true);
        if (snapshots.isEmpty()) {
            return;
        }
        executor.submit("autosave", () -> {
            try {
                current.saveProfiles(snapshots);
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "[DB] Lỗi autosave (" + snapshots.size() + " hồ sơ): " + e.getMessage());
            }
        });
    }

    private List<ProfileSnapshot> collectSnapshots(boolean onlyDirty) {
        List<ProfileSnapshot> list = new ArrayList<>();
        for (PlayerProfile profile : cache.values()) {
            if (!onlyDirty || profile.isDirty()) {
                list.add(profile.snapshot());
                profile.markClean();
            }
        }
        return list;
    }

    public PlayerProfile get(UUID uuid) {
        return cache.get(uuid);
    }

    public PlayerProfile getOrCreate(Player player) {
        return cache.computeIfAbsent(player.getUniqueId(), id -> new PlayerProfile(id, player.getName()));
    }

    public Collection<PlayerProfile> cachedProfiles() {
        return Collections.unmodifiableCollection(cache.values());
    }

    public DataStore store() {
        return store;
    }

    public DatabaseExecutor executor() {
        return executor;
    }

    public boolean isReadOnly() {
        return readOnly;
    }

    public String lastError() {
        return lastError;
    }

    public String storageDescription() {
        if (store == null) {
            return "Chỉ bộ nhớ (DB lỗi: " + lastError + ")";
        }
        return store.describe() + (readOnly ? " [CHỈ ĐỌC]" : "");
    }
}
