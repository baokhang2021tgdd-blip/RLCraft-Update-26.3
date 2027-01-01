package dev.rlcraft.extreme.event;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.api.WorldEventStartEvent;
import dev.rlcraft.extreme.command.CommandHooks;
import dev.rlcraft.extreme.core.AbstractModule;
import dev.rlcraft.extreme.core.message.MessageService;
import dev.rlcraft.extreme.core.util.LocationUtil;
import dev.rlcraft.extreme.core.util.Numbers;
import dev.rlcraft.extreme.data.storage.DataStore;
import dev.rlcraft.extreme.dungeon.DungeonService;
import dev.rlcraft.extreme.mob.MobService;
import dev.rlcraft.extreme.mob.MobTier;
import dev.rlcraft.extreme.progression.ProgressionService;
import dev.rlcraft.extreme.progression.SkillType;
import dev.rlcraft.extreme.survival.temperature.TemperatureService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldUnloadEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Random survival events: Blood Moon, Monster Invasion, Dangerous Weather, Night Hunter,
 * Elite Mob Spawn and Random Dungeon Discovery. Cooldowns persist in SQLite.
 */
public final class EventModule extends AbstractModule implements EventService, CommandHooks.EventHook, Listener {

    private static final List<String> ALL_EVENTS = List.of(
            "blood_moon", "monster_invasion", "dangerous_weather",
            "night_hunter", "elite_spawn", "dungeon_discovery"
    );

    private final Map<UUID, ActiveEvent> activeByWorld = new ConcurrentHashMap<>();
    private final Map<String, Long> cooldowns = new ConcurrentHashMap<>();
    private int checkIntervalSeconds = 20;

    public EventModule(RLCraftPlugin plugin) {
        super(plugin, "events", "Sự kiện sinh tồn ngẫu nhiên");
    }

    @Override
    protected void onEnable() {
        checkIntervalSeconds = Math.max(10, section().getInt("check-interval-seconds", 20));
        provide(EventService.class, this);
        provide(CommandHooks.EventHook.class, this);
        listen(this);
        loadCooldownsAsync();
        repeat(20L * checkIntervalSeconds, 20L * checkIntervalSeconds, this::tickScheduler);
        repeat(20L, 20L, this::tickActive);
    }

    @Override
    protected void onReload() {
        checkIntervalSeconds = Math.max(10, section().getInt("check-interval-seconds", 20));
    }

    @Override
    protected void onDisable() {
        for (UUID worldId : new ArrayList<>(activeByWorld.keySet())) {
            stopEvent(worldId, false);
        }
        activeByWorld.clear();
    }

    private void loadCooldownsAsync() {
        DataStore store = plugin.data().store();
        if (store == null || plugin.data().isReadOnly()) {
            return;
        }
        plugin.data().executor().submit("load-event-cd", () -> {
            try {
                Map<String, Long> loaded = store.loadEventCooldowns();
                cooldowns.putAll(loaded);
            } catch (Exception e) {
                plugin.getLogger().warning("[Events] Không tải được cooldown sự kiện: " + e.getMessage());
            }
        });
    }

    private void saveCooldownAsync(String id, long nextAllowed) {
        DataStore store = plugin.data().store();
        if (store == null || plugin.data().isReadOnly()) {
            return;
        }
        plugin.data().executor().submit("save-event-cd", () -> {
            try {
                store.saveEventCooldown(id, nextAllowed);
            } catch (Exception ignored) {
            }
        });
    }

    private void tickScheduler() {
        long now = System.currentTimeMillis();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (World world : Bukkit.getWorlds()) {
            if (world.getEnvironment() != World.Environment.NORMAL || !plugin.worlds().allowed(world)) {
                continue;
            }
            if (world.getPlayers().isEmpty() || activeByWorld.containsKey(world.getUID())) {
                continue;
            }
            for (String eventId : ALL_EVENTS) {
                ConfigurationSection cfg = eventConfig(eventId);
                if (!cfg.getBoolean("enabled", true)) {
                    continue;
                }
                Long readyAt = cooldowns.get(world.getName() + ":" + eventId);
                if (readyAt != null && now < readyAt) {
                    continue;
                }
                if (cfg.getBoolean("night-only", false) && !LocationUtil.isNight(world)) {
                    continue;
                }
                double chance = cfg.getDouble("chance-per-check", 0.01);
                if (rng.nextDouble() < chance) {
                    startEvent(eventId, world, false);
                    break;
                }
            }
        }
    }

    public boolean startEvent(String eventId, World world, boolean forced) {
        String id = eventId.toLowerCase(Locale.ROOT);
        if (!ALL_EVENTS.contains(id) || world == null) {
            return false;
        }
        if (activeByWorld.containsKey(world.getUID())) {
            return false;
        }
        ConfigurationSection cfg = eventConfig(id);
        int duration = Math.max(15, cfg.getInt("duration-seconds", 180));

        WorldEventStartEvent evt = new WorldEventStartEvent(id, world, duration);
        Bukkit.getPluginManager().callEvent(evt);
        if (evt.isCancelled()) {
            return false;
        }

        String displayName = displayName(id);
        BossBar bar = Bukkit.createBossBar(displayName + " (" + Numbers.formatDuration(duration) + ")",
                barColor(id), BarStyle.SOLID);
        bar.setProgress(1.0);
        for (Player p : world.getPlayers()) {
            bar.addPlayer(p);
            p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 0.6f, 0.9f);
        }

        long now = System.currentTimeMillis();
        ActiveEvent active = new ActiveEvent(id, world.getUID(), displayName, bar, now, duration);
        activeByWorld.put(world.getUID(), active);

        long cdMillis = cfg.getInt("cooldown-seconds", 1800) * 1000L;
        String cdKey = world.getName() + ":" + id;
        cooldowns.put(cdKey, now + cdMillis);
        if (!forced) {
            saveCooldownAsync(cdKey, now + cdMillis);
        }

        plugin.messages().broadcast("event.started",
                MessageService.ph("event", displayName),
                MessageService.ph("world", world.getName()),
                MessageService.ph("duration", Numbers.formatDuration(duration)));

        onEventStart(id, world, cfg);
        return true;
    }

    private void onEventStart(String id, World world, ConfigurationSection cfg) {
        switch (id) {
            case "blood_moon" -> {
                if (!LocationUtil.isNight(world)) {
                    world.setTime(13500L);
                }
                spawnWave(world, List.of("rotting_brute", "bone_archer", "night_stalker"), 2);
            }
            case "monster_invasion" -> spawnWave(world, List.of("rotting_brute", "venom_broodmother", "bone_archer"), 3);
            case "dangerous_weather" -> {
                world.setStorm(true);
                world.setThundering(true);
                double offset = cfg.getDouble("temperature-offset", -18.0);
                plugin.services().get(TemperatureService.class).ifPresent(t -> t.setWorldOffset(world, offset));
            }
            case "night_hunter" -> spawnWave(world, List.of("night_stalker"), 2);
            case "elite_spawn" -> {
                MobService mobs = plugin.services().get(MobService.class).orElse(null);
                List<Player> players = world.getPlayers();
                if (mobs != null && !players.isEmpty()) {
                    Player p = players.get(ThreadLocalRandom.current().nextInt(players.size()));
                    List<String> elites = mobs.mobIdsByTier(MobTier.ELITE);
                    if (!elites.isEmpty()) {
                        String eliteId = elites.get(ThreadLocalRandom.current().nextInt(elites.size()));
                        Location loc = p.getLocation().clone().add(offsetCoord(), 1, offsetCoord());
                        mobs.spawn(eliteId, loc, "event:" + id);
                    }
                }
            }
            case "dungeon_discovery" -> {
                List<Player> players = world.getPlayers();
                DungeonService ds = plugin.services().get(DungeonService.class).orElse(null);
                if (ds != null && !players.isEmpty()) {
                    Player p = players.get(ThreadLocalRandom.current().nextInt(players.size()));
                    ds.tryPlaceNear(world, p.getLocation()).ifPresent(did ->
                            plugin.messages().broadcast("event.dungeon-found", MessageService.ph("id", did)));
                }
            }
            default -> {
            }
        }
    }

    private void tickActive() {
        if (activeByWorld.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, ActiveEvent> e : new ArrayList<>(activeByWorld.entrySet())) {
            ActiveEvent ev = e.getValue();
            World world = Bukkit.getWorld(ev.worldId);
            if (world == null) {
                stopEvent(ev.worldId, false);
                continue;
            }
            long elapsed = (now - ev.startedAt) / 1000L;
            long remaining = ev.durationSeconds - elapsed;
            if (remaining <= 0) {
                stopEvent(ev.worldId, true);
                continue;
            }
            ev.bossBar.setProgress(Math.max(0.0, Math.min(1.0, (double) remaining / ev.durationSeconds)));
            ev.bossBar.setTitle(ev.displayName + " (" + Numbers.formatDuration(remaining) + ")");
            for (Player p : world.getPlayers()) {
                if (!ev.bossBar.getPlayers().contains(p)) {
                    ev.bossBar.addPlayer(p);
                }
            }
            // Periodic reinforcement wave for combat events
            if (elapsed > 0 && elapsed % 45 == 0
                    && (ev.id.equals("blood_moon") || ev.id.equals("monster_invasion"))) {
                spawnWave(world, List.of("rotting_brute", "bone_archer"), 1);
            }
        }
    }

    public boolean stopEvent(UUID worldId, boolean rewardPlayers) {
        ActiveEvent ev = activeByWorld.remove(worldId);
        if (ev == null) {
            return false;
        }
        ev.bossBar.removeAll();
        World world = Bukkit.getWorld(worldId);
        if (world != null) {
            if (ev.id.equals("dangerous_weather")) {
                plugin.services().get(TemperatureService.class).ifPresent(t -> t.clearWorldOffset(world));
            }
            if (rewardPlayers) {
                double xp = eventConfig(ev.id).getDouble("reward-xp", 40.0);
                plugin.services().get(ProgressionService.class).ifPresent(prog -> {
                    for (Player p : world.getPlayers()) {
                        prog.addXp(p, SkillType.ATTACK, xp);
                    }
                });
                plugin.messages().broadcast("event.ended", MessageService.ph("event", ev.displayName));
            }
        }
        return true;
    }

    private void spawnWave(World world, List<String> mobIds, int perPlayer) {
        MobService mobs = plugin.services().get(MobService.class).orElse(null);
        if (mobs == null) {
            return;
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (Player p : world.getPlayers()) {
            for (int i = 0; i < perPlayer; i++) {
                String mobId = mobIds.get(rng.nextInt(mobIds.size()));
                Location loc = p.getLocation().clone().add(offsetCoord(), 0, offsetCoord());
                loc.setY(world.getHighestBlockYAt(loc) + 1);
                mobs.spawn(mobId, loc, "event");
            }
        }
    }

    private static double offsetCoord() {
        double dist = 10.0 + ThreadLocalRandom.current().nextDouble() * 8.0;
        return ThreadLocalRandom.current().nextBoolean() ? dist : -dist;
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        stopEvent(event.getWorld().getUID(), false);
    }

    private ConfigurationSection eventConfig(String id) {
        ConfigurationSection s = section().getConfigurationSection("list." + id);
        return s != null ? s : new org.bukkit.configuration.MemoryConfiguration();
    }

    private static String displayName(String id) {
        return switch (id) {
            case "blood_moon" -> "Trăng Máu";
            case "monster_invasion" -> "Cuộc Xâm Lăng Quái Vật";
            case "dangerous_weather" -> "Thời Tiết Nguy Hiểm";
            case "night_hunter" -> "Thợ Săn Bóng Đêm";
            case "elite_spawn" -> "Quái Tinh Anh Xuất Hiện";
            case "dungeon_discovery" -> "Phát Hiện Hầm Ngục";
            default -> id;
        };
    }

    private static BarColor barColor(String id) {
        return switch (id) {
            case "blood_moon", "monster_invasion" -> BarColor.RED;
            case "dangerous_weather" -> BarColor.BLUE;
            case "night_hunter" -> BarColor.PURPLE;
            default -> BarColor.YELLOW;
        };
    }

    @Override
    public Optional<String> activeEventId(World world) {
        if (world == null) return Optional.empty();
        ActiveEvent ev = activeByWorld.get(world.getUID());
        return ev == null ? Optional.empty() : Optional.of(ev.id);
    }

    @Override
    public boolean isActive(World world, String eventId) {
        return activeEventId(world).map(id -> id.equalsIgnoreCase(eventId)).orElse(false);
    }

    @Override
    public boolean handle(CommandSender sender, String[] args) {
        if (args.length < 2 || args[1].equalsIgnoreCase("list")) {
            sender.sendMessage(plugin.messages().parse("<gold><bold>Sự kiện sinh tồn:</bold></gold>"));
            for (String id : ALL_EVENTS) {
                boolean enabled = eventConfig(id).getBoolean("enabled", true);
                sender.sendMessage(plugin.messages().parse("  <dark_gray>-</dark_gray> <white>" + id
                        + "</white> (" + displayName(id) + ") [" + (enabled ? "<green>BẬT</green>" : "<red>TẮT</red>") + "]"));
            }
            return true;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        if (action.equals("stop")) {
            World world = args.length >= 3 ? Bukkit.getWorld(args[2])
                    : (sender instanceof Player p ? p.getWorld() : Bukkit.getWorlds().getFirst());
            if (world == null) {
                sender.sendMessage(plugin.messages().parse("<red>Không tìm thấy thế giới.</red>"));
                return true;
            }
            boolean stopped = stopEvent(world.getUID(), false);
            sender.sendMessage(plugin.messages().parse(stopped
                    ? "<green>Đã dừng sự kiện tại " + world.getName() + ".</green>"
                    : "<yellow>Không có sự kiện nào đang chạy tại " + world.getName() + ".</yellow>"));
            return true;
        }
        if (action.equals("start")) {
            if (args.length < 3) {
                sender.sendMessage(plugin.messages().parse("<red>Dùng: /rlcraft event start <id> [world]</red>"));
                return true;
            }
            String id = args[2].toLowerCase(Locale.ROOT);
            World world = args.length >= 4 ? Bukkit.getWorld(args[3])
                    : (sender instanceof Player p ? p.getWorld() : Bukkit.getWorlds().getFirst());
            if (world == null) {
                sender.sendMessage(plugin.messages().parse("<red>Không tìm thấy thế giới.</red>"));
                return true;
            }
            boolean ok = startEvent(id, world, true);
            sender.sendMessage(plugin.messages().parse(ok
                    ? "<green>Đã bắt đầu sự kiện <white>" + id + "</white> tại " + world.getName() + ".</green>"
                    : "<red>Không thể bắt đầu (sai id, bị huỷ hoặc đang có sự kiện khác).</red>"));
            return true;
        }
        sender.sendMessage(plugin.messages().parse("<red>Dùng: /rlcraft event <list|start|stop> [id] [world]</red>"));
        return true;
    }

    @Override
    public List<String> complete(String[] args) {
        if (args.length == 2) return List.of("list", "start", "stop");
        if (args.length == 3 && args[1].equalsIgnoreCase("start")) return ALL_EVENTS;
        if ((args.length == 3 && args[1].equalsIgnoreCase("stop")) || args.length == 4) {
            return Bukkit.getWorlds().stream().map(World::getName).toList();
        }
        return Collections.emptyList();
    }

    @Override
    public List<String> debugInfo() {
        return List.of("activeWorlds=" + activeByWorld.size(), "trackedCooldowns=" + cooldowns.size());
    }

    private record ActiveEvent(String id, UUID worldId, String displayName, BossBar bossBar,
                               long startedAt, int durationSeconds) {
    }
}
