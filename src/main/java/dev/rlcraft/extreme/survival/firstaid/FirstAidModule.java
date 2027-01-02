package dev.rlcraft.extreme.survival.firstaid;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.AbstractModule;
import dev.rlcraft.extreme.core.util.EffectUtil;
import dev.rlcraft.extreme.core.util.Numbers;
import dev.rlcraft.extreme.data.PlayerProfile;
import dev.rlcraft.extreme.item.CustomItem;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * RLCraft First Aid 8-region body health module:
 * - Splits player health into HEAD, BODY, LEFT/RIGHT_ARM, LEFT/RIGHT_LEG, LEFT/RIGHT_FOOT.
 * - Routes damage by cause & hit height, overflows excess up the anatomical chain.
 * - Disables vanilla natural regeneration (SATIATED) so medical items / sleep matter.
 * - Applies region-specific debuffs and kills the player if HEAD or BODY drops to 0.
 * - Respects Totem of Undying revives.
 */
public final class FirstAidModule extends AbstractModule implements FirstAidService, Listener {

    /** Verified firstaid.cfg internalhealing specification. */
    public record HealingSpec(String id, long applyTimeMs, int secondsPerHeal, int totalHeals, double hpPerHeal) {
        public long intervalMs() {
            return Math.max(1L, secondsPerHeal) * 1000L;
        }
    }

    /** Verified v2.9.3 bandage: applyTime=3000ms, secondsPerHeal=4, totalHeals=6 (1 heal = 0.5 heart = 1.0 HP). */
    public static final HealingSpec BANDAGE_SPEC = new HealingSpec("bandage", 3000L, 4, 6, 1.0);
    /** Verified v2.9.3 plaster: applyTime=2000ms, secondsPerHeal=2, totalHeals=3 (1 heal = 0.5 heart = 1.0 HP). */
    public static final HealingSpec PLASTER_SPEC = new HealingSpec("plaster", 2000L, 2, 3, 1.0);

    /** Pure mutable state entry for one queued healing-over-time application. */
    public static final class ActiveHeal {
        private final HealingSpec spec;
        private int remainingHeals;
        private long nextHealAtMs;

        public ActiveHeal(HealingSpec spec, long nowMs) {
            this.spec = spec;
            this.remainingHeals = spec.totalHeals();
            this.nextHealAtMs = nowMs + spec.applyTimeMs() + spec.intervalMs();
        }

        public HealingSpec spec() {
            return spec;
        }

        public int remainingHeals() {
            return remainingHeals;
        }

        public long nextHealAtMs() {
            return nextHealAtMs;
        }

        public boolean isFinished() {
            return remainingHeals <= 0;
        }

        /** Returns true and advances schedule if a heal tick is due at {@code nowMs}. */
        public boolean pollDue(long nowMs) {
            if (remainingHeals <= 0 || nowMs < nextHealAtMs) {
                return false;
            }
            remainingHeals--;
            nextHealAtMs = nowMs + spec.intervalMs();
            return true;
        }
    }

    private final Map<BodyPart, Double> maxHp = new EnumMap<>(BodyPart.class);
    private final Set<UUID> recentResurrect = ConcurrentHashMap.newKeySet();
    private final Set<UUID> forcingDeath = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Set<PotionEffectType>> ownedEffects = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, ActiveHeal>> activeHeals = new ConcurrentHashMap<>();
    private boolean disableNaturalRegen = true;
    private double damageScale = 0.65;
    private double sleepHealPercentage = 0.50; // firstaid.cfg: externalhealing.sleepHealPercentage=0.50

    public FirstAidModule(RLCraftPlugin plugin) {
        super(plugin, "firstaid", "Sát thương 8 vùng cơ thể (First Aid)");
    }

    @Override
    protected void onEnable() {
        loadConfig();
        provide(FirstAidService.class, this);
        listen(this);
        repeat(40L, 40L, this::tickDebuffs);
        repeat(20L, 20L, this::tickHealingQueue);
    }

    @Override
    protected void onReload() {
        loadConfig();
    }

    @Override
    protected void onDisable() {
        recentResurrect.clear();
        forcingDeath.clear();
        ownedEffects.clear();
        activeHeals.clear();
    }

    private void loadConfig() {
        var cfg = section();
        disableNaturalRegen = cfg.getBoolean("disable-natural-regen", true);
        damageScale = cfg.getDouble("damage-scale", 0.65);
        sleepHealPercentage = Numbers.clamp(cfg.getDouble("sleep-heal-percentage", 0.50), 0.0, 1.0);
        for (BodyPart part : BodyPart.values()) {
            double val = cfg.getDouble("max-hp." + part.name().toLowerCase(), part.defaultMaxHp());
            maxHp.put(part, Math.max(1.0, val));
        }
    }

    @Override
    public double getMaxHp(BodyPart part) {
        return maxHp.getOrDefault(part, part.defaultMaxHp());
    }

    @Override
    public double getHp(Player player, BodyPart part) {
        PlayerProfile p = plugin.data().get(player.getUniqueId());
        double max = getMaxHp(part);
        return p == null ? max : p.bodyPartHp(part.name(), max);
    }

    @Override
    public double healPart(Player player, BodyPart part, double amount) {
        PlayerProfile p = plugin.data().get(player.getUniqueId());
        if (p == null || amount <= 0) {
            return 0.0;
        }
        double max = getMaxHp(part);
        double before = p.bodyPartHp(part.name(), max);
        double after = Numbers.clamp(before + amount, 0.0, max);
        p.setBodyPartHp(part.name(), after, max);
        syncVanillaHealth(player, p);
        return after - before;
    }

    @Override
    public double healLowest(Player player, double amount) {
        PlayerProfile p = plugin.data().get(player.getUniqueId());
        if (p == null || amount <= 0) {
            return 0.0;
        }
        BodyPart worst = null;
        double worstRatio = 2.0;
        for (BodyPart part : BodyPart.values()) {
            double max = getMaxHp(part);
            double ratio = p.bodyPartHp(part.name(), max) / max;
            if (ratio < 0.999 && ratio < worstRatio) {
                worstRatio = ratio;
                worst = part;
            }
        }
        return worst != null ? healPart(player, worst, amount) : 0.0;
    }

    @Override
    public void healAll(Player player) {
        PlayerProfile p = plugin.data().get(player.getUniqueId());
        if (p == null) {
            return;
        }
        for (BodyPart part : BodyPart.values()) {
            double max = getMaxHp(part);
            p.setBodyPartHp(part.name(), max, max);
        }
        syncVanillaHealth(player, p);
    }

    @Override
    public double getSleepHealPercentage() {
        return sleepHealPercentage;
    }

    @Override
    public void applySleepHeal(Player player) {
        PlayerProfile p = plugin.data().get(player.getUniqueId());
        if (p == null) {
            return;
        }
        for (BodyPart part : BodyPart.values()) {
            double max = getMaxHp(part);
            double heal = BodyHealthMath.sleepHealAmount(max, sleepHealPercentage);
            if (heal > 0.0) {
                double before = p.bodyPartHp(part.name(), max);
                p.setBodyPartHp(part.name(), Math.min(max, before + heal), max);
            }
        }
        syncVanillaHealth(player, p);
    }

    @Override
    public double worstHealthRatio(Player player) {
        PlayerProfile p = plugin.data().get(player.getUniqueId());
        if (p == null) {
            return 1.0;
        }
        return BodyHealthMath.worstRatio(readParts(p), maxHp);
    }

    @Override
    public void openGui(Player player) {
        player.openInventory(new FirstAidGui(plugin, this, player).getInventory());
    }

    private Map<BodyPart, Double> readParts(PlayerProfile p) {
        Map<BodyPart, Double> map = new EnumMap<>(BodyPart.class);
        for (BodyPart part : BodyPart.values()) {
            map.put(part, p.bodyPartHp(part.name(), getMaxHp(part)));
        }
        return map;
    }

    private void syncVanillaHealth(Player player, PlayerProfile p) {
        AttributeInstance attr = player.getAttribute(Attribute.MAX_HEALTH);
        double vanillaMax = attr != null ? attr.getValue() : 20.0;
        double sum = 0.0;
        double maxSum = 0.0;
        for (BodyPart part : BodyPart.values()) {
            double max = getMaxHp(part);
            sum += p.bodyPartHp(part.name(), max);
            maxSum += max;
        }
        double ratio = maxSum > 0 ? sum / maxSum : 1.0;
        double target = Numbers.clamp(vanillaMax * ratio, 1.0, vanillaMax);
        if (player.getHealth() > 0 && Math.abs(player.getHealth() - target) > 0.25) {
            player.setHealth(target);
        }
    }

    private BodyPart chooseTargetPart(Player victim, EntityDamageEvent event) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        boolean right = rng.nextBoolean();
        EntityDamageEvent.DamageCause cause = event.getCause();
        return switch (cause) {
            case FALL, FLY_INTO_WALL -> right ? BodyPart.RIGHT_FOOT : BodyPart.LEFT_FOOT;
            case DROWNING, SUFFOCATION, CRAMMING -> BodyPart.HEAD;
            case POISON, WITHER, STARVATION, MAGIC, HOT_FLOOR -> BodyPart.BODY;
            case FIRE, FIRE_TICK, LAVA -> BodyPart.values()[rng.nextInt(BodyPart.values().length)];
            default -> {
                if (event instanceof EntityDamageByEntityEvent byEntity) {
                    Entity damager = byEntity.getDamager();
                    double hitY = damager instanceof Projectile
                            ? damager.getLocation().getY()
                            : damager.getLocation().getY() + damager.getHeight() * 0.65;
                    double base = victim.getLocation().getY();
                    double norm = (hitY - base) / Math.max(0.5, victim.getHeight());
                    BodyPart p = BodyHealthMath.partForHitHeight(norm, right);
                    if (p == BodyPart.BODY && rng.nextDouble() < 0.35) {
                        yield right ? BodyPart.RIGHT_ARM : BodyPart.LEFT_ARM;
                    }
                    yield p;
                }
                yield BodyPart.BODY;
            }
        };
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (forcingDeath.contains(player.getUniqueId())) {
            return;
        }
        if (!plugin.worlds().allowed(player.getWorld())
                || player.getGameMode() == GameMode.CREATIVE
                || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        PlayerProfile p = plugin.data().get(player.getUniqueId());
        if (p == null) {
            return;
        }
        double dmg = event.getFinalDamage() * damageScale;
        if (dmg <= 0.01) {
            return;
        }
        BodyPart target = chooseTargetPart(player, event);
        BodyHealthMath.DamageResult result = BodyHealthMath.applyDamage(readParts(p), maxHp, target, dmg);
        for (Map.Entry<BodyPart, Double> e : result.remaining().entrySet()) {
            p.setBodyPartHp(e.getKey().name(), e.getValue(), getMaxHp(e.getKey()));
        }
        debug(player.getName() + " hit " + target.name() + " -" + Numbers.oneDecimal(dmg)
                + " -> fatal=" + result.fatal());

        if (result.fatal() && !recentResurrect.remove(player.getUniqueId())) {
            UUID id = player.getUniqueId();
            forcingDeath.add(id);
            try {
                player.damage(9999.0);
            } finally {
                forcingDeath.remove(id);
            }
        } else {
            // A14-02: firstaid.cfg damage-taken debuffs (head.nausea remains false).
            if (target == BodyPart.HEAD) {
                int blindTicks = BodyHealthMath.headBlindnessDurationTicks(dmg);
                if (blindTicks > 0) {
                    applyOwnedEffect(player, EffectUtil.resolve("BLINDNESS"), blindTicks, 0);
                }
            } else if (target == BodyPart.BODY) {
                int nauseaTicks = BodyHealthMath.bodyNauseaDurationTicks(dmg);
                if (nauseaTicks > 0) {
                    applyOwnedEffect(player, EffectUtil.resolve("NAUSEA"), nauseaTicks, 0);
                }
            }
            later(1L, () -> {
                if (player.isOnline() && !player.isDead()) {
                    syncVanillaHealth(player, p);
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRegen(EntityRegainHealthEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!plugin.worlds().allowed(player.getWorld())) {
            return;
        }
        if (disableNaturalRegen && event.getRegainReason() == EntityRegainHealthEvent.RegainReason.SATIATED) {
            event.setCancelled(true);
            return;
        }
        // Magic/potion/golden apple healing restores the most injured body part.
        if (event.getAmount() > 0) {
            healLowest(player, event.getAmount() * 0.6);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onResurrect(EntityResurrectEvent event) {
        if (event.getEntity() instanceof Player player) {
            recentResurrect.add(player.getUniqueId());
            later(2L, () -> {
                recentResurrect.remove(player.getUniqueId());
                if (player.isOnline()) {
                    healPart(player, BodyPart.HEAD, getMaxHp(BodyPart.HEAD) * 0.5);
                    healPart(player, BodyPart.BODY, getMaxHp(BodyPart.BODY) * 0.5);
                }
            });
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        later(2L, () -> {
            if (event.getPlayer().isOnline()) {
                healAll(event.getPlayer());
            }
        });
    }

    @EventHandler
    public void onGuiClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof FirstAidGui)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        BodyPart part = FirstAidGui.partForSlot(event.getRawSlot());
        if (part == null) {
            return;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        CustomItem def = plugin.items().resolve(hand).orElse(null);
        double healAmount = 0.0;
        if (def != null && "BANDAGE".equalsIgnoreCase(def.action())) {
            healAmount = Math.max(2.0, def.actionValue());
        } else if (hand.getType() == Material.GOLDEN_APPLE) {
            healAmount = 4.0;
        }
        if (healAmount <= 0.0) {
            player.sendMessage(plugin.messages().parse(
                    "<red>Hãy cầm <green>Băng Gạc</green> hoặc <gold>Táo Vàng</gold> trên tay chính để chữa vùng này."));
            return;
        }
        double healed = healPart(player, part, healAmount);
        if (healed <= 0.01) {
            player.sendMessage(plugin.messages().parse("<gray>" + part.displayName() + " đã đầy máu."));
            return;
        }
        if (player.getGameMode() != GameMode.CREATIVE) {
            hand.setAmount(hand.getAmount() - 1);
        }
        player.sendMessage(plugin.messages().parse("<green>✚ Đã băng bó <white>" + part.displayName()
                + "</white> (+<aqua>" + Numbers.oneDecimal(healed) + "</aqua> HP)."));
        openGui(player);
    }

    private void tickDebuffs() {
        PotionEffectType slowness = EffectUtil.resolve("SLOWNESS");
        PotionEffectType fatigue = EffectUtil.resolve("MINING_FATIGUE");
        PotionEffectType weakness = EffectUtil.resolve("WEAKNESS");
        PotionEffectType blindness = EffectUtil.resolve("BLINDNESS");

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!plugin.worlds().allowed(player.getWorld())
                    || player.getGameMode() == GameMode.CREATIVE
                    || player.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            PlayerProfile p = plugin.data().get(player.getUniqueId());
            if (p == null) {
                continue;
            }
            double headRatio = p.bodyPartHp(BodyPart.HEAD.name(), getMaxHp(BodyPart.HEAD)) / getMaxHp(BodyPart.HEAD);
            double bodyRatio = p.bodyPartHp(BodyPart.BODY.name(), getMaxHp(BodyPart.BODY)) / getMaxHp(BodyPart.BODY);
            double armRatio = Math.min(
                    p.bodyPartHp(BodyPart.LEFT_ARM.name(), getMaxHp(BodyPart.LEFT_ARM)) / getMaxHp(BodyPart.LEFT_ARM),
                    p.bodyPartHp(BodyPart.RIGHT_ARM.name(), getMaxHp(BodyPart.RIGHT_ARM)) / getMaxHp(BodyPart.RIGHT_ARM));
            double legRatio = Math.min(
                    Math.min(
                            p.bodyPartHp(BodyPart.LEFT_LEG.name(), getMaxHp(BodyPart.LEFT_LEG)) / getMaxHp(BodyPart.LEFT_LEG),
                            p.bodyPartHp(BodyPart.RIGHT_LEG.name(), getMaxHp(BodyPart.RIGHT_LEG)) / getMaxHp(BodyPart.RIGHT_LEG)),
                    Math.min(
                            p.bodyPartHp(BodyPart.LEFT_FOOT.name(), getMaxHp(BodyPart.LEFT_FOOT)) / getMaxHp(BodyPart.LEFT_FOOT),
                            p.bodyPartHp(BodyPart.RIGHT_FOOT.name(), getMaxHp(BodyPart.RIGHT_FOOT)) / getMaxHp(BodyPart.RIGHT_FOOT)));

            // C02/A14-03: head.nausea = false; head.blindness cleaned up safely when healed above threshold.
            applyThresholdDebuff(player, blindness, headRatio <= 0.25 ? 1 : 0);
            // C04: firstaid.cfg debuffs.body.weaknessconditions (<=0.11 str 2, <=0.21 str 1)
            applyThresholdDebuff(player, weakness, BodyHealthMath.bodyWeaknessStrength(bodyRatio));
            // C04: firstaid.cfg debuffs.arms.miningfatigueconditions (<=0.01 str 2, <=0.21 str 1)
            applyThresholdDebuff(player, fatigue, BodyHealthMath.armFatigueStrength(armRatio));
            // C04: firstaid.cfg debuffs.legsandfeet.slownessconditions (<=0.01 str 4, <=0.21 str 2, <=0.41 str 1)
            applyThresholdDebuff(player, slowness, BodyHealthMath.legSlownessStrength(legRatio));
        }
    }

    private void applyOwnedEffect(Player player, PotionEffectType type, int durationTicks, int amplifier) {
        if (EffectUtil.applySafe(player, type, durationTicks, amplifier)) {
            ownedEffects.computeIfAbsent(player.getUniqueId(), k -> ConcurrentHashMap.newKeySet()).add(type);
        }
    }

    private void applyThresholdDebuff(Player player, PotionEffectType type, int strength) {
        if (type == null) {
            return;
        }
        Set<PotionEffectType> owned = ownedEffects.get(player.getUniqueId());
        if (strength <= 0) {
            PotionEffect existing = player.getPotionEffect(type);
            boolean isOwned = owned != null && owned.contains(type);
            boolean shouldRemove = existing != null && EffectUtil.shouldRemoveOwned(
                    isOwned, true, existing.getDuration(), existing.isAmbient(), 80);
            if (shouldRemove) {
                player.removePotionEffect(type);
                owned.remove(type);
            } else if (existing == null && owned != null) {
                owned.remove(type);
            }
            return;
        }
        int amplifier = Math.max(0, strength - 1);
        applyOwnedEffect(player, type, 60, amplifier);
    }

    @Override
    public boolean queueBandageHeal(Player player) {
        return queueHeal(player, BANDAGE_SPEC);
    }

    @Override
    public boolean queuePlasterHeal(Player player) {
        return queueHeal(player, PLASTER_SPEC);
    }

    @Override
    public void cancelActiveHeals(Player player) {
        if (player != null) {
            activeHeals.remove(player.getUniqueId());
        }
    }

    private boolean queueHeal(Player player, HealingSpec spec) {
        if (player == null || spec == null || !player.isOnline() || player.isDead()) {
            return false;
        }
        Map<String, ActiveHeal> map = activeHeals.computeIfAbsent(player.getUniqueId(), k -> new ConcurrentHashMap<>());
        // Replace existing entry of the same item type rather than stacking duplicate tasks.
        map.put(spec.id(), new ActiveHeal(spec, System.currentTimeMillis()));
        return true;
    }

    private void tickHealingQueue() {
        if (activeHeals.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        var playerIt = activeHeals.entrySet().iterator();
        while (playerIt.hasNext()) {
            var entry = playerIt.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || !player.isOnline() || player.isDead()
                    || !plugin.worlds().allowed(player.getWorld())) {
                playerIt.remove();
                continue;
            }
            Map<String, ActiveHeal> heals = entry.getValue();
            var healIt = heals.entrySet().iterator();
            while (healIt.hasNext()) {
                ActiveHeal heal = healIt.next().getValue();
                if (heal.pollDue(now)) {
                    healLowest(player, heal.spec().hpPerHeal());
                }
                if (heal.isFinished()) {
                    healIt.remove();
                }
            }
            if (heals.isEmpty()) {
                playerIt.remove();
            }
        }
    }

    @EventHandler
    public void onDeath(org.bukkit.event.entity.PlayerDeathEvent event) {
        activeHeals.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        ownedEffects.remove(id);
        activeHeals.remove(id);
        recentResurrect.remove(id);
        forcingDeath.remove(id);
    }

    @Override
    public List<String> debugInfo() {
        return List.of("parts=8", "disableNaturalRegen=" + disableNaturalRegen,
                "scale=" + damageScale, "activeHealPlayers=" + activeHeals.size());
    }
}
