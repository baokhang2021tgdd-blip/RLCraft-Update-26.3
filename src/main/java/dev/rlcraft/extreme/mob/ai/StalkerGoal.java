package dev.rlcraft.extreme.mob.ai;

import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.GoalType;
import dev.rlcraft.extreme.core.util.Keys;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.util.Vector;

import java.util.EnumSet;

/**
 * Custom Paper MobGoals AI: makes aggressive RLCraft mobs periodically flank / surge toward their
 * target instead of walking in a straight vanilla line.
 */
public final class StalkerGoal implements Goal<Mob> {

    private static final GoalKey<Mob> KEY = GoalKey.of(Mob.class, Keys.key("stalker_goal"));
    private final Mob mob;
    private final double surgeSpeed;
    private int cooldown;

    public StalkerGoal(Mob mob, double surgeSpeed) {
        this.mob = mob;
        this.surgeSpeed = surgeSpeed;
    }

    @Override
    public boolean shouldActivate() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isValid() || target.isDead()) {
            return false;
        }
        if (mob.getWorld() != target.getWorld()) {
            return false;
        }
        double distSq = mob.getLocation().distanceSquared(target.getLocation());
        return distSq > 16.0 && distSq < 256.0;
    }

    @Override
    public boolean shouldStayActive() {
        return false;
    }

    @Override
    public void start() {
        LivingEntity target = mob.getTarget();
        if (target == null) {
            return;
        }
        Vector dir = target.getLocation().toVector().subtract(mob.getLocation().toVector());
        dir.setY(0);
        if (dir.lengthSquared() < 0.01) {
            return;
        }
        dir.normalize();
        // Slight lateral strafe makes movement feel predatory
        double side = Math.random() < 0.5 ? -0.35 : 0.35;
        Vector flank = new Vector(-dir.getZ() * side, 0.22, dir.getX() * side).add(dir.multiply(surgeSpeed));
        mob.setVelocity(flank);
        cooldown = 80;
    }

    @Override
    public GoalKey<Mob> getKey() {
        return KEY;
    }

    @Override
    public EnumSet<GoalType> getTypes() {
        return EnumSet.of(GoalType.MOVE);
    }
}
