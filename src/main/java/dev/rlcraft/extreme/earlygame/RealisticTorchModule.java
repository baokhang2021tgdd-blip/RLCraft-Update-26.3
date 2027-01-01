package dev.rlcraft.extreme.earlygame;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.AbstractModule;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight Realistic Torches implementation:
 * Tracks ONLY player-placed torches in memory (zero world scans), extinguishing them with smoke
 * after their burn duration and dropping {@code unlit_torch} so players can relight them.
 */
public final class RealisticTorchModule extends AbstractModule implements Listener {

    private record TorchPos(UUID worldId, int x, int y, int z) {
        static TorchPos of(Block b) {
            return new TorchPos(b.getWorld().getUID(), b.getX(), b.getY(), b.getZ());
        }
    }

    private final Map<TorchPos, Long> burnOutAt = new ConcurrentHashMap<>();
    private long burnDurationMs = 3600_000L; // 60 minutes default like Realistic Torches
    private int maxTracked = 4000;

    public RealisticTorchModule(RLCraftPlugin plugin) {
        super(plugin, "realistic_torches", "Đuốc cháy hết hạn (Realistic Torches)");
    }

    @Override
    protected void onEnable() {
        loadConfig();
        listen(this);
        repeat(200L, 200L, this::tickTorches);
    }

    @Override
    protected void onReload() {
        loadConfig();
    }

    @Override
    protected void onDisable() {
        burnOutAt.clear();
    }

    private void loadConfig() {
        burnDurationMs = Math.max(30L, section().getLong("burn-seconds", 3600L)) * 1000L;
        maxTracked = Math.max(100, section().getInt("max-tracked", 4000));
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
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        burnOutAt.remove(TorchPos.of(event.getBlock()));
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
                continue; // Wait until chunk is loaded; never force-load chunks.
            }
            it.remove();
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

    private static boolean isLitTorch(Material type) {
        return type == Material.TORCH || type == Material.WALL_TORCH;
    }

    @Override
    public List<String> debugInfo() {
        return List.of("trackedTorches=" + burnOutAt.size(), "burnSeconds=" + (burnDurationMs / 1000L));
    }
}
