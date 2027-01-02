package dev.rlcraft.extreme.earlygame;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.AbstractModule;
import dev.rlcraft.extreme.core.util.Keys;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapelessRecipe;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lightweight Realistic Torches implementation:
 * - Tracks player-placed torches and persists remaining burn timestamps across restarts ({@code torches.yml}).
 * - Extinguishes expired torches inside loaded chunks only (never force-loads chunks), dropping {@code unlit_torch}.
 * - Registers shapeless relight recipes ({@code unlit_torch + COAL/CHARCOAL -> TORCH}).
 */
public final class RealisticTorchModule extends AbstractModule implements Listener {

    private record TorchPos(UUID worldId, int x, int y, int z) {
        static TorchPos of(Block b) {
            return new TorchPos(b.getWorld().getUID(), b.getX(), b.getY(), b.getZ());
        }

        String encode() {
            return worldId + "," + x + "," + y + "," + z;
        }

        static TorchPos decode(String raw) {
            String[] p = raw.split(",");
            if (p.length != 4) {
                return null;
            }
            try {
                return new TorchPos(UUID.fromString(p[0]),
                        Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }

    private final Map<TorchPos, Long> burnOutAt = new ConcurrentHashMap<>();
    private final List<NamespacedKey> relightRecipeKeys = new ArrayList<>();
    private final AtomicBoolean dirty = new AtomicBoolean(false);
    private Path storeFile;
    private long burnDurationMs = 28_800_000L; // 576000 ticks = 28800s = 8h (realistictorches.cfg)
    private boolean generateLitTorches = false; // realistictorches.cfg: world.generateLitTorches=false
    private boolean matchboxCreatesFire = true; // realistictorches.cfg: matchbox.createsFire=true
    private int matchboxDurability = 64;        // realistictorches.cfg: matchbox.durability=64 (maxDamage=63)
    private int maxTracked = 4000;

    public RealisticTorchModule(RLCraftPlugin plugin) {
        super(plugin, "realistic_torches", "Đuốc cháy hết hạn (Realistic Torches)");
    }

    /**
     * Pure helper for A14-10: tracks a world-generated lit torch only when enabled in config
     * and the coordinate is not already tracked (preventing duplicate entries).
     */
    public static boolean shouldTrackGeneratedTorch(boolean generateLitTorches, boolean alreadyTracked) {
        return generateLitTorches && !alreadyTracked;
    }

    /** Pure helper for A14-10: validates matchbox fire creation conditions. */
    public static boolean shouldCreateMatchboxFire(boolean createsFire, boolean isAirTarget, int remainingUses) {
        return createsFire && isAirTarget && remainingUses > 0;
    }

    @Override
    protected void onEnable() {
        loadConfig();
        storeFile = plugin.getDataFolder().toPath().resolve("torches.yml");
        loadTorches();
        registerRelightRecipes();
        listen(this);
        repeat(200L, 200L, this::tickTorches);
        repeat(1200L, 1200L, this::saveIfDirty); // Periodic durability flush every 60s
    }

    @Override
    protected void onReload() {
        loadConfig();
        clearRelightRecipes();
        registerRelightRecipes();
    }

    @Override
    protected void onDisable() {
        saveTorches();
        clearRelightRecipes();
        burnOutAt.clear();
    }

    private void loadConfig() {
        burnDurationMs = Math.max(30L, section().getLong("burn-seconds", 28800L)) * 1000L;
        generateLitTorches = section().getBoolean("generate-lit-torches", false);
        matchboxCreatesFire = section().getBoolean("matchbox-creates-fire", true);
        matchboxDurability = Math.max(1, section().getInt("matchbox-durability", 64));
        maxTracked = Math.max(100, section().getInt("max-tracked", 4000));
    }

    private void registerRelightRecipes() {
        ItemStack unlit = plugin.items().create("unlit_torch", 1);
        if (unlit != null) {
            RecipeChoice unlitChoice = new RecipeChoice.ExactChoice(List.of(unlit));
            addRelightRecipe("relight_torch_coal", unlitChoice, Material.COAL);
            addRelightRecipe("relight_torch_charcoal", unlitChoice, Material.CHARCOAL);
        }
        registerMatchboxRecipes(unlit);
    }

    /**
     * Registers exact verified recipes from {@code RealisticTorches-1.12.2-2.1.2.jar}:
     * - {@code matchbox.json}: shaped ["PPP", "SSS"] (paper + any wooden slab) -> 1 matchbox
     * - {@code matchbox_repair.json}: shapeless 2 matchbox -> 1 matchbox
     * - {@code torch_lit.json}: shapeless 1 unlit_torch + 1 matchbox -> 1 torch
     */
    private void registerMatchboxRecipes(ItemStack unlit) {
        ItemStack matchbox = plugin.items().create("matchbox", 1);
        if (matchbox == null) {
            return;
        }
        // 1. matchbox.json
        NamespacedKey craftKey = Keys.key("matchbox");
        Bukkit.removeRecipe(craftKey);
        org.bukkit.inventory.ShapedRecipe craft = new org.bukkit.inventory.ShapedRecipe(craftKey, matchbox);
        craft.shape("PPP", "SSS");
        craft.setIngredient('P', Material.PAPER);
        craft.setIngredient('S', new RecipeChoice.MaterialChoice(org.bukkit.Tag.WOODEN_SLABS));
        Bukkit.addRecipe(craft);
        relightRecipeKeys.add(craftKey);

        // 2. matchbox_repair.json
        NamespacedKey repairKey = Keys.key("matchbox_repair");
        Bukkit.removeRecipe(repairKey);
        RecipeChoice matchboxChoice = new RecipeChoice.ExactChoice(List.of(matchbox));
        ShapelessRecipe repair = new ShapelessRecipe(repairKey, matchbox.clone());
        repair.addIngredient(matchboxChoice);
        repair.addIngredient(matchboxChoice);
        Bukkit.addRecipe(repair);
        relightRecipeKeys.add(repairKey);

        // 3. torch_lit.json (unlit_torch + matchbox -> torch)
        if (unlit != null) {
            NamespacedKey lightKey = Keys.key("relight_torch_matchbox");
            Bukkit.removeRecipe(lightKey);
            ShapelessRecipe light = new ShapelessRecipe(lightKey, new ItemStack(Material.TORCH, 1));
            light.addIngredient(new RecipeChoice.ExactChoice(List.of(unlit)));
            light.addIngredient(matchboxChoice);
            Bukkit.addRecipe(light);
            relightRecipeKeys.add(lightKey);
        }
    }

    private void addRelightRecipe(String id, RecipeChoice unlitChoice, Material fuel) {
        NamespacedKey key = Keys.key(id);
        Bukkit.removeRecipe(key);
        ShapelessRecipe recipe = new ShapelessRecipe(key, new ItemStack(Material.TORCH, 1));
        recipe.addIngredient(unlitChoice);
        recipe.addIngredient(fuel);
        Bukkit.addRecipe(recipe);
        relightRecipeKeys.add(key);
    }

    private void clearRelightRecipes() {
        for (NamespacedKey key : relightRecipeKeys) {
            Bukkit.removeRecipe(key);
        }
        relightRecipeKeys.clear();
    }

    private void loadTorches() {
        burnOutAt.clear();
        if (storeFile == null || !Files.exists(storeFile)) {
            return;
        }
        try {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(storeFile.toFile());
            List<String> entries = yaml.getStringList("torches");
            for (String line : entries) {
                int sep = line.lastIndexOf('=');
                if (sep <= 0) {
                    continue;
                }
                TorchPos pos = TorchPos.decode(line.substring(0, sep));
                if (pos == null) {
                    continue;
                }
                try {
                    long ts = Long.parseLong(line.substring(sep + 1));
                    burnOutAt.put(pos, ts);
                } catch (NumberFormatException ignored) {
                }
            }
            plugin.getLogger().info("[realistic_torches] Đã nạp " + burnOutAt.size() + " đuốc từ torches.yml.");
        } catch (Exception e) {
            plugin.getLogger().warning("[realistic_torches] Không đọc được torches.yml: " + e.getMessage());
        }
    }

    private void saveIfDirty() {
        if (dirty.compareAndSet(true, false)) {
            saveTorches();
        }
    }

    private void saveTorches() {
        if (storeFile == null) {
            return;
        }
        try {
            Files.createDirectories(storeFile.getParent());
            YamlConfiguration yaml = new YamlConfiguration();
            List<String> entries = new ArrayList<>(burnOutAt.size());
            for (Map.Entry<TorchPos, Long> e : burnOutAt.entrySet()) {
                entries.add(e.getKey().encode() + "=" + e.getValue());
            }
            yaml.set("torches", entries);
            Files.writeString(storeFile, yaml.saveToString(), StandardCharsets.UTF_8);
            dirty.set(false);
        } catch (IOException e) {
            plugin.getLogger().warning("[realistic_torches] Không lưu được torches.yml: " + e.getMessage());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block b = event.getBlockPlaced();
        if (!plugin.worlds().allowed(b.getWorld()) || !isLitTorch(b.getType())) {
            return;
        }
        if (event.getPlayer().getGameMode() == GameMode.CREATIVE) {
            return;
        }
        if (burnOutAt.size() < maxTracked) {
            burnOutAt.put(TorchPos.of(b), System.currentTimeMillis() + burnDurationMs);
            dirty.set(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (burnOutAt.remove(TorchPos.of(event.getBlock())) != null) {
            dirty.set(true);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onRelight(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        ItemStack held = event.getItem();
        if (held == null || held.getType() != Material.FLINT_AND_STEEL) {
            return;
        }
        Block clicked = event.getClickedBlock();
        if (clicked == null || !isLitTorch(clicked.getType())) {
            return;
        }
        TorchPos pos = TorchPos.of(clicked);
        if (burnOutAt.containsKey(pos)) {
            burnOutAt.put(pos, System.currentTimeMillis() + burnDurationMs);
            dirty.set(true);
            clicked.getWorld().playSound(clicked.getLocation(), Sound.ITEM_FLINTANDSTEEL_USE, 0.7f, 1.1f);
            event.getPlayer().sendMessage(plugin.messages().parse("<gold>🔥 Đã thắp mới thời gian cháy của đuốc."));
        }
    }

    private void tickTorches() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<TorchPos, Long>> it = burnOutAt.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<TorchPos, Long> e = it.next();
            if (now < e.getValue()) {
                continue;
            }
            TorchPos pos = e.getKey();
            World world = Bukkit.getWorld(pos.worldId());
            if (world == null || !world.isChunkLoaded(pos.x() >> 4, pos.z() >> 4)) {
                continue;
            }
            it.remove();
            dirty.set(true);
            Block b = world.getBlockAt(pos.x(), pos.y(), pos.z());
            if (!isLitTorch(b.getType())) {
                continue;
            }
            b.setType(Material.AIR, true);
            Location center = b.getLocation().add(0.5, 0.5, 0.5);
            world.spawnParticle(Particle.LARGE_SMOKE, center, 6, 0.1, 0.1, 0.1, 0.02);
            world.playSound(center, Sound.BLOCK_FIRE_EXTINGUISH, 0.5f, 1.2f);
            ItemStack unlit = plugin.items().create("unlit_torch", 1);
            if (unlit != null) {
                world.dropItemNaturally(center, unlit);
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onMatchboxFire(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        ItemStack held = event.getItem();
        if (held == null || held.getType().isAir()) {
            return;
        }
        var defOpt = plugin.items().resolve(held);
        if (defOpt.isEmpty() || !"matchbox".equals(defOpt.get().id())) {
            return;
        }
        event.setCancelled(true);
        Block clicked = event.getClickedBlock();
        if (clicked == null || event.getBlockFace() == null) {
            return;
        }
        Block target = clicked.getRelative(event.getBlockFace());
        int uses = dev.rlcraft.extreme.item.ItemFactory.getUses(held, defOpt.get());
        if (!shouldCreateMatchboxFire(matchboxCreatesFire, target.getType().isAir(), uses)) {
            return;
        }
        target.setType(Material.FIRE, true);
        target.getWorld().playSound(target.getLocation(), Sound.ITEM_FLINTANDSTEEL_USE, 1.0f, 0.8f + (float) (Math.random() * 0.4));
        int nextUses = uses - 1;
        if (nextUses <= 0) {
            held.setAmount(held.getAmount() - 1);
        } else {
            dev.rlcraft.extreme.item.ItemFactory.setUses(plugin, held, defOpt.get(), nextUses);
        }
    }

    /** Matches ItemMatchbox#setNoRepair(): disables anvil repair on matchbox items. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onMatchboxAnvil(org.bukkit.event.inventory.PrepareAnvilEvent event) {
        for (ItemStack slot : event.getInventory().getContents()) {
            if (slot != null && !slot.getType().isAir()) {
                var def = plugin.items().resolve(slot);
                if (def.isPresent() && "matchbox".equals(def.get().id())) {
                    event.setResult(null);
                    return;
                }
            }
        }
    }

    private static boolean isLitTorch(Material type) {
        return type == Material.TORCH || type == Material.WALL_TORCH;
    }

    @Override
    public List<String> debugInfo() {
        return List.of("trackedTorches=" + burnOutAt.size(),
                "relightRecipes=" + relightRecipeKeys.size(),
                "burnSeconds=" + (burnDurationMs / 1000L),
                "generateLitTorches=" + generateLitTorches,
                "matchboxCreatesFire=" + matchboxCreatesFire,
                "matchboxDurability=" + matchboxDurability);
    }
}
