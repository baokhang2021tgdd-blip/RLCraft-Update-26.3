package dev.rlcraft.extreme.core.util;

import java.util.Locale;

/** Small numeric helpers used across survival, progression and UI code. */
public final class Numbers {

    private Numbers() {
    }

    public static double clamp(double value, double min, double max) {
        return value < min ? min : Math.min(value, max);
    }

    public static int clamp(int value, int min, int max) {
        return value < min ? min : Math.min(value, max);
    }

    public static double moveTowards(double current, double target, double maxDelta) {
        double diff = target - current;
        if (Math.abs(diff) <= maxDelta) {
            return target;
        }
        return current + Math.copySign(maxDelta, diff);
    }

    public static String oneDecimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    public static String integer(double value) {
        return String.valueOf((int) Math.round(value));
    }

    public static String formatDuration(long seconds) {
        long s = Math.max(0, seconds);
        long m = s / 60;
        long r = s % 60;
        if (m >= 60) {
            long h = m / 60;
            m %= 60;
            return h + "g " + m + "p";
        }
        return m > 0 ? m + "p " + r + "g" : r + "g";
    }
}
