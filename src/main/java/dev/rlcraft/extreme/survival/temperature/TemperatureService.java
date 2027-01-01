package dev.rlcraft.extreme.survival.temperature;

import org.bukkit.World;
import org.bukkit.entity.Player;

/** Public service published by TemperatureModule so events, items and UI stay loosely coupled. */
public interface TemperatureService {

    double getTemperature(Player player);

    double getTargetTemperature(Player player);

    void applyTempBuff(Player player, double amount, int seconds);

    /** Adds a temporary ambient offset for a world (used by Dangerous Weather events). */
    void setWorldOffset(World world, double offset);

    void clearWorldOffset(World world);

    String statusLabel(double temp);

    String colorTag(double temp);
}
