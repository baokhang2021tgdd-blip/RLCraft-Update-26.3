package dev.rlcraft.extreme.mob;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.api.CustomMobSpawnEvent;
import dev.rlcraft.extreme.command.CommandHooks;
import dev.rlcraft.extreme.core.AbstractModule;
import dev.rlcraft.extreme.core.message.MessageService;
import dev.rlcraft.extreme.core.util.Keys;
import dev.rlcraft.extreme.core.util.LocationUtil;
import dev.rlcraft.extreme.mob.ai.StalkerGoal;
import dev.rlcraft.extreme.mob.skill.MobSkillRunner;
import dev.rlcraft.extreme.progression.ProgressionService;
import dev.rlcraft.extreme.progression.SkillType;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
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
 * Custom mob engine: loads {@code mobs.yml}, replaces configured natural spawns safely (respecting
 * protection plugins via HIGH + ignoreCancelled and firing {@link CustomMobSpawnEvent}), runs custom
 * AI goals and active skills on a 10-tick loop, tracks boss phases + BossBars and distributes drops.
 */
public final class MobModule extends AbstractModule implements MobService, CommandHooks.MobHook, Listener {

    private final Map<String, CustomMobDefinition> definitions = new LinkedHashMap<>();
    private final Map<UUID, ActiveMob> active = new ConcurrentHashMap<>();
    private final MobSkillRunner skills;
    private int maxActive = 120;
    private double despawnDistanceSq = 96.0 * 96.0;

    public MobModule(RLCraftPlugin plugin) {
        super(plugin, "mobs", "Quái vật & Boss tuỳ chỉnh");
        this.skills = new MobSkillRunner(plugin);
    }

    @Override
    protected void onEnable() {
        loadDefinitions();
        provide(MobService.class, this);
        provide(CommandHooks.MobHook.class, this);
        listen(this);
        repeat(10L, 10L, this::tickActive);
    }

    @Override
    protected void onReload() {
        loadDefinitions();
    }

    @Override
    protected void onDisable() {
        for (ActiveMob am : active.values()) {
            if (am.bossBar != null) {
                am.bossBar.removeAll();
            }
        }
        active.clear();
    }

    private void loadDefinitions() {
        definitions.clear();
        maxActive = Math.max(10, section().getInt("max-active", 120));
        double dd = Math.max(32.0, section().getDouble("despawn-distance", 96.0));
        despawnDistanceSq = dd * dd;

        YamlConfiguration yaml = plugin.configs().bundle().mobs();
        ConfigurationSection root = yaml.getConfigurationSection("mobs");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            EntityType type;
            try {
                type = EntityType.valueOf(s.getString("entity", "ZOMBIE").toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("[mobs.yml] Mob '" + id + "' có entity không hợp lệ.");
                continue;
            }
            if (!type.isAlive()) {
                plugin.getLogger().warning("[mobs.yml] Mob '" + id + "' không phải LivingEntity: " + type);
                continue;
            }
            List<CustomMobDefinition.SkillSpec> skillSpecs = new ArrayList<>();
            for (Map<?, ?> m : s.getMapList("skills")) {
                String sid = String.valueOf(m.get("id"));
                if (sid == null || sid.isBlank()) continue;
                skillSpecs.add(new CustomMobDefinition.SkillSpec(
                        sid,
                        intOf(m, "cooldown-seconds", 8),
                        doubleOf(m, "chance", 0.5),
                        doubleOf(m, "max-range", 14.0),
                        doubleOf(m, "power", 1.0),
                        m.get("summon") != null ? String.valueOf(m.get("summon")) : ""
                ));
            }
            List<CustomMobDefinition.DropSpec> dropSpecs = new ArrayList<>();
            for (Map<?, ?> m : s.getMapList("drops")) {
                String itemId = String.valueOf(m.get("item"));
                if (itemId == null || itemId.isBlank()) continue;
                dropSpecs.add(new CustomMobDefinition.DropSpec(
                        itemId,
                        intOf(m, "min", 1),
                        intOf(m, "max", 1),
                        doubleOf(m, "chance", 1.0)
                ));
            }
            ConfigurationSection sp = s.getConfigurationSection("spawn");
            Set<String> worlds = new HashSet<>();
            Set<String> biomes = new HashSet<>();
            boolean nightOnly = false;
            double chance = 0.0;
            int minY = -64;
            int maxY = 320;
            if (sp != null) {
                sp.getStringList("worlds").forEach(w -> worlds.add(w.toLowerCase(Locale.ROOT)));
                sp.getStringList("biomes").forEach(b -> biomes.add(b.toLowerCase(Locale.ROOT)));
                nightOnly = sp.getBoolean("night-only", false);
                chance = sp.getDouble("chance", 0.0);
                minY = sp.getInt("min-y", -64);
                maxY = sp.getInt("max-y", 320);
            }
            CustomMobDefinition def = new CustomMobDefinition(
                    id.toLowerCase(Locale.ROOT),
                    MobTier.parse(s.getString("tier", "BASIC")),
                    type,
                    s.getString("name", id),
                    s.getDouble("health", 30.0),
                    s.getDouble("damage", 5.0),
                    s.getDouble("speed", 0.25),
                    s.getDouble("scale", 1.0),
                    s.getDouble("knockback-resistance", 0.0),
                    s.getDouble("xp-reward", 25.0),
                    Collections.unmodifiableList(skillSpecs),
                    Collections.unmodifiableList(dropSpecs),
                    Collections.unmodifiableSet(worlds),
                    Collections.unmodifiableSet(biomes),
                    nightOnly,
                    chance,
                    minY,
                    maxY,
                    s.getInt("despawn-seconds", 300),
                    s.getBoolean("glowing", false),
                    s.getBoolean("boss-bar", false),
                    new ArrayList<>(s.getStringList("phases"))
            );
            definitions.put(def.id(), def);
        }
        plugin.getLogger().info("Đã tải " + definitions.size() + " quái vật tuỳ chỉnh.");
    }

    @Override
    public Optional<LivingEntity> spawn(String mobId, Location location, String tag) {
        if (location == null || location.getWorld() == null || active.size() >= maxActive) {
            return Optional.empty();
        }
        CustomMobDefinition def = definitions.get(mobId.toLowerCase(Locale.ROOT));
        if (def == null) {
            return Optional.empty();
        }
        CustomMobSpawnEvent event = new CustomMobSpawnEvent(def.id(), def.tier().name(), location);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return Optional.empty();
        }
        Class<? extends Entity> cls = def.entityType().getEntityClass();
        if (cls == null || !LivingEntity.class.isAssignableFrom(cls)) {
            return Optional.empty();
        }
        @SuppressWarnings("unchecked")
        Class<? extends LivingEntity> livingCls = (Class<? extends LivingEntity>) cls;
        LivingEntity entity = location.getWorld().spawn(location, livingCls, CreatureSpawnEvent.SpawnReason.CUSTOM, e -> {
            applyDefinition(e, def, tag);
        });
        track(entity, def);
        if (def.tier() == MobTier.ELITE || def.tier() == MobTier.BOSS) {
            location.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, location.clone().add(0, 1, 0), 30, 0.7, 1.0, 0.7, 0.05);
            location.getWorld().playSound(location, Sound.ENTITY_WITHER_SPAWN, def.tier() == MobTier.BOSS ? 1.2f : 0.6f, 1.0f);
        }
        return Optional.of(entity);
    }

    private void applyDefinition(LivingEntity entity, CustomMobDefinition def, String tag) {
        entity.customName(plugin.messages().parse(def.displayName()));
        entity.setCustomNameVisible(true);
        entity.setGlowing(def.glowing());
        entity.setRemoveWhenFarAway(false);

        setAttr(entity, Attribute.MAX_HEALTH, def.health());
        entity.setHealth(Math.min(def.health(), getAttr(entity, Attribute.MAX_HEALTH, def.health())));
        setAttr(entity, Attribute.ATTACK_DAMAGE, def.damage());
        setAttr(entity, Attribute.MOVEMENT_SPEED, def.speed());
        setAttr(entity, Attribute.KNOCKBACK_RESISTANCE, def.knockbackResistance());
        if (Math.abs(def.scale() - 1.0) > 0.01) {
            setAttr(entity, Attribute.SCALE, def.scale());
        }

        var pdc = entity.getPersistentDataContainer();
        pdc.set(Keys.MOB_ID, PersistentDataType.STRING, def.id());
        if (def.tier() == MobTier.BOSS) {
            pdc.set(Keys.MOB_BOSS, PersistentDataType.BYTE, (byte) 1);
        }
        if (tag != null && !tag.isBlank()) {
            pdc.set(Keys.MOB_EVENT, PersistentDataType.STRING, tag);
        }
        if (entity instanceof Mob mob) {
            Bukkit.getMobGoals().addGoal(mob, 2, new StalkerGoal(mob, 0.65));
        }
    }

    private void track(LivingEntity entity, CustomMobDefinition def) {
        BossBar bar = null;
        if (def.bossBar() || def.tier() == MobTier.BOSS) {
            bar = Bukkit.createBossBar(
                    MessageService.plain(plugin.messages().parse(def.displayName())),
                    def.tier() == MobTier.BOSS ? BarColor.RED : BarColor.YELLOW,
                    BarStyle.SEGMENTED_10
            );
            bar.setProgress(1.0);
        }
        active.put(entity.getUniqueId(), new ActiveMob(entity.getUniqueId(), def, System.currentTimeMillis(), bar));
    }

    private void tickActive() {
        if (active.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, ActiveMob>> it = active.entrySet().iterator();
        while (it.hasNext()) {
            ActiveMob am = it.next().getValue();
            Entity e = Bukkit.getEntity(am.uuid);
            if (!(e instanceof LivingEntity living) || !living.isValid() || living.isDead()) {
                cleanupBossBar(am);
                it.remove();
                continue;
            }
            if (am.def.despawnSeconds() > 0 && am.def.tier() != MobTier.BOSS
                    && (now - am.spawnedAt) > am.def.despawnSeconds() * 1000L) {
                cleanupBossBar(am);
                living.remove();
                it.remove();
                continue;
            }
            // Check distance to nearest player in the same world
            Player nearest = null;
            double bestDistSq = Double.MAX_VALUE;
            Location loc = living.getLocation();
            for (Player p : living.getWorld().getPlayers()) {
                double d = p.getLocation().distanceSquared(loc);
                if (d < bestDistSq) {
                    bestDistSq = d;
                    nearest = p;
                }
            }
            if (am.def.tier() != MobTier.BOSS && bestDistSq > despawnDistanceSq) {
                cleanupBossBar(am);
                living.remove();
                it.remove();
                continue;
            }
            if (am.bossBar != null) {
                updateBossBar(am, living);
            }
            // Active skills only when mob has a living target
            if (living instanceof Mob mob && mob.getTarget() instanceof LivingEntity target && target.isValid() && !target.isDead()) {
                runSkills(am, living, target, now);
            } else if (nearest != null && bestDistSq < 100.0 && living instanceof Mob mob) {
                mob.setTarget(nearest);
            }
        }
    }

    private void updateBossBar(ActiveMob am, LivingEntity living) {
        double max = getAttr(living, Attribute.MAX_HEALTH, am.def.health());
        double ratio = Math.max(0.0, Math.min(1.0, living.getHealth() / Math.max(1.0, max)));
        am.bossBar.setProgress(ratio);

        // Multi-phase transitions for Bosses
        if (am.def.tier() == MobTier.BOSS) {
            int newPhase = ratio <= 0.33 ? 3 : ratio <= 0.66 ? 2 : 1;
            if (newPhase > am.phase) {
                am.phase = newPhase;
                String phaseTitle = am.def.phaseNames().size() >= newPhase
                        ? am.def.phaseNames().get(newPhase - 1)
                        : MessageService.plain(plugin.messages().parse(am.def.displayName())) + " - Giai đoạn " + newPhase;
                am.bossBar.setTitle(phaseTitle);
                living.getWorld().playSound(living.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.2f, 0.8f);
                living.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, living.getLocation().add(0, 1, 0), 1);
                // Phase transition shockwave / summon
                skills.execute(living, living, new CustomMobDefinition.SkillSpec("ENRAGE", 0, 1.0, 20.0, 1.2, ""), this);
            }
        }

        // Show BossBar only to nearby players (within 48 blocks)
        Location loc = living.getLocation();
        double showSq = 48.0 * 48.0;
        for (Player p : living.getWorld().getPlayers()) {
            boolean near = p.getLocation().distanceSquared(loc) <= showSq;
            boolean has = am.bossBar.getPlayers().contains(p);
            if (near && !has) {
                am.bossBar.addPlayer(p);
            } else if (!near && has) {
                am.bossBar.removePlayer(p);
            }
        }
    }

    private void runSkills(ActiveMob am, LivingEntity living, LivingEntity target, long now) {
        if (am.def.skills().isEmpty() || living.getWorld() != target.getWorld()) {
            return;
        }
        double dist = living.getLocation().distance(target.getLocation());
        for (CustomMobDefinition.SkillSpec spec : am.def.skills()) {
            if (dist > spec.maxRange()) {
                continue;
            }
            Long readyAt = am.cooldowns.get(spec.id());
            if (readyAt != null && now < readyAt) {
                continue;
            }
            if (ThreadLocalRandom.current().nextDouble() > spec.chance()) {
                am.cooldowns.put(spec.id(), now + 2000L);
                continue;
            }
            try {
                if (skills.execute(living, target, spec, this)) {
                    am.cooldowns.put(spec.id(), now + Math.max(1, spec.cooldownSeconds()) * 1000L);
                    return; // at most one skill per tick cycle
                }
            } catch (Throwable t) {
                debug("Skill " + spec.id() + " lỗi trên " + am.def.id() + ": " + t.getMessage());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onNaturalSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL) {
            return;
        }
        if (active.size() >= maxActive || !plugin.worlds().allowed(event.getEntity().getWorld())) {
            return;
        }
        if (!(event.getEntity() instanceof Monster) || event.getEntity().customName() != null) {
            return;
        }
        Location loc = event.getLocation();
        String worldName = loc.getWorld().getName().toLowerCase(Locale.ROOT);
        String biome = LocationUtil.biomeKey(loc.getBlock().getBiome());
        boolean night = LocationUtil.isNight(loc.getWorld());
        int y = loc.getBlockY();

        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (CustomMobDefinition def : definitions.values()) {
            if (def.spawnChance() <= 0 || def.entityType() != event.getEntityType()) {
                continue;
            }
            if (def.nightOnly() && !night) continue;
            if (y < def.minY() || y > def.maxY()) continue;
            if (!def.worlds().isEmpty() && !def.worlds().contains(worldName)) continue;
            if (!def.biomes().isEmpty() && !def.biomes().contains(biome)) continue;
            if (rng.nextDouble() < def.spawnChance()) {
                event.setCancelled(true);
                spawn(def.id(), loc, "natural");
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        ActiveMob am = active.get(event.getEntity().getUniqueId());
        if (am != null && event.getDamager() instanceof Player p) {
            am.contributors.merge(p.getUniqueId(), event.getFinalDamage(), Double::sum);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        ActiveMob am = active.remove(event.getEntity().getUniqueId());
        if (am == null) {
            return;
        }
        cleanupBossBar(am);
        Location loc = event.getEntity().getLocation();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (CustomMobDefinition.DropSpec drop : am.def.drops()) {
            if (rng.nextDouble() <= drop.chance()) {
                int amount = drop.minAmount() >= drop.maxAmount()
                        ? drop.minAmount()
                        : rng.nextInt(drop.minAmount(), drop.maxAmount() + 1);
                ItemStack stack = plugin.items().create(drop.itemId(), amount);
                if (stack != null) {
                    loc.getWorld().dropItemNaturally(loc, stack);
                }
            }
        }
        if (am.def.tier() == MobTier.BOSS && !am.contributors.isEmpty()) {
            plugin.messages().broadcast("mob.boss-defeated",
                    MessageService.comp("boss", plugin.messages().parse(am.def.displayName())));
        }
        plugin.services().get(ProgressionService.class).ifPresent(prog -> {
            if (event.getEntity().getKiller() != null) {
                prog.addXp(event.getEntity().getKiller(), SkillType.ATTACK, am.def.xpReward());
            }
        });
    }

    @EventHandler
    public void onUnload(EntitiesUnloadEvent event) {
        for (Entity e : event.getEntities()) {
            ActiveMob am = active.remove(e.getUniqueId());
            if (am != null) {
                cleanupBossBar(am);
            }
        }
    }

    private void cleanupBossBar(ActiveMob am) {
        if (am.bossBar != null) {
            am.bossBar.removeAll();
        }
    }

    private static void setAttr(LivingEntity e, Attribute attr, double value) {
        AttributeInstance inst = e.getAttribute(attr);
        if (inst != null) {
            inst.setBaseValue(value);
        }
    }

    private static double getAttr(LivingEntity e, Attribute attr, double fallback) {
        AttributeInstance inst = e.getAttribute(attr);
        return inst != null ? inst.getValue() : fallback;
    }

    private static int intOf(Map<?, ?> m, String key, int def) {
        Object v = m.get(key);
        return v instanceof Number n ? n.intValue() : def;
    }

    private static double doubleOf(Map<?, ?> m, String key, double def) {
        Object v = m.get(key);
        return v instanceof Number n ? n.doubleValue() : def;
    }

    @Override
    public List<String> ids() {
        return List.copyOf(definitions.keySet());
    }

    @Override
    public String spawn(String mobId, Location location) {
        if (!definitions.containsKey(mobId.toLowerCase(Locale.ROOT))) {
            return "Không có mob id: " + mobId;
        }
        return spawn(mobId, location, "command").isPresent() ? null : "Không thể triệu hồi (bị huỷ hoặc đã đạt giới hạn).";
    }

    @Override
    public List<String> mobIds() {
        return ids();
    }

    @Override
    public List<String> mobIdsByTier(MobTier tier) {
        return definitions.values().stream().filter(d -> d.tier() == tier).map(CustomMobDefinition::id).toList();
    }

    @Override
    public int activeCount() {
        return active.size();
    }

    @Override
    public List<String> debugInfo() {
        return List.of("definitions=" + definitions.size(), "active=" + active.size() + "/" + maxActive);
    }

    private static final class ActiveMob {
        private final UUID uuid;
        private final CustomMobDefinition def;
        private final long spawnedAt;
        private final BossBar bossBar;
        private final Map<String, Long> cooldowns = new HashMap<>();
        private final Map<UUID, Double> contributors = new HashMap<>();
        private int phase = 1;

        private ActiveMob(UUID uuid, CustomMobDefinition def, long spawnedAt, BossBar bossBar) {
            this.uuid = uuid;
            this.def = def;
            this.spawnedAt = spawnedAt;
            this.bossBar = bossBar;
        }
    }
}
