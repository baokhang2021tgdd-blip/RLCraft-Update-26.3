package dev.rlcraft.extreme.survival.condition;

import org.bukkit.entity.Player;

/** Public service published by ConditionModule. */
public interface ConditionService {

    void inflict(Player player, BodyCondition condition, int level, int seconds, String reasonKey);

    boolean cure(Player player, BodyCondition condition);

    int cureAll(Player player);

    boolean has(Player player, BodyCondition condition);
}
