package dev.rlcraft.extreme.survival.sleep;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.AbstractModule;
import dev.rlcraft.extreme.core.player.PlayerTicker;
import dev.rlcraft.extreme.core.util.EffectUtil;
import dev.rlcraft.extreme.data.PlayerProfile;
import dev.rlcraft.extreme.survival.condition.BodyCondition;
import dev.rlcraft.extreme.survival.condition.ConditionService;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerBedLeaveEvent;
import org.bukkit.potion.PotionEffectType;

/** Sleep / fatigue survival module: staying awake increases fatigue; sleeping restores it. */
public final class SleepModule extends AbstractModule implements SleepService, Listener {

    private final java.util.Map<java.util.UUID, Long> lastSleepHealDay = new java.util.concurrent.ConcurrentHashMap<>();
    private double gainPerCycle = 0.5;
    private double warnThreshold = 65.0;
    private double severeThreshold = 85.0;

    public SleepModule(RLCraftPlugin plugin) {
        super(plugin, "sleep", "Giấc ngủ & Mệt mỏi");
    }

    @Override
    protected void onEnable() {
        loadConfig();
        provide(SleepService.class, this);
        listen(this);
        ticker(new PlayerTicker() {
            @Override
            public String id() {
                return "sleep";
            }

            @Override
            public int intervalSeconds() {
                return Math.max(5, section().getInt("interval-seconds", 15));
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
        lastSleepHealDay.clear();
    }

    private void loadConfig() {
        var cfg = section();
        gainPerCycle = cfg.getDouble("fatigue-per-cycle", 0.5);
        warnThreshold = cfg.getDouble("thresholds.warn", 65.0);
        severeThreshold = cfg.getDouble("thresholds.severe", 85.0);
    }

    private void tickPlayer(Player player, PlayerProfile profile) {
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR || player.isDead()) {
            return;
        }
        if (player.isSleeping()) {
            profile.setFatigue(profile.fatigue() - 5.0);
            return;
        }
        double bonus = player.isSprinting() ? 0.2 : 0.0;
        double next = profile.fatigue() + gainPerCycle + bonus;
        profile.setFatigue(next);

        if (next >= warnThreshold) {
            EffectUtil.applySafe(player, PotionEffectType.MINING_FATIGUE, 400, next >= severeThreshold ? 1 : 0);
            plugin.messages().sendThrottled(player, "survival.sleep-tired", 60_000L);
        }
        if (next >= severeThreshold) {
            EffectUtil.applySafe(player, PotionEffectType.SLOWNESS, 400, 0);
            plugin.services().get(ConditionService.class).ifPresent(conds ->
                    conds.inflict(player, BodyCondition.EXHAUSTION, 1, 40, "survival.cause-sleep"));
        }
    }

    /** True only when the night actually passed into early morning (prevents interrupted-sleep heals). */
    public static boolean isValidSleepCompletion(long worldTime) {
        return worldTime < 2000L || worldTime > 22000L;
    }

    /** True only when the player has not already received sleep healing on {@code currentWorldDay}. */
    public static boolean canGrantSleepHeal(Long lastHealedDay, long currentWorldDay) {
        return lastHealedDay == null || lastHealedDay.longValue() != currentWorldDay;
    }

    @EventHandler
    public void onBedLeave(PlayerBedLeaveEvent event) {
        Player player = event.getPlayer();
        if (!plugin.worlds().allowed(player.getWorld())) {
            return;
        }
        if (!isValidSleepCompletion(player.getWorld().getTime())) {
            return;
        }
        long currentDay = player.getWorld().getFullTime() / 24_000L;
        if (!canGrantSleepHeal(lastSleepHealDay.get(player.getUniqueId()), currentDay)) {
            return;
        }
        lastSleepHealDay.put(player.getUniqueId(), currentDay);
        setFatigue(player, 0.0);
        plugin.services().get(ConditionService.class).ifPresent(c -> c.cure(player, BodyCondition.EXHAUSTION));
        plugin.services().get(dev.rlcraft.extreme.survival.firstaid.FirstAidService.class)
                .ifPresent(fa -> fa.applySleepHeal(player));
        plugin.messages().send(player, "survival.sleep-rested");
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        lastSleepHealDay.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        PlayerProfile p = plugin.data().get(event.getPlayer().getUniqueId());
        if (p != null) {
            p.setFatigue(0.0);
        }
        lastSleepHealDay.remove(event.getPlayer().getUniqueId());
    }

    @Override
    public double getFatigue(Player player) {
        PlayerProfile p = plugin.data().get(player.getUniqueId());
        return p != null ? p.fatigue() : 0.0;
    }

    @Override
    public void setFatigue(Player player, double value) {
        plugin.data().getOrCreate(player).setFatigue(value);
    }

    @Override
    public void reduceFatigue(Player player, double amount) {
        if (amount <= 0) {
            return;
        }
        PlayerProfile p = plugin.data().getOrCreate(player);
        p.setFatigue(p.fatigue() - amount);
    }
}
