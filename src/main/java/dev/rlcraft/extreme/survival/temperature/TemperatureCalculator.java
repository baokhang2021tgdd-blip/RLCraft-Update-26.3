package dev.rlcraft.extreme.survival.temperature;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.util.LocationUtil;
import dev.rlcraft.extreme.core.util.Numbers;
import dev.rlcraft.extreme.item.CustomItem;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.EnumSet;
import java.util.Set;

/**
 * Computes a player's target ambient temperature on a 0..100 scale (50 = comfortable).
 * Scanning radius is intentionally kept small (default 3 blocks) because it runs every 3 seconds per player.
 */
public final class TemperatureCalculator {

    private static final Set<Material> HOT_STRONG = EnumSet.of(
            Material.LAVA, Material.FIRE, Material.SOUL_FIRE, Material.MAGMA_BLOCK
    );
    private static final Set<Material> HOT_MEDIUM = EnumSet.of(
            Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.BLAST_FURNACE, Material.FURNACE,
            Material.SMOKER, Material.TORCH, Material.WALL_TORCH
    );
    private static final Set<Material> COLD_STRONG = EnumSet.of(
            Material.BLUE_ICE, Material.PACKED_ICE, Material.POWDER_SNOW
    );
    private static final Set<Material> COLD_MEDIUM = EnumSet.of(
            Material.ICE, Material.FROSTED_ICE, Material.SNOW_BLOCK
    );

    public record Result(double target, String summary) {
    }

    private final RLCraftPlugin plugin;

    public TemperatureCalculator(RLCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public Result calculate(Player player, ConfigurationSection cfg, double worldOffset, double tempBuff) {
        Location loc = player.getLocation();
        World world = loc.getWorld();
        if (world == null) {
            return new Result(50.0, "không rõ");
        }
        Block feet = loc.getBlock();
        double base;
        StringBuilder summary = new StringBuilder();

        if (world.getEnvironment() == World.Environment.NETHER) {
            base = cfg.getDouble("nether-base", 82.0);
            summary.append("Nether");
        } else if (world.getEnvironment() == World.Environment.THE_END) {
            base = cfg.getDouble("end-base", 36.0);
            summary.append("End");
        } else {
            // Minecraft biome temperature ranges roughly -0.7 (frozen) to 2.0 (desert)
            double biomeTemp = feet.getTemperature();
            base = 34.0 + biomeTemp * 22.0;
            summary.append(LocationUtil.biomeKey(feet.getBiome()));
        }

        double delta = 0.0;
        // Time of day (only outdoors in Overworld)
        byte skyLight = feet.getLightFromSky();
        if (world.getEnvironment() == World.Environment.NORMAL) {
            boolean night = LocationUtil.isNight(world);
            if (skyLight >= 12) {
                delta += night ? cfg.getDouble("night-offset", -8.0) : cfg.getDouble("day-offset", 5.0);
            } else if (skyLight <= 3 && feet.getY() < 50) {
                // Deep cave stabilizes toward cool
                delta += cfg.getDouble("cave-offset", -6.0);
                summary.append("+hang");
            }

            if (world.hasStorm() && skyLight >= 12) {
                double biomeTemp = feet.getTemperature();
                delta += biomeTemp < 0.15
                        ? cfg.getDouble("snow-storm-offset", -10.0)
                        : cfg.getDouble("rain-offset", -5.0);
                summary.append("+mưa");
            }

            int seaLevel = world.getSeaLevel();
            if (feet.getY() > seaLevel + 30) {
                double altPenalty = ((feet.getY() - (seaLevel + 30)) / 10.0) * cfg.getDouble("altitude-per-10-blocks", -1.2);
                delta += Math.max(-18.0, altPenalty);
            }
        }

        // Immersion
        if (player.isInPowderedSnow()) {
            delta -= 22.0;
            summary.append("+tuyếtbột");
        } else if (player.isInWater()) {
            delta += base > 55 ? -14.0 : -10.0;
            summary.append("+nước");
        } else if (player.isInRain()) {
            delta -= 5.0;
        }

        // Nearby heat / cold blocks (small cubic scan)
        int radius = Numbers.clamp(cfg.getInt("block-scan-radius", 3), 1, 5);
        double thermal = scanThermalBlocks(world, feet.getX(), feet.getY(), feet.getZ(), radius);
        if (Math.abs(thermal) > 0.1) {
            delta += thermal;
            summary.append(thermal > 0 ? "+nhiệt" : "+lạnh");
        }

        // Armor insulation / cooling
        double[] gear = armorModifiers(player);
        double insulation = gear[0];
        double cooling = gear[1];

        double rawTarget = base + delta + worldOffset + tempBuff;
        // Insulation reduces cold penalty; cooling reduces heat penalty
        if (rawTarget < 50.0 && insulation > 0) {
            rawTarget = Math.min(50.0, rawTarget + insulation);
        } else if (rawTarget > 50.0 && cooling > 0) {
            rawTarget = Math.max(50.0, rawTarget - cooling);
        }

        return new Result(Numbers.clamp(rawTarget, 0.0, 100.0), summary.toString());
    }

    private double scanThermalBlocks(World world, int cx, int cy, int cz, int r) {
        double maxHeat = 0.0;
        double maxCold = 0.0;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    Material type = world.getBlockAt(cx + dx, cy + dy, cz + dz).getType();
                    if (type.isAir() || type == Material.STONE || type == Material.DEEPSLATE
                            || type == Material.DIRT || type == Material.GRASS_BLOCK || type == Material.WATER) {
                        continue;
                    }
                    double dist = Math.max(1.0, Math.sqrt(dx * dx + dy * dy + dz * dz));
                    if (HOT_STRONG.contains(type)) {
                        maxHeat = Math.max(maxHeat, 28.0 / dist);
                    } else if (HOT_MEDIUM.contains(type)) {
                        maxHeat = Math.max(maxHeat, 18.0 / dist);
                    } else if (COLD_STRONG.contains(type)) {
                        maxCold = Math.max(maxCold, 20.0 / dist);
                    } else if (COLD_MEDIUM.contains(type)) {
                        maxCold = Math.max(maxCold, 12.0 / dist);
                    }
                }
            }
        }
        return maxHeat - maxCold;
    }

    private double[] armorModifiers(Player player) {
        double insulation = 0.0;
        double cooling = 0.0;
        PlayerInventory inv = player.getInventory();
        for (ItemStack armor : inv.getArmorContents()) {
            if (armor == null || armor.getType().isAir()) {
                continue;
            }
            CustomItem custom = plugin.items().resolve(armor).orElse(null);
            if (custom != null) {
                insulation += custom.insulation();
                cooling += custom.cooling();
                continue;
            }
            // Vanilla leather armor naturally insulates against cold
            switch (armor.getType()) {
                case LEATHER_HELMET, LEATHER_BOOTS -> insulation += 2.5;
                case LEATHER_CHESTPLATE -> insulation += 4.5;
                case LEATHER_LEGGINGS -> insulation += 3.5;
                default -> {
                }
            }
        }
        return new double[]{insulation, cooling};
    }
}
