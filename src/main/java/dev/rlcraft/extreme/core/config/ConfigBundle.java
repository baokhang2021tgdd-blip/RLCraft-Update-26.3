package dev.rlcraft.extreme.core.config;

import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Immutable set of all configuration files loaded together. A reload builds a brand new bundle and only
 * swaps it in when every file parsed successfully.
 */
public record ConfigBundle(
        YamlConfiguration main,
        YamlConfiguration messages,
        YamlConfiguration mobs,
        YamlConfiguration items,
        YamlConfiguration structures,
        long loadedAt
) {
}
