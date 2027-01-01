package dev.rlcraft.extreme.core.player;

import dev.rlcraft.extreme.data.PlayerProfile;
import org.bukkit.entity.Player;

/**
 * Periodic per-player logic driven by {@link PlayerTickService}. Runs on the main thread.
 */
public interface PlayerTicker {

    /** Identifier used in error logs. */
    String id();

    /** How often to run, in seconds (cycles of 20 ticks). Players are spread across the interval. */
    int intervalSeconds();

    void tick(Player player, PlayerProfile profile);
}
