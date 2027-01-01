package dev.rlcraft.extreme.data;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Immutable representation of a player's persisted data, passed across threads to storage. */
public record ProfileSnapshot(
        UUID uuid,
        String lastName,
        double temperature,
        double thirst,
        double fatigue,
        double tempBuffAmount,
        int tempBuffTicks,
        Map<String, ConditionEntry> conditions,
        Map<String, Double> skillXp,
        Map<String, Double> bodyParts,
        boolean scoreboardEnabled,
        boolean actionBarEnabled,
        long updatedAt
) {
    /** Backwards-compatible constructor for tests/callers without explicit bodyParts. */
    public ProfileSnapshot(
            UUID uuid,
            String lastName,
            double temperature,
            double thirst,
            double fatigue,
            double tempBuffAmount,
            int tempBuffTicks,
            Map<String, ConditionEntry> conditions,
            Map<String, Double> skillXp,
            boolean scoreboardEnabled,
            boolean actionBarEnabled,
            long updatedAt
    ) {
        this(uuid, lastName, temperature, thirst, fatigue, tempBuffAmount, tempBuffTicks,
                conditions, skillXp, Map.of(), scoreboardEnabled, actionBarEnabled, updatedAt);
    }

    public record ConditionEntry(int level, int remainingSeconds) {
    }

    public static String encodeConditions(Map<String, ConditionEntry> map) {
        if (map == null || map.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, ConditionEntry> e : map.entrySet()) {
            if (!sb.isEmpty()) {
                sb.append(';');
            }
            sb.append(e.getKey()).append(':').append(e.getValue().level()).append(':').append(e.getValue().remainingSeconds());
        }
        return sb.toString();
    }

    public static Map<String, ConditionEntry> decodeConditions(String raw) {
        Map<String, ConditionEntry> map = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) {
            return map;
        }
        for (String part : raw.split(";")) {
            String[] tokens = part.split(":");
            if (tokens.length == 3) {
                try {
                    int level = Integer.parseInt(tokens[1]);
                    int secs = Integer.parseInt(tokens[2]);
                    if (secs > 0) {
                        map.put(tokens[0], new ConditionEntry(level, secs));
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return map;
    }

    public static String encodeSkills(Map<String, Double> map) {
        if (map == null || map.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Double> e : map.entrySet()) {
            if (!sb.isEmpty()) {
                sb.append(';');
            }
            sb.append(e.getKey()).append(':').append(e.getValue());
        }
        return sb.toString();
    }

    public static Map<String, Double> decodeSkills(String raw) {
        Map<String, Double> map = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) {
            return map;
        }
        for (String part : raw.split(";")) {
            String[] tokens = part.split(":");
            if (tokens.length == 2) {
                try {
                    double value = Double.parseDouble(tokens[1]);
                    if (value >= 0) {
                        map.put(tokens[0], value);
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return map;
    }

    public static String encodeBodyParts(Map<String, Double> map) {
        return encodeSkills(map);
    }

    public static Map<String, Double> decodeBodyParts(String raw) {
        return decodeSkills(raw);
    }
}
