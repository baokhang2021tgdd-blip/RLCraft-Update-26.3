package dev.rlcraft.extreme.survival.thirst;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.AbstractModule;
import dev.rlcraft.extreme.core.message.MessageService;
import dev.rlcraft.extreme.core.player.PlayerTicker;
import dev.rlcraft.extreme.core.util.EffectUtil;
import dev.rlcraft.extreme.core.util.Keys;
import dev.rlcraft.extreme.data.PlayerProfile;
import dev.rlcraft.extreme.item.CustomItem;
import dev.rlcraft.extreme.item.ItemFactory;
import dev.rlcraft.extreme.survival.condition.BodyCondition;
import dev.rlcraft.extreme.survival.condition.ConditionService;
import dev.rlcraft.extreme.survival.temperature.TemperatureService;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Thirst system (0..20): drains with time, sprinting and high temperature.
 * Vanilla water bottles and hand-drinking count as unpurified water with risk of Infection/Poisoning;
 * smelting a water bottle yields a purified water bottle. Supports custom canteen/filter items.
 */
public final class ThirstModule extends AbstractModule implements ThirstService, Listener {

    private static final String PURIFIED_ITEM_ID = "purified_water";
    private org.bukkit.NamespacedKey purifyRecipeKey;
    private double baseDrain = 0.22;
    private double sprintDrain = 0.25;
    private double heatDrain = 0.30;
    private double rawInfectionChance = 0.20;
    private double rawPoisonChance = 0.12;

    public ThirstModule(RLCraftPlugin plugin) {
        super(plugin, "thirst", "Khát nước & Lọc nước");
    }

    @Override
    protected void onEnable() {
        loadConfig();
        provide(ThirstService.class, this);
        listen(this);
        registerPurifyRecipe();
        ticker(new PlayerTicker() {
            @Override
            public String id() {
                return "thirst";
            }

            @Override
            public int intervalSeconds() {
                return Math.max(1, section().getInt("interval-seconds", 5));
            }

            @Override
            public void tick(Player player, PlayerProfile profile) {
                tickPlayer(player, profile);
            }
        });
    }

    @Override
    protected void onReload() {
        loadConfig();
    }

    @Override
    protected void onDisable() {
        if (purifyRecipeKey != null) {
            Bukkit.removeRecipe(purifyRecipeKey);
            purifyRecipeKey = null;
        }
    }

    private void loadConfig() {
        var cfg = section();
        baseDrain = cfg.getDouble("drain.base-per-cycle", 0.22);
        sprintDrain = cfg.getDouble("drain.sprint-bonus", 0.25);
        heatDrain = cfg.getDouble("drain.heat-bonus", 0.30);
        rawInfectionChance = cfg.getDouble("raw-water.infection-chance", 0.20);
        rawPoisonChance = cfg.getDouble("raw-water.poison-chance", 0.12);
    }

    private void registerPurifyRecipe() {
        ItemStack result = plugin.items().create(PURIFIED_ITEM_ID, 1);
        if (result == null) {
            return;
        }
        purifyRecipeKey = Keys.key("purify_water");
        Bukkit.removeRecipe(purifyRecipeKey);
        FurnaceRecipe recipe = new FurnaceRecipe(purifyRecipeKey, result, Material.POTION, 0.2f, 100);
        Bukkit.addRecipe(recipe);
    }

    private void tickPlayer(Player player, PlayerProfile profile) {
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR || player.isDead()) {
            return;
        }
        double drain = baseDrain;
        if (player.isSprinting()) {
            drain += sprintDrain;
        }
        double temp = plugin.services().get(TemperatureService.class)
                .map(t -> t.getTemperature(player))
                .orElse(profile.temperature());
        if (temp >= 70.0) {
            drain += heatDrain;
        }
        double next = Math.max(0.0, profile.thirst() - drain);
        profile.setThirst(next);

        if (next <= 6.0) {
            EffectUtil.applySafe(player, PotionEffectType.SLOWNESS, 140, next <= 2.0 ? 1 : 0);
            plugin.messages().sendThrottled(player, "survival.thirst-low", 25_000L);
        }
        if (next <= 3.0) {
            EffectUtil.applySafe(player, PotionEffectType.WEAKNESS, 140, 0);
        }
        if (next <= 0.1) {
            double dmg = section().getDouble("dehydration-damage", 1.0);
            if (dmg > 0) {
                player.damage(dmg, DamageSource.builder(DamageType.DRY_OUT).build());
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrink(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        if (!plugin.worlds().allowed(player.getWorld())) {
            return;
        }
        ItemStack item = event.getItem();
        CustomItem custom = plugin.items().resolve(item).orElse(null);
        if (custom != null && custom.id().equals(PURIFIED_ITEM_ID)) {
            restore(player, 8.0);
            plugin.services().get(TemperatureService.class).ifPresent(t -> t.applyTempBuff(player, -4.0, 20));
            return;
        }
        if (item.getType() == Material.POTION && item.getItemMeta() instanceof PotionMeta meta) {
            PotionType type = meta.getBasePotionType();
            if (type == PotionType.WATER) {
                String quality = meta.getPersistentDataContainer().get(Keys.WATER_QUALITY, PersistentDataType.STRING);
                restore(player, 5.0);
                if (!"PURIFIED".equalsIgnoreCase(quality)) {
                    applyRawWaterRisk(player);
                }
            }
        } else if (item.getType() == Material.MILK_BUCKET || item.getType() == Material.HONEY_BOTTLE) {
            restore(player, 3.0);
        } else if (item.getType() == Material.MELON_SLICE || item.getType() == Material.SWEET_BERRIES) {
            restore(player, 1.5);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onInteractWater(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.RIGHT_CLICK_AIR) {
            return;
        }
        Player player = event.getPlayer();
        if (!plugin.worlds().allowed(player.getWorld())) {
            return;
        }
        ItemStack held = event.getItem();
        // Refill reusable canteen when clicking water
        if (held != null && !held.getType().isAir()) {
            CustomItem custom = plugin.items().resolve(held).orElse(null);
            if (custom != null && custom.id().equals("canteen")) {
                Block target = player.getTargetBlockExact(4);
                if (target != null && target.getType() == Material.WATER) {
                    ItemFactory.setUses(plugin, held, custom, custom.maxUses());
                    player.playSound(player.getLocation(), Sound.ITEM_BOTTLE_FILL, 0.8f, 1.1f);
                    plugin.messages().sendThrottled(player, "survival.canteen-refilled", 2_000L);
                    event.setCancelled(true);
                }
                return;
            }
            return;
        }
        // Empty-hand sip from water block while sneaking
        if (!player.isSneaking()) {
            return;
        }
        Block target = player.getTargetBlockExact(4);
        if (target == null || target.getType() != Material.WATER) {
            return;
        }
        PlayerProfile profile = plugin.data().getOrCreate(player);
        if (profile.thirst() >= 19.5) {
            return;
        }
        restore(player, 3.0);
        player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_DRINK, 0.7f, 1.0f);
        applyRawWaterRisk(player);
    }

    private void applyRawWaterRisk(Player player) {
        ConditionService conds = plugin.services().get(ConditionService.class).orElse(null);
        if (conds == null) {
            return;
        }
        plugin.messages().sendThrottled(player, "survival.raw-water-warning", 8_000L);
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        if (rng.nextDouble() < section().getDouble("raw-water.parasites-chance", 0.35)) {
            conds.inflict(player, BodyCondition.PARASITES, 1, 75, "survival.cause-water");
        }
        if (rng.nextDouble() < rawInfectionChance) {
            conds.inflict(player, BodyCondition.INFECTION, 1, 60, "survival.cause-water");
        }
        if (rng.nextDouble() < rawPoisonChance) {
            conds.inflict(player, BodyCondition.POISONING, 1, 20, "survival.cause-water");
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onCampfirePurify(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null || (block.getType() != Material.CAMPFIRE && block.getType() != Material.SOUL_CAMPFIRE)) {
            return;
        }
        ItemStack held = event.getItem();
        if (held == null || held.getType() != Material.POTION || !(held.getItemMeta() instanceof PotionMeta meta)) {
            return;
        }
        if (meta.getBasePotionType() != PotionType.WATER || plugin.items().resolve(held).isPresent()) {
            return;
        }
        if (block.getBlockData() instanceof org.bukkit.block.data.Lightable lightable && !lightable.isLit()) {
            return;
        }
        ItemStack purified = plugin.items().create(PURIFIED_ITEM_ID, 1);
        if (purified == null) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (player.getGameMode() != GameMode.CREATIVE) {
            held.setAmount(held.getAmount() - 1);
        }
        var leftover = player.getInventory().addItem(purified);
        leftover.values().forEach(it -> player.getWorld().dropItemNaturally(player.getLocation(), it));
        player.playSound(block.getLocation(), Sound.BLOCK_FIRE_EXTINGUISH, 0.5f, 1.4f);
        player.sendMessage(plugin.messages().parse("<aqua>💧 Đã đun sôi và lọc sạch bình nước trên lửa trại."));
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        PlayerProfile profile = plugin.data().get(event.getPlayer().getUniqueId());
        if (profile != null) {
            profile.setThirst(20.0);
        }
    }

    @Override
    public double getThirst(Player player) {
        PlayerProfile p = plugin.data().get(player.getUniqueId());
        return p != null ? p.thirst() : 20.0;
    }

    @Override
    public void restore(Player player, double amount) {
        if (amount <= 0) {
            return;
        }
        PlayerProfile p = plugin.data().getOrCreate(player);
        p.setThirst(p.thirst() + amount);
    }

    @Override
    public void drain(Player player, double amount) {
        if (amount <= 0) {
            return;
        }
        PlayerProfile p = plugin.data().getOrCreate(player);
        p.setThirst(p.thirst() - amount);
    }

    @Override
    public String colorTag(double thirst) {
        if (thirst <= 4.0) return "<red>";
        if (thirst <= 8.0) return "<gold>";
        if (thirst <= 13.0) return "<yellow>";
        return "<aqua>";
    }
}
