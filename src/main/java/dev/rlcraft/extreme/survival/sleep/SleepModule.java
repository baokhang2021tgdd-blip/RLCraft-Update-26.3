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

    @EventHandler
    public void onBedLeave(PlayerBedLeaveEvent event) {
        Player player = event.getPlayer();
        if (!plugin.worlds().allowed(player.getWorld())) {
            return;
        }
        // Only fully reset if the night actually passed (daytime)
        long time = player.getWorld().getTime();
        if (time < 2000L || time > 22000L) {
            setFatigue(player, 0.0);
            plugin.services().get(ConditionService.class).ifPresent(c -> c.cure(player, BodyCondition.EXHAUSTION));
            plugin.messages().send(player, "survival.sleep-rested");
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        PlayerProfile p = plugin.data().get(event.getPlayer().getUniqueId());
        if (p != null) {
            p.setFatigue(0.0);
        }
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
