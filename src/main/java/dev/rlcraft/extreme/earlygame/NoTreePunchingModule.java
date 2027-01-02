package dev.rlcraft.extreme.earlygame;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.AbstractModule;
import dev.rlcraft.extreme.item.CustomItem;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * RLCraft No Tree Punching early-game mechanics calibrated to v2.9.3 {@code notreepunching.cfg}:
 * - Blocks punching logs/wood without an axe or flint hatchet.
 * - Right-clicking hard stone with Flint knaps it into Flint Shards (chance {@code 0.6}).
 * - Breaking grass/tall grass drops Plant Fiber (chance {@code 0.5}) ONLY when using a knife.
 * - Breaking leaves drops a Stick (chance {@code 0.3}) without duplicating vanilla stick drops.
 */
public final class NoTreePunchingModule extends AbstractModule implements Listener {

    private static final Set<Material> KNAP_STONES = EnumSet.of(
            Material.STONE, Material.COBBLESTONE, Material.ANDESITE,
            Material.DIORITE, Material.GRANITE, Material.DEEPSLATE, Material.COBBLED_DEEPSLATE
    );

    private static final Set<Material> FIBER_PLANTS = EnumSet.of(
            Material.SHORT_GRASS, Material.TALL_GRASS, Material.FERN, Material.LARGE_FERN
    );

    private boolean blockTreePunch = true;
    private double fiberDropChance = 0.5;   // notreepunching.cfg: tallGrassDropPlantFiberChance=0.5
    private double knapBreakChance = 0.6;   // notreepunching.cfg: flintKnappingChance=0.6
    private double leavesStickChance = 0.3; // notreepunching.cfg: leavesStickDropChance=0.3

    public NoTreePunchingModule(RLCraftPlugin plugin) {
        super(plugin, "no_tree_punching", "Cấm đấm gỗ & Chế tạo đá lửa (No Tree Punching)");
    }

    @Override
    protected void onEnable() {
        loadConfig();
        listen(this);
    }

    @Override
    protected void onReload() {
        loadConfig();
    }

    private void loadConfig() {
        var cfg = section();
        blockTreePunch = cfg.getBoolean("block-tree-punch", true);
        fiberDropChance = cfg.getDouble("fiber-drop-chance", 0.5);
        knapBreakChance = cfg.getDouble("knap-break-chance", 0.6);
        leavesStickChance = cfg.getDouble("leaves-stick-drop-chance", 0.3);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (!plugin.worlds().allowed(player.getWorld())
                || player.getGameMode() == GameMode.CREATIVE
                || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        Block block = event.getBlock();
        Material type = block.getType();
        ItemStack hand = player.getInventory().getItemInMainHand();

        if (blockTreePunch && Tag.LOGS.isTagged(type) && !isValidWoodTool(hand)) {
            event.setCancelled(true);
            player.playSound(block.getLocation(), Sound.BLOCK_WOOD_HIT, 0.7f, 0.7f);
            plugin.messages().sendThrottled(player, "earlygame.need-axe", 4_000L);
            return;
        }

        // C07: notreepunching.cfg — tall grass drops plant fiber ONLY when broken with a knife.
        if (FIBER_PLANTS.contains(type) && isKnife(hand)
                && ThreadLocalRandom.current().nextDouble() < fiberDropChance) {
            ItemStack fiber = plugin.items().create("plant_fiber", 1);
            if (fiber != null) {
                block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.3, 0.5), fiber);
            }
        }
    }

    /**
     * C08: notreepunching.cfg {@code leavesStickDropChance=0.3}.
     * Uses {@link BlockDropItemEvent} so unrelated vanilla drops (saplings, apples) are preserved
     * and we do NOT duplicate a stick if vanilla already dropped one.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onLeafDrop(BlockDropItemEvent event) {
        Player player = event.getPlayer();
        if (!plugin.worlds().allowed(player.getWorld())
                || player.getGameMode() == GameMode.CREATIVE
                || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (!Tag.LEAVES.isTagged(event.getBlockState().getType())) {
            return;
        }
        boolean alreadyHasStick = event.getItems().stream()
                .anyMatch(item -> item.getItemStack().getType() == Material.STICK);
        if (shouldAddLeafStick(alreadyHasStick, ThreadLocalRandom.current().nextDouble(), leavesStickChance)) {
            org.bukkit.entity.Item stick = event.getBlock().getWorld().dropItemNaturally(
                    event.getBlock().getLocation().add(0.5, 0.5, 0.5),
                    new ItemStack(Material.STICK, 1));
            event.getItems().add(stick);
        }
    }

    /**
     * Pure helper for A14-09: adds a stick only when no stick is already in the drop list and roll passes.
     */
    public static boolean shouldAddLeafStick(boolean alreadyHasStick, double roll, double chance) {
        return !alreadyHasStick && roll < chance;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onKnapFlint(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        if (!plugin.worlds().allowed(player.getWorld()) || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        Block clicked = event.getClickedBlock();
        ItemStack held = event.getItem();
        if (clicked == null || held == null || held.getType() != Material.FLINT) {
            return;
        }
        if (plugin.items().resolve(held).isPresent() || !KNAP_STONES.contains(clicked.getType())) {
            return;
        }
        event.setCancelled(true);
        player.playSound(clicked.getLocation(), Sound.BLOCK_STONE_BREAK, 0.7f, 1.35f);
        if (ThreadLocalRandom.current().nextDouble() < knapBreakChance) {
            held.setAmount(held.getAmount() - 1);
            int amount = ThreadLocalRandom.current().nextBoolean() ? 2 : 1;
            ItemStack shard = plugin.items().create("flint_shard", amount);
            if (shard != null) {
                clicked.getWorld().dropItemNaturally(clicked.getLocation().add(0.5, 0.9, 0.5), shard);
            }
            player.sendMessage(plugin.messages().parse("<gray>Đá lửa vỡ ra <white>" + amount + " Mảnh Đá Lửa</white>."));
        }
    }

    /**
     * Pure helper for A14-05: identifies verified knife items strictly by custom item ID.
     * Excludes unrelated DAGGER-category weapons such as {@code shadow_dagger}.
     */
    public static boolean isKnifeItemId(String customItemId) {
        return "flint_knife".equals(customItemId);
    }

    public boolean isKnife(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return false;
        }
        CustomItem def = plugin.items().resolve(stack).orElse(null);
        if (def == null) {
            return false;
        }
        return isKnifeItemId(def.id());
    }

    private boolean isValidWoodTool(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return false;
        }
        if (Tag.ITEMS_AXES.isTagged(stack.getType())) {
            return true;
        }
        CustomItem def = plugin.items().resolve(stack).orElse(null);
        return def != null && ("flint_hatchet".equals(def.id()) || "miner_hammer".equals(def.id()));
    }

    @Override
    public List<String> debugInfo() {
        return List.of("blockTreePunch=" + blockTreePunch,
                "fiberChance=" + fiberDropChance,
                "knapChance=" + knapBreakChance,
                "leavesStickChance=" + leavesStickChance);
    }
}
