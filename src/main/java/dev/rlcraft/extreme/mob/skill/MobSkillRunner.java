package dev.rlcraft.extreme.mob.skill;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.util.EffectUtil;
import dev.rlcraft.extreme.mob.CustomMobDefinition;
import dev.rlcraft.extreme.mob.MobService;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.SmallFireball;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Locale;

/** Executes active skills for custom mobs (Basic, Elite and Boss). Always runs on the main thread. */
public final class MobSkillRunner {

    private final RLCraftPlugin plugin;

    public MobSkillRunner(RLCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean execute(LivingEntity caster, LivingEntity target, CustomMobDefinition.SkillSpec spec, MobService mobs) {
        String id = spec.id().toUpperCase(Locale.ROOT);
        Location loc = caster.getLocation();
        switch (id) {
            case "LEAP" -> {
                Vector dir = target.getLocation().toVector().subtract(loc.toVector()).normalize();
                dir.multiply(0.9 * spec.power()).setY(0.45);
                caster.setVelocity(dir);
                caster.getWorld().playSound(loc, Sound.ENTITY_ENDER_DRAGON_FLAP, 0.7f, 1.3f);
                return true;
            }
            case "BLINK" -> {
                Vector back = target.getLocation().getDirection().multiply(-2.0);
                Location dest = target.getLocation().add(back);
                dest.setY(target.getLocation().getY());
                if (dest.getBlock().getType().isAir()) {
                    caster.getWorld().spawnParticle(Particle.PORTAL, loc.clone().add(0, 1, 0), 20, 0.4, 0.6, 0.4, 0.2);
                    caster.teleport(dest);
                    caster.getWorld().playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.0f);
                    return true;
                }
                return false;
            }
            case "POISON_CLOUD" -> {
                caster.getWorld().spawnParticle(Particle.ITEM_SLIME, target.getLocation().add(0, 1, 0), 24, 1.8, 0.5, 1.8, 0.05);
                caster.getWorld().playSound(target.getLocation(), Sound.ENTITY_SPLASH_POTION_BREAK, 0.8f, 0.8f);
                for (Entity nearby : target.getWorld().getNearbyEntities(target.getLocation(), 3.5, 2.5, 3.5)) {
                    if (nearby instanceof Player p) {
                        EffectUtil.applyVisible(p, PotionEffectType.POISON, 100, 0);
                    }
                }
                return true;
            }
            case "FIREBALL" -> {
                Vector dir = target.getEyeLocation().toVector().subtract(caster.getEyeLocation().toVector()).normalize();
                SmallFireball fb = caster.launchProjectile(SmallFireball.class, dir.multiply(1.3));
                fb.setIsIncendiary(false);
                caster.getWorld().playSound(loc, Sound.ENTITY_BLAZE_SHOOT, 0.9f, 0.9f);
                return true;
            }
            case "SHOCKWAVE" -> {
                caster.getWorld().spawnParticle(Particle.EXPLOSION, loc.clone().add(0, 0.5, 0), 6, 1.8, 0.2, 1.8, 0.05);
                caster.getWorld().playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 0.8f);
                double radius = Math.max(3.5, spec.maxRange() * 0.6);
                for (Entity e : caster.getWorld().getNearbyEntities(loc, radius, 3.0, radius)) {
                    if (e instanceof Player p) {
                        Vector push = p.getLocation().toVector().subtract(loc.toVector()).normalize().multiply(0.9).setY(0.45);
                        p.setVelocity(push);
                        p.damage(4.0 * spec.power(), DamageSource.builder(DamageType.MOB_ATTACK).withCausingEntity(caster).build());
                    }
                }
                return true;
            }
            case "SUMMON" -> {
                String summonId = spec.summonId();
                if (summonId == null || summonId.isBlank()) {
                    return false;
                }
                int count = Math.max(1, (int) Math.round(spec.power()));
                caster.getWorld().playSound(loc, Sound.ENTITY_EVOKER_PREPARE_SUMMON, 1.0f, 0.9f);
                for (int i = 0; i < count; i++) {
                    Location spawnLoc = loc.clone().add((Math.random() - 0.5) * 4.0, 0.2, (Math.random() - 0.5) * 4.0);
                    mobs.spawn(summonId, spawnLoc, "summon");
                }
                return true;
            }
            case "ENRAGE" -> {
                EffectUtil.applyVisible(caster, PotionEffectType.STRENGTH, 160, 1);
                EffectUtil.applyVisible(caster, PotionEffectType.SPEED, 160, 1);
                caster.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, loc.clone().add(0, 1.5, 0), 10, 0.5, 0.5, 0.5, 0.05);
                caster.getWorld().playSound(loc, Sound.ENTITY_RAVAGER_ROAR, 0.9f, 1.0f);
                return true;
            }
            case "LIFE_DRAIN" -> {
                double drain = 3.0 * spec.power();
                target.damage(drain, DamageSource.builder(DamageType.MAGIC).withCausingEntity(caster).build());
                AttributeInstance max = caster.getAttribute(Attribute.MAX_HEALTH);
                double cap = max != null ? max.getValue() : 20.0;
                caster.setHealth(Math.min(cap, caster.getHealth() + drain * 0.8));
                caster.getWorld().spawnParticle(Particle.HEART, loc.clone().add(0, 1.5, 0), 5, 0.3, 0.3, 0.3, 0.02);
                return true;
            }
            case "ARROW_VOLLEY" -> {
                Vector base = target.getEyeLocation().toVector().subtract(caster.getEyeLocation().toVector()).normalize();
                caster.getWorld().playSound(loc, Sound.ENTITY_SKELETON_SHOOT, 0.9f, 0.8f);
                for (int i = -1; i <= 1; i++) {
                    Vector spread = base.clone().rotateAroundY(i * 0.14).multiply(1.7);
                    Arrow arrow = caster.launchProjectile(Arrow.class, spread);
                    arrow.setDamage(2.5 * spec.power());
                }
                return true;
            }
            case "PULL" -> {
                Vector pull = loc.toVector().subtract(target.getLocation().toVector()).normalize().multiply(0.85 * spec.power()).setY(0.32);
                target.setVelocity(pull);
                caster.getWorld().playSound(loc, Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 0.9f, 0.7f);
                return true;
            }
            default -> {
                plugin.debug().log("mobs", () -> "Kỹ năng mob không xác định: " + id);
                return false;
            }
        }
    }
}
