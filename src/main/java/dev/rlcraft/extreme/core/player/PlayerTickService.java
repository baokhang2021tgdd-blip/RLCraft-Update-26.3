package dev.rlcraft.extreme.core.player;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.task.SafeRunner;
import dev.rlcraft.extreme.data.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * One shared 20-tick task instead of one task per system. Each {@link PlayerTicker} declares an interval;
 * players are offset by a UUID hash so e.g. a 3-second ticker processes roughly a third of the players each
 * second, spreading the cost evenly in large multiplayer servers.
 */
public final class PlayerTickService {

    private static final String OWNER = "player-ticks";

    private final RLCraftPlugin plugin;
    private final List<Registration> tickers = new CopyOnWriteArrayList<>();
    private BukkitTask task;
    private long cycle;
    private volatile long lastRunNanos;

    public PlayerTickService(RLCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        task = plugin.tasks().repeat(OWNER, 20L, 20L, this::run);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        tickers.clear();
    }

    public void register(String owner, PlayerTicker ticker) {
        tickers.add(new Registration(owner, ticker));
    }

    public void unregisterOwner(String owner) {
        tickers.removeIf(r -> r.owner.equals(owner));
    }

    private void run() {
        if (tickers.isEmpty()) {
            return;
        }
        long start = System.nanoTime();
        cycle++;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.isOnline() || !plugin.worlds().allowed(player.getWorld())) {
                continue;
            }
            PlayerProfile profile = plugin.data().get(player.getUniqueId());
            if (profile == null) {
                continue;
            }
            long offset = player.getUniqueId().hashCode() & 0x7fffffffL;
            for (Registration registration : tickers) {
                int interval = Math.max(1, registration.ticker.intervalSeconds());
                if ((cycle + offset) % interval != 0) {
                    continue;
                }
                try {
                    registration.ticker.tick(player, profile);
                } catch (Throwable t) {
                    SafeRunner.report(plugin.getLogger(), registration.owner + "/" + registration.ticker.id(), t);
                }
            }
        }
        lastRunNanos = System.nanoTime() - start;
    }

    public int tickerCount() {
        return tickers.size();
    }

    public double lastRunMillis() {
        return lastRunNanos / 1_000_000.0;
    }

    private record Registration(String owner, PlayerTicker ticker) {
    }
}
