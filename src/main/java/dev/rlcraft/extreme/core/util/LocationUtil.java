package dev.rlcraft.extreme.core.util;

import org.bukkit.Location;
import org.bukkit.World;

import java.util.Locale;

/** Coordinate formatting and world helpers that never force-load chunks. */
public final class LocationUtil {

    private LocationUtil() {
    }

    public static String shortCoords(Location loc) {
        if (loc == null || loc.getWorld() == null) {
            return "?";
        }
        return loc.getWorld().getName() + " (" + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ() + ")";
    }

    public static boolean isChunkLoaded(Location loc) {
        if (loc == null || loc.getWorld() == null) {
            return false;
        }
        return loc.getWorld().isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4);
    }

    /** Computes the vanilla 0..7 moon phase from world full time (World#getMoonPhase was removed in 26.3). */
    public static int moonPhase(World world) {
        if (world == null) {
            return 0;
        }
        long day = Math.floorDiv(world.getFullTime(), 24000L);
        return (int) Math.floorMod(day, 8L);
    }

    public static boolean isNight(World world) {
        if (world == null) {
            return false;
        }
        long t = world.getTime();
        return t >= 13000L && t <= 23000L;
    }

    public static String biomeKey(org.bukkit.block.Biome biome) {
        if (biome == null) {
            return "unknown";
        }
        return biome.getKey().getKey().toLowerCase(Locale.ROOT);
    }
}
