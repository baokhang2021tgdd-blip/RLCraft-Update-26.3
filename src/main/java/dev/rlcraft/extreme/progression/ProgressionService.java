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

    /** Purchases +1 skill level using verified Reskillable vanilla XP draining semantics. */
    ReskillableMath.PurchaseResult purchaseLevelUp(Player player, SkillType skill);

    /** Returns the vanilla XP level cost to advance {@code skill} from its current level. */
    int getLevelUpCost(Player player, SkillType skill);

    /** Returns the Reskillable rank ({@code (8 * level) / levelCap}). */
    int getSkillRank(Player player, SkillType skill);

    /** Returns persisted Reskillable skill points for {@code skill}. */
    int getSkillPoints(Player player, SkillType skill);

    /** Returns missing requirement text, or null if the player meets all requirements. */
    String checkRequirements(Player player, ItemStack item);

    Map<SkillType, Integer> getVanillaRequirements(ItemStack item);

    LevelCurve curve();
}
