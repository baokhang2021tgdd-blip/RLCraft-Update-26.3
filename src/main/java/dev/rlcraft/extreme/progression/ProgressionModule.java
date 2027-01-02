package dev.rlcraft.extreme.progression;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.AbstractModule;
import dev.rlcraft.extreme.core.message.MessageService;
import dev.rlcraft.extreme.data.PlayerProfile;
import dev.rlcraft.extreme.item.CustomItem;
import dev.rlcraft.extreme.item.ItemFactory;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * RPG progression module (Combat, Mining, Gathering, Defense, Magic) with anti-farm tracking
 * and level gating for both custom and vanilla equipment.
 */
public final class ProgressionModule extends AbstractModule implements ProgressionService, Listener {

    private LevelCurve curve = new LevelCurve(100.0, 1.35, ReskillableMath.DEFAULT_LEVEL_CAP);
    private boolean actionXpEnabled = false; // Reskillable v2.9.3 uses vanilla XP level purchasing, not action XP
    private int baseLevelCost = ReskillableMath.DEFAULT_BASE_LEVEL_COST;
    private int levelCap = ReskillableMath.DEFAULT_LEVEL_CAP;
    private int skillPointInterval = ReskillableMath.DEFAULT_SKILL_POINT_INTERVAL;
    private final Map<Integer, Integer> levelStaggering = new java.util.HashMap<>(ReskillableMath.DEFAULT_LEVEL_STAGGERING);
    private final Map<java.util.UUID, Object> purchaseLocks = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<Material, Map<SkillType, Integer>> vanillaReqs = new EnumMap<>(Material.class);

    public ProgressionModule(RLCraftPlugin plugin) {
        super(plugin, "progression", "Cấp độ & Trang bị RPG");
    }

    @Override
    protected void onEnable() {
        loadConfig();
        provide(ProgressionService.class, this);
        listen(this);
    }

    @Override
    protected void onReload() {
        loadConfig();
    }

    @Override
    protected void onDisable() {
        purchaseLocks.clear();
    }

    private void loadConfig() {
        ConfigurationSection cfg = section();
        actionXpEnabled = cfg.getBoolean("action-xp-enabled", false);
        baseLevelCost = Math.max(0, cfg.getInt("reskillable.base-level-cost", ReskillableMath.DEFAULT_BASE_LEVEL_COST));
        levelCap = Math.max(1, cfg.getInt("reskillable.level-cap", ReskillableMath.DEFAULT_LEVEL_CAP));
        skillPointInterval = Math.max(1, cfg.getInt("reskillable.skill-point-interval", ReskillableMath.DEFAULT_SKILL_POINT_INTERVAL));
        levelStaggering.clear();
        ConfigurationSection stag = cfg.getConfigurationSection("reskillable.level-staggering");
        if (stag != null) {
            for (String k : stag.getKeys(false)) {
                try {
                    levelStaggering.put(Integer.parseInt(k.trim()), stag.getInt(k));
                } catch (NumberFormatException ignored) {
                }
            }
        } else {
            levelStaggering.putAll(ReskillableMath.DEFAULT_LEVEL_STAGGERING);
        }
        curve = new LevelCurve(
                cfg.getDouble("curve.base-xp", 100.0),
                cfg.getDouble("curve.exponent", 1.35),
                levelCap
        );
        vanillaReqs.clear();
        ConfigurationSection gate = cfg.getConfigurationSection("vanilla-requirements");
        if (gate != null) {
            for (String matName : gate.getKeys(false)) {
                Material mat = Material.matchMaterial(matName.toUpperCase(Locale.ROOT));
                ConfigurationSection reqs = gate.getConfigurationSection(matName);
                if (mat == null || reqs == null) {
                    continue;
                }
                Map<SkillType, Integer> map = new EnumMap<>(SkillType.class);
                for (String skillName : reqs.getKeys(false)) {
                    SkillType st = SkillType.parse(skillName);
                    if (st != null && reqs.getInt(skillName) > 0) {
                        map.put(st, reqs.getInt(skillName));
                    }
                }
                if (!map.isEmpty()) {
                    vanillaReqs.put(mat, map);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!plugin.worlds().allowed(event.getBlock().getWorld())) {
            return;
        }
        Material type = event.getBlock().getType();
        if (isOre(type) || isLog(type)) {
            PlacedBlockTracker.markPlaced(event.getBlock());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (!plugin.worlds().allowed(player.getWorld()) || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        // Equipment gate on tool
        ItemStack tool = player.getInventory().getItemInMainHand();
        String missing = checkRequirements(player, tool);
        if (missing != null) {
            event.setCancelled(true);
            notifyLocked(player, missing);
            return;
        }

        if (!actionXpEnabled) {
            return;
        }
        Block block = event.getBlock();
        Material type = block.getType();
        boolean placed = (isOre(type) || isLog(type)) && PlacedBlockTracker.consumeIfPlaced(block);
        if (placed) {
            return;
        }
        if (isOre(type)) {
            double xp = type.name().contains("DIAMOND") || type.name().contains("ANCIENT") ? 28.0
                    : type.name().contains("GOLD") || type.name().contains("EMERALD") ? 18.0
                    : type.name().contains("IRON") || type.name().contains("REDSTONE") || type.name().contains("LAPIS") ? 12.0 : 8.0;
            addXp(player, SkillType.MINING, xp);
        } else if (isLog(type)) {
            addXp(player, SkillType.GATHERING, 6.0);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        if (!actionXpEnabled) {
            return;
        }
        LivingEntity entity = event.getEntity();
        Player killer = entity.getKiller();
        if (killer == null || !plugin.worlds().allowed(killer.getWorld())) {
            return;
        }
        if (entity.fromMobSpawner() && section().getBoolean("ignore-spawner-xp", true)) {
            return;
        }
        double xp = entity instanceof Monster ? 18.0 : 5.0;
        addXp(killer, SkillType.ATTACK, xp);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        // Gate attacker's weapon
        if (event.getDamager() instanceof Player attacker && plugin.worlds().allowed(attacker.getWorld())
                && attacker.getGameMode() != GameMode.CREATIVE) {
            String missing = checkRequirements(attacker, attacker.getInventory().getItemInMainHand());
            if (missing != null) {
                event.setCancelled(true);
                notifyLocked(attacker, missing);
                return;
            }
        }
        // Grant Defense XP when taking real damage (only when legacy action-XP mode is enabled)
        if (actionXpEnabled && event.getEntity() instanceof Player defender && plugin.worlds().allowed(defender.getWorld())
                && defender.getGameMode() != GameMode.CREATIVE && event.getFinalDamage() >= 1.0) {
            addXp(defender, SkillType.DEFENSE, Math.min(15.0, event.getFinalDamage() * 1.5));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (!actionXpEnabled) {
            return;
        }
        if (event.getState() == PlayerFishEvent.State.CAUGHT_FISH && plugin.worlds().allowed(event.getPlayer().getWorld())) {
            addXp(event.getPlayer(), SkillType.GATHERING, 14.0);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent event) {
        if (!actionXpEnabled) {
            return;
        }
        if (plugin.worlds().allowed(event.getEnchanter().getWorld())) {
            addXp(event.getEnchanter(), SkillType.MAGIC, 15.0 + event.getExpLevelCost() * 2.0);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onArmorChange(PlayerArmorChangeEvent event) {
        Player player = event.getPlayer();
        if (!plugin.worlds().allowed(player.getWorld()) || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        ItemStack newItem = event.getNewItem();
        if (newItem == null || newItem.getType().isAir()) {
            return;
        }
        String missing = checkRequirements(player, newItem);
        if (missing == null) {
            return;
        }
        EquipmentSlot slot = event.getSlot();
        // Unequip next tick so inventory state is settled
        later(1L, () -> {
            if (!player.isOnline()) {
                return;
            }
            ItemStack worn = player.getInventory().getItem(slot);
            if (worn == null || worn.getType().isAir()) {
                return;
            }
            if (checkRequirements(player, worn) == null) {
                return;
            }
            player.getInventory().setItem(slot, null);
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(worn);
            overflow.values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
            notifyLocked(player, missing);
        });
    }

    private void notifyLocked(Player player, String missing) {
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
        plugin.messages().sendThrottled(player, "progression.equipment-locked", 2_000L,
                MessageService.ph("requirements", missing));
    }

    private static boolean isOre(Material m) {
        String n = m.name();
        return n.endsWith("_ORE") || m == Material.ANCIENT_DEBRIS;
    }

    private static boolean isLog(Material m) {
        String n = m.name();
        return n.endsWith("_LOG") || n.endsWith("_STEM");
    }

    @Override
    public int getLevel(Player player, SkillType skill) {
        PlayerProfile p = plugin.data().get(player.getUniqueId());
        return p == null ? 1 : curve.levelForXp(p.xp(skill.name()));
    }

    @Override
    public double getXp(Player player, SkillType skill) {
        PlayerProfile p = plugin.data().get(player.getUniqueId());
        return p == null ? 0.0 : p.xp(skill.name());
    }

    @Override
    public double getProgress(Player player, SkillType skill) {
        PlayerProfile p = plugin.data().get(player.getUniqueId());
        return p == null ? 0.0 : curve.progress(p.xp(skill.name()));
    }

    @Override
    public void addXp(Player player, SkillType skill, double amount) {
        if (player == null || skill == null || amount <= 0) {
            return;
        }
        PlayerProfile p = plugin.data().getOrCreate(player);
        double beforeXp = p.xp(skill.name());
        int beforeLevel = curve.levelForXp(beforeXp);
        p.addXp(skill.name(), amount);
        int afterLevel = curve.levelForXp(beforeXp + amount);
        if (afterLevel > beforeLevel) {
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.85f, 1.2f);
            plugin.messages().send(player, "progression.level-up",
                    MessageService.ph("skill", skill.displayName()),
                    MessageService.ph("icon", skill.icon()),
                    MessageService.ph("level", afterLevel));
        }
    }

    @Override
    public String checkRequirements(Player player, ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return null;
        }
        CustomItem custom = plugin.items().resolve(item).orElse(null);
        StringBuilder missing = new StringBuilder();
        if (custom != null && !custom.requirements().isEmpty()) {
            for (Map.Entry<String, Integer> e : custom.requirements().entrySet()) {
                SkillType st = SkillType.parse(e.getKey());
                if (st != null && getLevel(player, st) < e.getValue()) {
                    appendMissing(missing, st.name(), e.getValue());
                }
            }
        } else {
            Map<SkillType, Integer> reqs = vanillaReqs.get(item.getType());
            if (reqs != null) {
                for (Map.Entry<SkillType, Integer> e : reqs.entrySet()) {
                    if (getLevel(player, e.getKey()) < e.getValue()) {
                        appendMissing(missing, e.getKey().name(), e.getValue());
                    }
                }
            }
        }
        return missing.isEmpty() ? null : missing.toString();
    }

    private static void appendMissing(StringBuilder sb, String skillId, int req) {
        if (!sb.isEmpty()) {
            sb.append(", ");
        }
        sb.append(ItemFactory.skillLabel(skillId)).append(" ").append(req);
    }

    @Override
    public Map<SkillType, Integer> getVanillaRequirements(ItemStack item) {
        if (item == null) {
            return Collections.emptyMap();
        }
        return vanillaReqs.getOrDefault(item.getType(), Collections.emptyMap());
    }

    @Override
    public int getLevelUpCost(Player player, SkillType skill) {
        if (player == null || skill == null) {
            return ReskillableMath.levelUpCost(1, baseLevelCost, levelStaggering);
        }
        return ReskillableMath.levelUpCost(getLevel(player, skill), baseLevelCost, levelStaggering);
    }

    @Override
    public int getSkillRank(Player player, SkillType skill) {
        if (player == null || skill == null) {
            return 0;
        }
        return ReskillableMath.rank(getLevel(player, skill), levelCap);
    }

    @Override
    public ReskillableMath.PurchaseResult purchaseLevelUp(Player player, SkillType skill) {
        if (player == null || skill == null) {
            return ReskillableMath.PurchaseResult.INVALID_SKILL;
        }
        Object lock = purchaseLocks.computeIfAbsent(player.getUniqueId(), k -> new Object());
        synchronized (lock) {
            PlayerProfile p = plugin.data().getOrCreate(player);
            int currentLevel = curve.levelForXp(p.xp(skill.name()));
            int cost = ReskillableMath.levelUpCost(currentLevel, baseLevelCost, levelStaggering);
            boolean creative = player.getGameMode() == GameMode.CREATIVE;
            ReskillableMath.PurchaseResult result = ReskillableMath.evaluatePurchase(
                    true, currentLevel, levelCap, player.getLevel(), cost, creative);
            if (result != ReskillableMath.PurchaseResult.SUCCESS) {
                return result;
            }
            if (!creative) {
                int currentTotalXp = ReskillableMath.currentPlayerXp(
                        player.getLevel(), player.getExp(), player.getExpToLevel());
                int newTotalXp = ReskillableMath.drainXpForPurchase(
                        currentTotalXp, player.getLevel(), cost);
                if (newTotalXp < 0) {
                    return ReskillableMath.PurchaseResult.INSUFFICIENT_XP;
                }
                player.setExp(0.0f);
                player.setLevel(0);
                player.setTotalExperience(0);
                if (newTotalXp > 0) {
                    player.giveExp(newTotalXp);
                }
            }
            int nextLevel = currentLevel + 1;
            double delta = Math.max(0.0, curve.xpForLevel(nextLevel) - p.xp(skill.name()));
            if (delta > 0.0) {
                p.addXp(skill.name(), delta);
            }
            int ptsGained = ReskillableMath.skillPointsGained(currentLevel, nextLevel, skillPointInterval);
            if (ptsGained > 0) {
                p.addSkillPoints(skill.name(), ptsGained);
            }
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.85f, 1.2f);
            plugin.messages().send(player, "progression.level-up",
                    MessageService.ph("skill", skill.displayName()),
                    MessageService.ph("icon", skill.icon()),
                    MessageService.ph("level", nextLevel));
            return ReskillableMath.PurchaseResult.SUCCESS;
        }
    }

    @Override
    public int getSkillPoints(Player player, SkillType skill) {
        if (player == null || skill == null) {
            return 0;
        }
        PlayerProfile p = plugin.data().get(player.getUniqueId());
        return p == null ? 0 : p.skillPoints(skill.name());
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        purchaseLocks.remove(event.getPlayer().getUniqueId());
    }

    @Override
    public LevelCurve curve() {
        return curve;
    }
}
