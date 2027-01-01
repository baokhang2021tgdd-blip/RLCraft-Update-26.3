package dev.rlcraft.extreme.survival.condition;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.AbstractModule;
import dev.rlcraft.extreme.core.message.MessageService;
import dev.rlcraft.extreme.core.player.PlayerTicker;
import dev.rlcraft.extreme.core.util.EffectUtil;
import dev.rlcraft.extreme.data.PlayerProfile;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Manages Bleeding, Infection, Exhaustion and Poisoning: causes, duration, severity escalation,
 * periodic debuffs/damage and cures (vanilla milk/honey + custom medical items).
 */
public final class ConditionModule extends AbstractModule implements ConditionService, Listener {

    private static final Set<EntityType> INFECTIOUS_MOBS = EnumSet.of(
            EntityType.ZOMBIE, EntityType.HUSK, EntityType.DROWNED, EntityType.ZOMBIE_VILLAGER, EntityType.ZOMBIFIED_PIGLIN
    );
    private static final Set<EntityType> VENOMOUS_MOBS = EnumSet.of(
            EntityType.CAVE_SPIDER, EntityType.WITCH, EntityType.PUFFERFISH
    );

    public ConditionModule(RLCraftPlugin plugin) {
        super(plugin, "conditions", "Trạng thái cơ thể");
    }

    @Override
    protected void onEnable() {
        provide(ConditionService.class, this);
        listen(this);
        ticker(new PlayerTicker() {
            @Override
            public String id() {
                return "conditions";
            }

            @Override
            public int intervalSeconds() {
                return 2;
            }

            @Override
            public void tick(Player player, PlayerProfile profile) {
                tickConditions(player, profile, 2);
            }
        });
    }

    private void tickConditions(Player player, PlayerProfile profile, int seconds) {
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR || player.isDead()) {
            return;
        }
        if (profile.conditions().isEmpty()) {
            return;
        }
        List<String> expired = new ArrayList<>();
        for (Map.Entry<String, PlayerProfile.ConditionState> entry : profile.conditions().entrySet()) {
            BodyCondition cond = BodyCondition.parse(entry.getKey());
            PlayerProfile.ConditionState state = entry.getValue();
            if (cond == null || state.remainingSeconds() <= 0) {
                expired.add(entry.getKey());
                continue;
            }
            applyEffect(player, cond, state.level());
            int left = state.remainingSeconds() - seconds;
            if (left <= 0) {
                expired.add(entry.getKey());
            } else {
                state.setRemainingSeconds(left);
                profile.markDirty();
            }
        }
        for (String key : expired) {
            profile.conditions().remove(key);
            profile.markDirty();
            BodyCondition cond = BodyCondition.parse(key);
            if (cond != null) {
                plugin.messages().send(player, "survival.condition-ended",
                        MessageService.ph("condition", cond.displayName()));
            }
        }
    }

    private void applyEffect(Player player, BodyCondition cond, int level) {
        double bleedDamage = section().getDouble("bleeding.damage", 0.75);
        double poisonDamage = section().getDouble("poisoning.damage", 0.5);
        switch (cond) {
            case BLEEDING -> {
                if (bleedDamage > 0 && player.getHealth() > 1.0) {
                    player.damage(Math.min(player.getHealth() - 0.5, bleedDamage * level),
                            DamageSource.builder(DamageType.GENERIC).build());
                }
                EffectUtil.applySafe(player, PotionEffectType.WEAKNESS, 80, 0);
            }
            case INFECTION -> {
                EffectUtil.applySafe(player, PotionEffectType.HUNGER, 100, Math.min(1, level - 1));
                EffectUtil.applySafe(player, PotionEffectType.WEAKNESS, 100, Math.min(1, level - 1));
                if (level >= 2) {
                    EffectUtil.applySafe(player, PotionEffectType.NAUSEA, 100, 0);
                }
            }
            case EXHAUSTION -> {
                EffectUtil.applySafe(player, PotionEffectType.MINING_FATIGUE, 100, Math.min(2, level - 1));
                EffectUtil.applySafe(player, PotionEffectType.SLOWNESS, 100, Math.min(1, level - 1));
            }
            case POISONING -> {
                EffectUtil.applySafe(player, PotionEffectType.POISON, 80, Math.min(1, level - 1));
                if (poisonDamage > 0 && level >= 2 && player.getHealth() > 1.0) {
                    player.damage(Math.min(player.getHealth() - 0.5, poisonDamage),
                            DamageSource.builder(DamageType.MAGIC).build());
                }
            }
            case PARASITES -> {
                EffectUtil.applySafe(player, PotionEffectType.HUNGER, 100, Math.min(2, level));
                plugin.services().get(dev.rlcraft.extreme.survival.thirst.ThirstService.class)
                        .ifPresent(t -> t.drain(player, 0.45 * level));
                double parasiteDamage = section().getDouble("parasites.damage", 0.5);
                if (parasiteDamage > 0 && player.getHealth() > 1.0) {
                    player.damage(Math.min(player.getHealth() - 0.5, parasiteDamage),
                            DamageSource.builder(DamageType.STARVE).build());
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player) || !plugin.worlds().allowed(player.getWorld())) {
            return;
        }
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double finalDamage = event.getFinalDamage();

        // Bleeding from hard hits or projectiles
        double bleedChance = section().getDouble("bleeding.chance-on-hit", 0.12);
        if (finalDamage >= section().getDouble("bleeding.min-damage", 3.0) && rng.nextDouble() < bleedChance) {
            inflict(player, BodyCondition.BLEEDING, finalDamage >= 7.0 ? 2 : 1,
                    section().getInt("bleeding.duration-seconds", 30), "survival.cause-hit");
        }

        EntityType attackerType = event.getDamager().getType();
        if (event.getDamager() instanceof LivingEntity) {
            if (INFECTIOUS_MOBS.contains(attackerType) && rng.nextDouble() < section().getDouble("infection.chance-on-zombie", 0.18)) {
                inflict(player, BodyCondition.INFECTION, 1,
                        section().getInt("infection.duration-seconds", 90), "survival.cause-zombie");
            }
            if (VENOMOUS_MOBS.contains(attackerType) && rng.nextDouble() < section().getDouble("poisoning.chance-on-mob", 0.25)) {
                inflict(player, BodyCondition.POISONING, 1,
                        section().getInt("poisoning.duration-seconds", 25), "survival.cause-venom");
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        if (!plugin.worlds().allowed(player.getWorld())) {
            return;
        }
        Material mat = event.getItem().getType();
        if (mat == Material.MILK_BUCKET) {
            cure(player, BodyCondition.POISONING);
        } else if (mat == Material.HONEY_BOTTLE) {
            cure(player, BodyCondition.INFECTION);
        } else if (mat == Material.ROTTEN_FLESH || mat == Material.SPIDER_EYE || mat == Material.CHICKEN || mat == Material.PUFFERFISH) {
            double chance = section().getDouble("poisoning.chance-on-raw-food", 0.30);
            if (ThreadLocalRandom.current().nextDouble() < chance) {
                inflict(player, BodyCondition.POISONING, 1,
                        section().getInt("poisoning.duration-seconds", 25), "survival.cause-food");
            }
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        PlayerProfile profile = plugin.data().get(event.getPlayer().getUniqueId());
        if (profile != null) {
            profile.conditions().clear();
            profile.markDirty();
        }
    }

    @Override
    public void inflict(Player player, BodyCondition condition, int level, int seconds, String reasonKey) {
        if (player == null || condition == null || seconds <= 0) {
            return;
        }
        PlayerProfile profile = plugin.data().getOrCreate(player);
        PlayerProfile.ConditionState existing = profile.condition(condition.name());
        int newLevel = Math.min(3, Math.max(1, level));
        int newSeconds = seconds;
        if (existing != null) {
            newLevel = Math.min(3, Math.max(existing.level(), newLevel));
            newSeconds = Math.max(existing.remainingSeconds(), seconds);
        }
        profile.setCondition(condition.name(), newLevel, newSeconds);
        debug(player.getName() + " + " + condition.name() + " L" + newLevel + " (" + newSeconds + "s)");
        plugin.messages().sendThrottled(player, "survival.condition-inflicted", 5_000L,
                MessageService.ph("condition", condition.displayName()),
                MessageService.ph("icon", condition.icon()),
                MessageService.ph("seconds", newSeconds));
    }

    @Override
    public boolean cure(Player player, BodyCondition condition) {
        PlayerProfile profile = plugin.data().get(player.getUniqueId());
        if (profile == null || condition == null) {
            return false;
        }
        boolean removed = profile.removeCondition(condition.name());
        if (removed) {
            plugin.messages().send(player, "survival.condition-cured",
                    MessageService.ph("condition", condition.displayName()));
        }
        return removed;
    }

    @Override
    public int cureAll(Player player) {
        PlayerProfile profile = plugin.data().get(player.getUniqueId());
        if (profile == null || profile.conditions().isEmpty()) {
            return 0;
        }
        int count = profile.conditions().size();
        profile.conditions().clear();
        profile.markDirty();
        return count;
    }

    @Override
    public boolean has(Player player, BodyCondition condition) {
        PlayerProfile profile = plugin.data().get(player.getUniqueId());
        return profile != null && profile.condition(condition.name()) != null;
    }
}
