package dev.rlcraft.extreme.progression;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

/** Public service published by ProgressionModule. */
public interface ProgressionService {

    int getLevel(Player player, SkillType skill);

    double getXp(Player player, SkillType skill);

    double getProgress(Player player, SkillType skill);

    void addXp(Player player, SkillType skill, double amount);

    /** Returns missing requirement text, or null if the player meets all requirements. */
    String checkRequirements(Player player, ItemStack item);

    Map<SkillType, Integer> getVanillaRequirements(ItemStack item);

    LevelCurve curve();
}
