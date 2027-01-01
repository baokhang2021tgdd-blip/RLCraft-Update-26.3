package dev.rlcraft.extreme.survival.sleep;

import org.bukkit.entity.Player;

/** Public service published by SleepModule. */
public interface SleepService {

    double getFatigue(Player player);

    void setFatigue(Player player, double value);

    void reduceFatigue(Player player, double amount);
}
