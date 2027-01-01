package dev.rlcraft.extreme.dungeon;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.api.DungeonPlaceEvent;
import dev.rlcraft.extreme.command.CommandHooks;
import dev.rlcraft.extreme.core.AbstractModule;
import dev.rlcraft.extreme.core.util.EffectUtil;
import dev.rlcraft.extreme.core.util.Keys;
import dev.rlcraft.extreme.core.util.LocationUtil;
import dev.rlcraft.extreme.data.storage.DataStore;
import dev.rlcraft.extreme.mob.MobService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.structure.Structure;
import org.bukkit.util.BlockVector;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Dungeon system built exclusively on admin-supplied vanilla {@code .nbt} structures stored under
 * {@code plugins/RLCraft/structures/}. Enforces global/world limits, spawn & spacing distances,
 * populates loot chests, wires traps and spawns mini-boss / final-boss mobs.
 */
public final class DungeonModule extends AbstractModule implements DungeonService, CommandHooks.DungeonHook, Listener {

    private final Map<String, DungeonDefinition> templates = new LinkedHashMap<>();
    private final Map<String, DataStore.DungeonRecord> placed = new ConcurrentHashMap<>();
    private File structuresDir;
    private int maxTotal = 25;
    private int maxPerWorld = 10;
    private int minFromSpawn = 200;
    private int minBetween = 180;

    public DungeonModule(RLCraftPlugin plugin) {
        super(plugin, "dungeons", "Hầm ngục (.nbt)");
    }

    @Override
    protected void onEnable() {
        structuresDir = new File(plugin.getDataFolder(), "structures");
        if (!structuresDir.exists() && !structuresDir.mkdirs()) {
            plugin.getLogger().warning("[Dungeon] Không tạo được thư mục structures/.");
        }
        loadConfig();
        loadPlacedAsync();
        provide(DungeonService.class, this);
        provide(CommandHooks.DungeonHook.class, this);
        listen(this);
    }

    @Override
    protected void onReload() {
        loadConfig();
    }

    private void loadConfig() {
        templates.clear();
        YamlConfiguration yaml = plugin.configs().bundle().structures();
        ConfigurationSection settings = yaml.getConfigurationSection("settings");
        if (settings != null) {
            maxTotal = Math.max(0, settings.getInt("max-total", 25));
            maxPerWorld = Math.max(0, settings.getInt("max-per-world", 10));
            minFromSpawn = Math.max(0, settings.getInt("min-distance-from-spawn", 200));
            minBetween = Math.max(32, settings.getInt("min-distance-between", 180));
        }
        ConfigurationSection root = yaml.getConfigurationSection("structures");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) continue;
            Set<String> worlds = new HashSet<>();
            s.getStringList("worlds").forEach(w -> worlds.add(w.toLowerCase(Locale.ROOT)));
            Set<String> biomes = new HashSet<>();
            s.getStringList("biomes").forEach(b -> biomes.add(b.toLowerCase(Locale.ROOT)));
            List<DungeonDefinition.LootEntry> loot = new ArrayList<>();
            for (Map<?, ?> m : s.getMapList("loot")) {
                Object item = m.get("item");
                if (item == null) continue;
                int min = m.get("min") instanceof Number n ? n.intValue() : 1;
                int max = m.get("max") instanceof Number n ? n.intValue() : min;
                double chance = m.get("chance") instanceof Number n ? n.doubleValue() : 0.5;
                loot.add(new DungeonDefinition.LootEntry(String.valueOf(item), min, max, chance));
            }
            DungeonDefinition def = new DungeonDefinition(
                    id.toLowerCase(Locale.ROOT),
                    s.getString("file", id + ".nbt"),
                    s.getString("name", id),
                    Collections.unmodifiableSet(worlds),
                    Collections.unmodifiableSet(biomes),
                    s.getBoolean("underground", true),
                    s.getInt("min-y", -30),
                    s.getInt("max-y", 45),
                    s.getDouble("chunk-chance", 0.002),
                    s.getString("mini-boss", ""),
                    s.getString("final-boss", ""),
                    Collections.unmodifiableList(loot)
            );
            templates.put(def.id(), def);
        }
        plugin.getLogger().info("Đã tải " + templates.size() + " cấu trúc dungeon (.nbt).");
    }

    private void loadPlacedAsync() {
        DataStore store = plugin.data().store();
        if (store == null || plugin.data().isReadOnly()) {
            return;
        }
        plugin.data().executor().submit("load-dungeons", () -> {
            try {
                for (DataStore.DungeonRecord r : store.loadDungeons()) {
                    placed.put(r.id(), r);
                }
            } catch (Exception e) {
                plugin.getLogger().warning("[Dungeon] Không tải được danh sách dungeon: " + e.getMessage());
            }
        });
    }

    private void saveRecordAsync(DataStore.DungeonRecord r) {
        DataStore store = plugin.data().store();
        if (store == null || plugin.data().isReadOnly()) return;
        plugin.data().executor().submit("save-dungeon", () -> {
            try {
                store.saveDungeon(r);
            } catch (Exception ignored) {
            }
        });
    }

    private void deleteRecordAsync(String id) {
        DataStore store = plugin.data().store();
        if (store == null || plugin.data().isReadOnly()) return;
        plugin.data().executor().submit("del-dungeon", () -> {
            try {
                store.deleteDungeon(id);
            } catch (Exception ignored) {
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onNewChunk(ChunkLoadEvent event) {
        if (!event.isNewChunk() || templates.isEmpty() || placed.size() >= maxTotal) {
            return;
        }
        World world = event.getWorld();
        if (world.getEnvironment() != World.Environment.NORMAL || !plugin.worlds().allowed(world)) {
            return;
        }
        if (countInWorld(world.getName()) >= maxPerWorld) {
            return;
        }
        int cx = (event.getChunk().getX() << 4) + 8;
        int cz = (event.getChunk().getZ() << 4) + 8;
        Location spawn = world.getSpawnLocation();
        if (distance2D(cx, cz, spawn.getBlockX(), spawn.getBlockZ()) < minFromSpawn) {
            return;
        }
        if (!farEnoughFromOthers(world.getName(), cx, cz)) {
            return;
        }
        String biome = LocationUtil.biomeKey(world.getBlockAt(cx, 64, cz).getBiome());
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (DungeonDefinition def : templates.values()) {
            if (def.chunkChance() <= 0) continue;
            if (!def.worlds().isEmpty() && !def.worlds().contains(world.getName().toLowerCase(Locale.ROOT))) continue;
            if (!def.biomes().isEmpty() && !def.biomes().contains(biome)) continue;
            if (rng.nextDouble() < def.chunkChance()) {
                int y = def.underground()
                        ? rng.nextInt(Math.min(def.minY(), def.maxY()), Math.max(def.minY(), def.maxY()) + 1)
                        : world.getHighestBlockYAt(cx, cz);
                placeStructure(def, new Location(world, cx, y, cz), false);
                return;
            }
        }
    }

    /** Places a {@code .nbt} file if present and passes {@link DungeonPlaceEvent}. */
    public String placeStructure(DungeonDefinition def, Location origin, boolean forced) {
        if (def == null || origin == null || origin.getWorld() == null) {
            return "Vị trí hoặc template không hợp lệ.";
        }
        File file = new File(structuresDir, def.fileName());
        if (!file.exists()) {
            return "Không tìm thấy file .nbt: plugins/RLCraft/structures/" + def.fileName();
        }
        if (!forced) {
            if (placed.size() >= maxTotal) return "Đã đạt giới hạn tổng dungeon.";
            if (countInWorld(origin.getWorld().getName()) >= maxPerWorld) return "Đã đạt giới hạn dungeon trong thế giới.";
        }
        DungeonPlaceEvent event = new DungeonPlaceEvent(def.id(), origin);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return "Sự kiện DungeonPlaceEvent bị huỷ bởi plugin khác.";
        }
        Structure structure;
        try {
            structure = Bukkit.getStructureManager().loadStructure(file);
        } catch (IOException e) {
            return "Lỗi đọc file .nbt: " + e.getMessage();
        }
        structure.place(origin, true, StructureRotation.NONE, Mirror.NONE, 0, 1.0f, ThreadLocalRandom.current());

        String id = def.id() + "-" + UUID.randomUUID().toString().substring(0, 8);
        DataStore.DungeonRecord record = new DataStore.DungeonRecord(
                id, def.id(), origin.getWorld().getName(),
                origin.getBlockX(), origin.getBlockY(), origin.getBlockZ(),
                System.currentTimeMillis()
        );
        placed.put(id, record);
        saveRecordAsync(record);

        populateDungeon(def, origin, structure.getSize(), id);
        return null;
    }

    private void populateDungeon(DungeonDefinition def, Location origin, BlockVector size, String dungeonId) {
        World world = origin.getWorld();
        int maxX = Math.min(size.getBlockX(), 48);
        int maxY = Math.min(size.getBlockY(), 32);
        int maxZ = Math.min(size.getBlockZ(), 48);
        Location center = origin.clone().add(maxX / 2.0, 1.0, maxZ / 2.0);
        ThreadLocalRandom rng = ThreadLocalRandom.current();

        for (int dx = 0; dx < maxX; dx++) {
            for (int dy = 0; dy < maxY; dy++) {
                for (int dz = 0; dz < maxZ; dz++) {
                    Block b = world.getBlockAt(origin.getBlockX() + dx, origin.getBlockY() + dy, origin.getBlockZ() + dz);
                    if (b.getType() == Material.CHEST && b.getState() instanceof Chest chest) {
                        chest.getPersistentDataContainer().set(Keys.DUNGEON_CHEST, PersistentDataType.STRING, dungeonId);
                        chest.update();
                        fillLoot(chest.getBlockInventory(), def.loot(), rng);
                    }
                }
            }
        }
        MobService mobs = plugin.services().get(MobService.class).orElse(null);
        if (mobs != null) {
            if (!def.miniBossId().isBlank()) {
                mobs.spawn(def.miniBossId(), origin.clone().add(maxX * 0.3, 1.0, maxZ * 0.3), "dungeon:" + dungeonId);
            }
            if (!def.finalBossId().isBlank()) {
                mobs.spawn(def.finalBossId(), center, "dungeon:" + dungeonId);
            }
        }
    }

    private void fillLoot(Inventory inv, List<DungeonDefinition.LootEntry> entries, ThreadLocalRandom rng) {
        for (DungeonDefinition.LootEntry entry : entries) {
            if (rng.nextDouble() > entry.chance()) continue;
            int amount = entry.minAmount() >= entry.maxAmount()
                    ? entry.minAmount()
                    : rng.nextInt(entry.minAmount(), entry.maxAmount() + 1);
            ItemStack stack = plugin.items().create(entry.itemId(), amount);
            if (stack == null) {
                Material vanilla = Material.matchMaterial(entry.itemId().toUpperCase(Locale.ROOT));
                if (vanilla != null) {
                    stack = new ItemStack(vanilla, Math.max(1, Math.min(64, amount)));
                }
            }
            if (stack != null) {
                int slot = rng.nextInt(inv.getSize());
                inv.setItem(slot, stack);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrapTrigger(PlayerInteractEvent event) {
        if (event.getAction() != Action.PHYSICAL || event.getClickedBlock() == null) {
            return;
        }
        Material mat = event.getClickedBlock().getType();
        if (mat != Material.STONE_PRESSURE_PLATE && mat != Material.POLISHED_BLACKSTONE_PRESSURE_PLATE) {
            return;
        }
        Player p = event.getPlayer();
        if (!plugin.worlds().allowed(p.getWorld())) return;
        // Only trigger inside registered dungeon radii (24 blocks)
        for (DataStore.DungeonRecord r : placed.values()) {
            if (!r.world().equals(p.getWorld().getName())) continue;
            if (distance2D(p.getLocation().getBlockX(), p.getLocation().getBlockZ(), r.x(), r.z()) <= 32.0
                    && Math.abs(p.getLocation().getBlockY() - r.y()) <= 24) {
                EffectUtil.applyVisible(p, PotionEffectType.POISON, 80, 0);
                p.playSound(p.getLocation(), Sound.BLOCK_DISPENSER_LAUNCH, 0.9f, 0.6f);
                return;
            }
        }
    }

    private int countInWorld(String worldName) {
        int c = 0;
        for (DataStore.DungeonRecord r : placed.values()) {
            if (r.world().equalsIgnoreCase(worldName)) c++;
        }
        return c;
    }

    private boolean farEnoughFromOthers(String worldName, int x, int z) {
        for (DataStore.DungeonRecord r : placed.values()) {
            if (r.world().equalsIgnoreCase(worldName) && distance2D(x, z, r.x(), r.z()) < minBetween) {
                return false;
            }
        }
        return true;
    }

    private static double distance2D(int x1, int z1, int x2, int z2) {
        long dx = x1 - x2;
        long dz = z1 - z2;
        return Math.sqrt(dx * dx + dz * dz);
    }

    @Override
    public List<String> templateIds() {
        return List.copyOf(templates.keySet());
    }

    @Override
    public Optional<String> tryPlaceNear(World world, Location hint) {
        if (templates.isEmpty() || world == null || hint == null) {
            return Optional.empty();
        }
        List<DungeonDefinition> list = new ArrayList<>(templates.values());
        DungeonDefinition def = list.get(ThreadLocalRandom.current().nextInt(list.size()));
        int ox = hint.getBlockX() + ThreadLocalRandom.current().nextInt(-48, 49);
        int oz = hint.getBlockZ() + ThreadLocalRandom.current().nextInt(-48, 49);
        int oy = def.underground() ? Math.max(world.getMinHeight() + 8, def.minY()) : world.getHighestBlockYAt(ox, oz);
        String err = placeStructure(def, new Location(world, ox, oy, oz), false);
        return err == null ? Optional.of(def.id() + " @ " + ox + "," + oy + "," + oz) : Optional.empty();
    }

    @Override
    public int totalCount() {
        return placed.size();
    }

    @Override
    public boolean handle(CommandSender sender, String[] args) {
        if (args.length < 2 || args[1].equalsIgnoreCase("list")) {
            sender.sendMessage(plugin.messages().parse("<gold><bold>Dungeon:</bold></gold> <gray>"
                    + placed.size() + "/" + maxTotal + " đã đặt, " + templates.size() + " mẫu .nbt</gray>"));
            for (DungeonDefinition def : templates.values()) {
                boolean exists = new File(structuresDir, def.fileName()).exists();
                sender.sendMessage(plugin.messages().parse("  <dark_gray>-</dark_gray> <white>" + def.id()
                        + "</white> (" + def.fileName() + ") " + (exists ? "<green>[OK]</green>" : "<red>[thiếu file]</red>")));
            }
            return true;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        if (action.equals("info")) {
            for (DataStore.DungeonRecord r : placed.values()) {
                sender.sendMessage(plugin.messages().parse("  <dark_gray>-</dark_gray> <yellow>" + r.id()
                        + "</yellow> <gray>" + r.templateId() + " @ " + r.world() + " (" + r.x() + "," + r.y() + "," + r.z() + ")</gray>"));
            }
            if (placed.isEmpty()) {
                sender.sendMessage(plugin.messages().parse("<gray>Chưa có dungeon nào được ghi nhận.</gray>"));
            }
            return true;
        }
        if (action.equals("remove")) {
            if (args.length < 3) {
                sender.sendMessage(plugin.messages().parse("<red>Dùng: /rlcraft dungeon remove <id></red>"));
                return true;
            }
            DataStore.DungeonRecord removed = placed.remove(args[2]);
            if (removed == null) {
                sender.sendMessage(plugin.messages().parse("<red>Không tìm thấy dungeon id: " + args[2] + "</red>"));
                return true;
            }
            deleteRecordAsync(args[2]);
            sender.sendMessage(plugin.messages().parse("<green>Đã xoá bản ghi dungeon <white>" + args[2] + "</white> (block trong thế giới giữ nguyên).</green>"));
            return true;
        }
        if (action.equals("place")) {
            if (args.length < 3) {
                sender.sendMessage(plugin.messages().parse("<red>Dùng: /rlcraft dungeon place <template> [world x y z]</red>"));
                return true;
            }
            DungeonDefinition def = templates.get(args[2].toLowerCase(Locale.ROOT));
            if (def == null) {
                sender.sendMessage(plugin.messages().parse("<red>Không có template: " + args[2] + "</red>"));
                return true;
            }
            Location loc;
            if (args.length >= 7) {
                World w = Bukkit.getWorld(args[3]);
                if (w == null) {
                    sender.sendMessage(plugin.messages().parse("<red>Không tìm thấy thế giới: " + args[3] + "</red>"));
                    return true;
                }
                try {
                    loc = new Location(w, Integer.parseInt(args[4]), Integer.parseInt(args[5]), Integer.parseInt(args[6]));
                } catch (NumberFormatException e) {
                    sender.sendMessage(plugin.messages().parse("<red>Toạ độ không hợp lệ.</red>"));
                    return true;
                }
            } else if (sender instanceof Player p) {
                loc = p.getLocation();
            } else {
                sender.sendMessage(plugin.messages().parse("<red>Console phải truyền: /rlcraft dungeon place <template> <world> <x> <y> <z></red>"));
                return true;
            }
            String err = placeStructure(def, loc, true);
            sender.sendMessage(plugin.messages().parse(err == null
                    ? "<green>Đã đặt dungeon <white>" + def.id() + "</white> tại " + LocationUtil.shortCoords(loc) + ".</green>"
                    : "<red>" + err + "</red>"));
            return true;
        }
        sender.sendMessage(plugin.messages().parse("<red>Dùng: /rlcraft dungeon <list|place|remove|info></red>"));
        return true;
    }

    @Override
    public List<String> complete(String[] args) {
        if (args.length == 2) return List.of("list", "place", "remove", "info");
        if (args.length == 3 && args[1].equalsIgnoreCase("place")) return templateIds();
        if (args.length == 3 && args[1].equalsIgnoreCase("remove")) return List.copyOf(placed.keySet());
        return Collections.emptyList();
    }

    @Override
    public List<String> debugInfo() {
        return List.of("templates=" + templates.size(), "placed=" + placed.size() + "/" + maxTotal);
    }
}
