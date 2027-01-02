package dev.rlcraft.extreme.survival.firstaid;

import org.bukkit.entity.Player;

/** Service contract for First Aid 8-region body health. */
public interface FirstAidService {

    double getHp(Player player, BodyPart part);

    double getMaxHp(BodyPart part);

    double healPart(Player player, BodyPart part, double amount);

    double healLowest(Player player, double amount);

    void healAll(Player player);

    double getSleepHealPercentage();

    void applySleepHeal(Player player);

    double worstHealthRatio(Player player);

    void openGui(Player player);
}
