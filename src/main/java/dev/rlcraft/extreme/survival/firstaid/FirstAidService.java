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

    /** Queues verified v2.9.3 bandage healing (applyTime=3000ms, 4s/heal, 6 heals x 1.0 HP). */
    boolean queueBandageHeal(Player player);

    /** Queues verified v2.9.3 plaster healing (applyTime=2000ms, 2s/heal, 3 heals x 1.0 HP). */
    boolean queuePlasterHeal(Player player);

    /** Cancels all active healing-over-time entries for the player. */
    void cancelActiveHeals(Player player);

    double worstHealthRatio(Player player);

    void openGui(Player player);
}
