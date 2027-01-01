package dev.rlcraft.extreme.survival.thirst;

import org.bukkit.entity.Player;

/** Public service published by ThirstModule. */
public interface ThirstService {

    double getThirst(Player player);

    void restore(Player player, double amount);

    void drain(Player player, double amount);

    String colorTag(double thirst);
}
