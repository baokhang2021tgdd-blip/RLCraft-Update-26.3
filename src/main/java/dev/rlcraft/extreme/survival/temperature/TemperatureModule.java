package dev.rlcraft.extreme.survival.temperature;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.AbstractModule;
import dev.rlcraft.extreme.core.player.PlayerTicker;
import dev.rlcraft.extreme.core.util.EffectUtil;
import dev.rlcraft.extreme.core.util.Numbers;
import dev.rlcraft.extreme.data.PlayerProfile;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Survival module managing player body temperature (0..100, normal 50). */
public final class TemperatureModule extends AbstractModule implements TemperatureService, Listener {

    private final TemperatureCalculator calculator;
    private final Map<UUID, Double> worldOffsets = new ConcurrentHashMap<>();
    private double coldWarn = 30.0;
    private double coldSevere = 15.0;
    private double hotWarn = 70.0;
    private double hotSevere = 85.0;
    private double maxStep = 2.5;
    private double extremeDamage = 1.5;

    public TemperatureModule(RLCraftPlugin plugin) {
        super(plugin, "temperature", "Nhiệt độ cơ thể");
        this.calculator = new TemperatureCalculator(plugin);
    }

    @Override
    protected void onEnable() {
        loadConfig();
        provide(TemperatureService.class, this);
        listen(this);
        ticker(new PlayerTicker() {
            @Override
            public String id() {
                return "temperature";
            }

            @Override
            public int intervalSeconds() {
                return Math.max(1, section().getInt("interval-seconds", 3));
            }

            @Override
            public void tick(Player player, PlayerProfile profile) {
                updatePlayer(player, profile, intervalSeconds());
            }
        });
    }

    @Override
    protected void onReload() {
        loadConfig();
    }

    @Override
    protected void onDisable() {
        worldOffsets.clear();
    }

    private void loadConfig() {
        var cfg = section();
        coldWarn = cfg.getDouble("thresholds.cold-warn", 30.0);
        coldSevere = cfg.getDouble("thresholds.cold-severe", 15.0);
        hotWarn = cfg.getDouble("thresholds.hot-warn", 70.0);
        hotSevere = cfg.getDouble("thresholds.hot-severe", 85.0);
        maxStep = cfg.getDouble("adjust-rate-per-cycle", 2.5);
        extremeDamage = cfg.getDouble("extreme-damage", 1.5);
    }

    private void updatePlayer(Player player, PlayerProfile profile, int seconds) {
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR || player.isDead()) {
            return;
        }
        profile.tickTempBuff(seconds);
        double offset = worldOffsets.getOrDefault(player.getWorld().getUID(), 0.0);
        int daysPerSeason = section().getInt("season.days-per-season", Season.DEFAULT_DAYS_PER_SEASON);
        double seasonOffset = section().getBoolean("season.enabled", true)
                ? Season.ofWorld(player.getWorld(), daysPerSeason).defaultTempOffset()
                : 0.0;
        double linerOffset = ArmorLiner.totalOffset(player, profile.temperature());
        TemperatureCalculator.Result res = calculator.calculate(
                player, section(), offset + seasonOffset, profile.tempBuffAmount() + linerOffset);
        profile.setTargetTemperature(res.target());
        profile.setTemperatureSummary(res.summary());

        double next = Numbers.moveTowards(profile.temperature(), res.target(), maxStep);
        profile.setTemperature(next);

        if (debugging()) {
            debug(player.getName() + " temp=" + Numbers.oneDecimal(next)
                    + " target=" + Numbers.oneDecimal(res.target()) + " [" + res.summary() + "]");
        }

        if (next <= coldWarn) {
            EffectUtil.applySafe(player, PotionEffectType.SLOWNESS, 100, next <= coldSevere ? 1 : 0);
            EffectUtil.applySafe(player, PotionEffectType.MINING_FATIGUE, 100, 0);
            plugin.messages().sendThrottled(player, "survival.temp-cold-warn", 25_000L);
            if (next <= coldSevere && extremeDamage > 0) {
                player.setFreezeTicks(Math.min(player.getMaxFreezeTicks(), player.getFreezeTicks() + 40));
                if (next <= 5.0) {
                    player.damage(extremeDamage, DamageSource.builder(DamageType.FREEZE).build());
                }
            }
        } else if (next >= hotWarn) {
            EffectUtil.applySafe(player, PotionEffectType.WEAKNESS, 100, 0);
            plugin.messages().sendThrottled(player, "survival.temp-hot-warn", 25_000L);
            if (next >= hotSevere) {
                EffectUtil.applySafe(player, PotionEffectType.NAUSEA, 120, 0);
                if (next >= 95.0 && extremeDamage > 0) {
                    player.damage(extremeDamage, DamageSource.builder(DamageType.DRY_OUT).build());
                }
            }
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        PlayerProfile profile = plugin.data().get(event.getPlayer().getUniqueId());
        if (profile != null) {
            profile.setTemperature(50.0);
            profile.setTempBuff(0.0, 0);
        }
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        worldOffsets.remove(event.getWorld().getUID());
    }

    @Override
    public double getTemperature(Player player) {
        PlayerProfile p = plugin.data().get(player.getUniqueId());
        return p != null ? p.temperature() : 50.0;
    }

    @Override
    public double getTargetTemperature(Player player) {
        PlayerProfile p = plugin.data().get(player.getUniqueId());
        return p != null ? p.targetTemperature() : 50.0;
    }

    @Override
    public void applyTempBuff(Player player, double amount, int seconds) {
        plugin.data().getOrCreate(player).setTempBuff(amount, seconds);
    }

    @Override
    public void setWorldOffset(World world, double offset) {
        if (world != null) {
            worldOffsets.put(world.getUID(), offset);
        }
    }

    @Override
    public void clearWorldOffset(World world) {
        if (world != null) {
            worldOffsets.remove(world.getUID());
        }
    }

    @Override
    public String statusLabel(double temp) {
        if (temp <= coldSevere) return "Đóng băng";
        if (temp <= coldWarn) return "Lạnh";
        if (temp >= hotSevere) return "Quá nóng";
        if (temp >= hotWarn) return "Nóng";
        return "Ổn định";
    }

    @Override
    public String colorTag(double temp) {
        if (temp <= coldSevere) return "<blue>";
        if (temp <= coldWarn) return "<aqua>";
        if (temp >= hotSevere) return "<red>";
        if (temp >= hotWarn) return "<gold>";
        return "<green>";
    }

    @Override
    public List<String> debugInfo() {
        return List.of("cold=" + coldWarn + "/" + coldSevere, "hot=" + hotWarn + "/" + hotSevere,
                "worldOffsets=" + worldOffsets.size());
    }
}
