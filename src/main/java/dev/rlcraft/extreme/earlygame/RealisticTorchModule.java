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

    /** Pure helper for D12-02: remaining matchbox uses after one relighting craft (0 = consumed). */
    public static int computeRemainingMatchboxUses(int currentUses) {
        return Math.max(0, currentUses - 1);
    }

    /** Pure helper for D12-02: repaired matchbox uses from combining two matchboxes, clamped to maxUses. */
    public static int computeMatchboxRepairUses(int usesA, int usesB, int maxUses) {
        if (maxUses <= 0) {
            return 0;
        }
        return Math.min(maxUses, Math.max(0, usesA) + Math.max(0, usesB));
    }

    /** Pure helper for D12-02: validates both repair inputs are genuine matchbox items with positive uses. */
    public static boolean isValidMatchboxRepair(boolean isMatchboxA, int usesA, boolean isMatchboxB, int usesB) {
        return isMatchboxA && isMatchboxB && usesA > 0 && usesB > 0;
    }

    /** Pure helper for D12-02: validates torch relighting inputs (genuine unlit_torch + matchbox with uses > 0). */
    public static boolean isValidMatchboxRelight(boolean isUnlitTorch, boolean isMatchbox, int matchboxUses) {
        return isUnlitTorch && isMatchbox && matchboxUses > 0;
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
     * - {@code matchbox_repair.json}: shapeless 2 matchbox (any damage) -> 1 matchbox
     * - {@code torch_lit.json}: shapeless 1 unlit_torch + 1 matchbox (any damage) -> 1 torch
     *
     * <p>D12-02: Uses {@link Material#FLINT_AND_STEEL} as the recipe placeholder so damaged matchboxes
     * (whose PDC/lore uses count differs from a fresh item) match, while {@code PrepareItemCraftEvent}
     * strictly validates custom PDC item identity and {@code CraftItemEvent} returns the damaged container item.
     */
    private void registerMatchboxRecipes(ItemStack unlit) {
        ItemStack matchbox = plugin.items().create("matchbox", 1);
        if (matchbox == null) {
            return;
        }
        plugin.items().resolve(matchbox).ifPresent(def ->
                dev.rlcraft.extreme.item.ItemFactory.setUses(plugin, matchbox, def, matchboxDurability));
        // 1. matchbox.json
        NamespacedKey craftKey = Keys.key("matchbox");
        Bukkit.removeRecipe(craftKey);
        org.bukkit.inventory.ShapedRecipe craft = new org.bukkit.inventory.ShapedRecipe(craftKey, matchbox);
        craft.shape("PPP", "SSS");
        craft.setIngredient('P', Material.PAPER);
        craft.setIngredient('S', new RecipeChoice.MaterialChoice(org.bukkit.Tag.WOODEN_SLABS));
        Bukkit.addRecipe(craft);
        relightRecipeKeys.add(craftKey);

        // 2. matchbox_repair.json (accepts any-damage matchboxes; validated in PrepareItemCraftEvent)
        NamespacedKey repairKey = Keys.key("matchbox_repair");
        Bukkit.removeRecipe(repairKey);
        ShapelessRecipe repair = new ShapelessRecipe(repairKey, matchbox.clone());
        repair.addIngredient(Material.FLINT_AND_STEEL);
        repair.addIngredient(Material.FLINT_AND_STEEL);
        Bukkit.addRecipe(repair);
        relightRecipeKeys.add(repairKey);

        // 3. torch_lit.json (unlit_torch + any-damage matchbox -> torch; returns damaged matchbox)
        if (unlit != null) {
            NamespacedKey lightKey = Keys.key("relight_torch_matchbox");
            Bukkit.removeRecipe(lightKey);
            ShapelessRecipe light = new ShapelessRecipe(lightKey, new ItemStack(Material.TORCH, 1));
            light.addIngredient(new RecipeChoice.ExactChoice(List.of(unlit)));
            light.addIngredient(Material.FLINT_AND_STEEL);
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

    /**
     * D12-02: Validates custom PDC identity for {@code matchbox_repair} and {@code relight_torch_matchbox}
     * so damaged matchboxes are accepted while vanilla flint-and-steel is strictly rejected.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareMatchboxCraft(org.bukkit.event.inventory.PrepareItemCraftEvent event) {
        org.bukkit.inventory.Recipe recipe = event.getRecipe();
        if (!(recipe instanceof org.bukkit.Keyed keyed)) {
            return;
        }
        String key = keyed.getKey().getKey();
        if (!"matchbox_repair".equals(key) && !"relight_torch_matchbox".equals(key)) {
            return;
        }
        ItemStack[] matrix = event.getInventory().getMatrix();
        if ("matchbox_repair".equals(key)) {
            ItemStack[] boxes = new ItemStack[2];
            int count = 0;
            for (ItemStack item : matrix) {
                if (item == null || item.getType().isAir()) {
                    continue;
                }
                if (count >= 2) {
                    event.getInventory().setResult(null);
                    return;
                }
                boxes[count++] = item;
            }
            if (count != 2) {
                event.getInventory().setResult(null);
                return;
            }
            var defA = plugin.items().resolve(boxes[0]).orElse(null);
            var defB = plugin.items().resolve(boxes[1]).orElse(null);
            boolean isA = defA != null && "matchbox".equals(defA.id());
            boolean isB = defB != null && "matchbox".equals(defB.id());
            int usesA = isA ? dev.rlcraft.extreme.item.ItemFactory.getUses(boxes[0], defA) : 0;
            int usesB = isB ? dev.rlcraft.extreme.item.ItemFactory.getUses(boxes[1], defB) : 0;
            if (!isValidMatchboxRepair(isA, usesA, isB, usesB)) {
                event.getInventory().setResult(null);
                return;
            }
            ItemStack repaired = plugin.items().create("matchbox", 1);
            if (repaired != null) {
                int maxUses = Math.min(matchboxDurability, defA.maxUses());
                dev.rlcraft.extreme.item.ItemFactory.setUses(plugin, repaired, defA,
                        computeMatchboxRepairUses(usesA, usesB, maxUses));
                event.getInventory().setResult(repaired);
            }
        } else {
            // relight_torch_matchbox
            ItemStack torchItem = null;
            ItemStack boxItem = null;
            for (ItemStack item : matrix) {
                if (item == null || item.getType().isAir()) {
                    continue;
                }
                var def = plugin.items().resolve(item).orElse(null);
                if (def == null) {
                    event.getInventory().setResult(null);
                    return;
                }
                if ("unlit_torch".equals(def.id()) && torchItem == null) {
                    torchItem = item;
                } else if ("matchbox".equals(def.id()) && boxItem == null) {
                    boxItem = item;
                } else {
                    event.getInventory().setResult(null);
                    return;
                }
            }
            var boxDef = boxItem != null ? plugin.items().resolve(boxItem).orElse(null) : null;
            int uses = boxDef != null ? dev.rlcraft.extreme.item.ItemFactory.getUses(boxItem, boxDef) : 0;
            if (!isValidMatchboxRelight(torchItem != null, boxDef != null, uses)) {
                event.getInventory().setResult(null);
            }
        }
    }

    /** Pure helper for D14-03: allows only single-item craft-taking inventory actions. */
    public static boolean isSafeCraftTakeAction(String actionName, boolean shiftClick) {
        if (shiftClick || actionName == null) {
            return false;
        }
        return switch (actionName) {
            case "PICKUP_ALL", "PICKUP_HALF", "PICKUP_ONE", "PICKUP_SOME",
                 "DROP_ONE_SLOT", "DROP_ALL_SLOT", "HOTBAR_SWAP", "HOTBAR_MOVE_AND_READD" -> true;
            default -> false;
        };
    }

    /** Pure helper for D14-03: verifies the cursor can accept the crafted result item. */
    public static boolean isCursorCompatibleForCraft(boolean cursorEmpty, boolean cursorMatchesResult,
                                                     int cursorAmount, int resultAmount, int maxStack) {
        if (cursorEmpty) {
            return true;
        }
        return cursorMatchesResult && cursorAmount + resultAmount <= maxStack;
    }

    /** Pure helper for D14-04: writes back to matrix only when the exact same top view is still open and slot is empty. */
    public static boolean shouldWriteBackToMatrix(boolean sameOpenTopInventory, boolean slotEmpty) {
        return sameOpenTopInventory && slotEmpty;
    }

    /**
     * D14-03: Blocks shift-click on {@code relight_torch_matchbox} at HIGH priority so the
     * container-item return handler at MONITOR never mutates events or duplicates matchboxes.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMatchboxShiftClickGuard(org.bukkit.event.inventory.CraftItemEvent event) {
        if (!(event.getRecipe() instanceof org.bukkit.Keyed keyed)) {
            return;
        }
        if (!"relight_torch_matchbox".equals(keyed.getKey().getKey())) {
            return;
        }
        if (event.isShiftClick()) {
            event.setCancelled(true);
        }
    }

    /**
     * D14-03 / D14-04: Transaction-safe {@code ItemMatchbox#getContainerItem} handler at MONITOR.
     * Never modifies the event. Verifies:
     * <ul>
     *   <li>Craft was not cancelled by any plugin ({@code ignoreCancelled = true}).</li>
     *   <li>Action is a safe single-craft take action and cursor can accept the result.</li>
     *   <li>One tick later, verifies the {@code unlit_torch} was actually consumed before returning.</li>
     *   <li>Writes back to matrix ONLY if the player is online and still has the exact same
     *       {@link org.bukkit.inventory.CraftingInventory} instance open; otherwise adds to player
     *       inventory or drops safely without touching any unrelated inventory.</li>
     * </ul>
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMatchboxCraft(org.bukkit.event.inventory.CraftItemEvent event) {
        org.bukkit.inventory.Recipe recipe = event.getRecipe();
        if (!(recipe instanceof org.bukkit.Keyed keyed)) {
            return;
        }
        if (!"relight_torch_matchbox".equals(keyed.getKey().getKey())) {
            return;
        }
        if (!isSafeCraftTakeAction(event.getAction().name(), event.isShiftClick())) {
            return;
        }
        ItemStack cursor = event.getCursor();
        ItemStack result = event.getCurrentItem();
        boolean cursorEmpty = cursor == null || cursor.getType().isAir();
        boolean cursorMatches = !cursorEmpty && result != null && cursor.isSimilar(result);
        int resultAmt = result != null ? result.getAmount() : 1;
        int maxStack = result != null ? result.getMaxStackSize() : 64;
        if (!isCursorCompatibleForCraft(cursorEmpty, cursorMatches,
                cursorEmpty ? 0 : cursor.getAmount(), resultAmt, maxStack)) {
            return;
        }
        org.bukkit.inventory.CraftingInventory inv = event.getInventory();
        ItemStack[] matrix = inv.getMatrix();
        int boxSlot = -1;
        int torchSlot = -1;
        int torchCountBefore = 0;
        ItemStack boxSnapshot = null;
        dev.rlcraft.extreme.item.CustomItem boxDef = null;
        for (int i = 0; i < matrix.length; i++) {
            ItemStack item = matrix[i];
            if (item == null || item.getType().isAir()) {
                continue;
            }
            var def = plugin.items().resolve(item).orElse(null);
            if (def == null) {
                continue;
            }
            if ("matchbox".equals(def.id()) && boxSlot < 0) {
                boxSlot = i;
                boxSnapshot = item.clone();
                boxDef = def;
            } else if ("unlit_torch".equals(def.id()) && torchSlot < 0) {
                torchSlot = i;
                torchCountBefore = item.getAmount();
            }
        }
        if (boxSlot < 0 || torchSlot < 0 || boxSnapshot == null || boxDef == null) {
            return;
        }
        int remainingUses = computeRemainingMatchboxUses(
                dev.rlcraft.extreme.item.ItemFactory.getUses(boxSnapshot, boxDef));
        if (remainingUses <= 0) {
            return; // Final use consumed cleanly.
        }
        final int targetMatrixSlot = boxSlot;
        final int targetTorchSlot = torchSlot;
        final int expectedTorchBefore = torchCountBefore;
        final ItemStack returned = boxSnapshot;
        final dev.rlcraft.extreme.item.CustomItem defFinal = boxDef;
        dev.rlcraft.extreme.item.ItemFactory.setUses(plugin, returned, defFinal, remainingUses);
        org.bukkit.entity.HumanEntity crafter = event.getWhoClicked();
        later(1L, () -> {
            if (crafter instanceof org.bukkit.entity.Player p && !p.isOnline()) {
                return;
            }
            if (!crafter.isValid()) {
                return;
            }
            boolean sameTop = crafter.getOpenInventory().getTopInventory() == inv;
            if (sameTop) {
                ItemStack[] current = inv.getMatrix();
                // Verify the unlit torch was actually consumed so a failed craft never duplicates a matchbox.
                int torchAfter = (targetTorchSlot < current.length && current[targetTorchSlot] != null
                        && !current[targetTorchSlot].getType().isAir())
                        ? current[targetTorchSlot].getAmount() : 0;
                if (torchAfter >= expectedTorchBefore) {
                    return;
                }
                boolean slotEmpty = targetMatrixSlot < current.length
                        && (current[targetMatrixSlot] == null || current[targetMatrixSlot].getType().isAir());
                if (shouldWriteBackToMatrix(true, slotEmpty)) {
                    current[targetMatrixSlot] = returned;
                    inv.setMatrix(current);
                    return;
                }
            }
            // Closed or switched inventory: never touch an unrelated top inventory.
            var overflow = crafter.getInventory().addItem(returned);
            overflow.values().forEach(left -> crafter.getWorld().dropItemNaturally(crafter.getLocation(), left));
        });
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
