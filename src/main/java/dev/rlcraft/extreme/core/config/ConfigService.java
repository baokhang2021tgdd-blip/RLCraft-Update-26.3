package dev.rlcraft.extreme.core.config;

import dev.rlcraft.extreme.RLCraftPlugin;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Loads all YAML files as UTF-8.
 * <ul>
 *     <li>Default files are copied from the JAR <b>only if missing</b> - admin files are never overwritten.</li>
 *     <li>{@code config.yml} / {@code messages.yml} get in-memory defaults from the JAR so new keys work
 *     after an update without touching the admin's file.</li>
 *     <li>Content files (mobs/items/structures) intentionally get no defaults: what the admin deletes stays deleted.</li>
 * </ul>
 */
public final class ConfigService {

    public static final String MAIN = "config.yml";
    public static final String MESSAGES = "messages.yml";
    public static final String MOBS = "mobs.yml";
    public static final String ITEMS = "items.yml";
    public static final String STRUCTURES = "structures.yml";
    private static final List<String> FILES = List.of(MAIN, MESSAGES, MOBS, ITEMS, STRUCTURES);
    private static final Set<String> WITH_DEFAULTS = Set.of(MAIN, MESSAGES);

    private final RLCraftPlugin plugin;
    private volatile ConfigBundle bundle;

    public ConfigService(RLCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public void loadInitial() throws ConfigLoadException {
        File folder = plugin.getDataFolder();
        if (!folder.exists() && !folder.mkdirs()) {
            throw new ConfigLoadException("plugins/" + plugin.getName(), "không tạo được thư mục dữ liệu", null);
        }
        for (String name : FILES) {
            File file = new File(folder, name);
            if (!file.exists()) {
                plugin.saveResource(name, false);
                plugin.getLogger().info("Đã tạo file mặc định " + name);
            }
        }
        bundle = loadAll();
        checkVersions(bundle);
    }

    /** Parses everything into a new bundle; the previous bundle stays active if anything fails. */
    public ConfigBundle reload() throws ConfigLoadException {
        ConfigBundle fresh = loadAll();
        checkVersions(fresh);
        bundle = fresh;
        return fresh;
    }

    public ConfigBundle bundle() {
        return bundle;
    }

    private ConfigBundle loadAll() throws ConfigLoadException {
        return new ConfigBundle(load(MAIN), load(MESSAGES), load(MOBS), load(ITEMS), load(STRUCTURES),
                System.currentTimeMillis());
    }

    private YamlConfiguration load(String name) throws ConfigLoadException {
        File file = new File(plugin.getDataFolder(), name);
        YamlConfiguration yaml = new YamlConfiguration();
        if (file.exists()) {
            try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
                yaml.load(reader);
            } catch (InvalidConfigurationException e) {
                throw new ConfigLoadException(name, "lỗi cú pháp YAML - " + firstLine(e.getMessage()), e);
            } catch (IOException e) {
                throw new ConfigLoadException(name, "không đọc được file (UTF-8) - " + e.getMessage(), e);
            }
        } else {
            plugin.getLogger().warning(name + " không tồn tại, dùng giá trị mặc định trong JAR.");
        }
        if (WITH_DEFAULTS.contains(name) || !file.exists()) {
            YamlConfiguration defaults = loadDefault(name);
            if (defaults != null) {
                if (file.exists()) {
                    yaml.setDefaults(defaults);
                } else {
                    return defaults;
                }
            }
        }
        return yaml;
    }

    private YamlConfiguration loadDefault(String name) {
        try (InputStream in = plugin.getResource(name)) {
            if (in == null) {
                return null;
            }
            YamlConfiguration defaults = new YamlConfiguration();
            defaults.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return defaults;
        } catch (IOException | InvalidConfigurationException e) {
            plugin.getLogger().warning("Không đọc được file mặc định trong JAR: " + name + " - " + e.getMessage());
            return null;
        }
    }

    private void checkVersions(ConfigBundle b) {
        warnOutdated(MAIN, b.main());
        warnOutdated(MESSAGES, b.messages());
    }

    private void warnOutdated(String name, YamlConfiguration yaml) {
        if (yaml.getDefaults() == null) {
            return;
        }
        int fileVersion = yaml.getInt("config-version", 0);
        int jarVersion = yaml.getDefaults().getInt("config-version", 0);
        List<String> missing = new ArrayList<>();
        for (String key : yaml.getDefaults().getKeys(true)) {
            if (!yaml.getDefaults().isConfigurationSection(key) && !yaml.contains(key, true)) {
                missing.add(key);
            }
        }
        if (fileVersion < jarVersion || !missing.isEmpty()) {
            plugin.getLogger().warning(name + " (phiên bản " + fileVersion + ", bản mới " + jarVersion + ") thiếu "
                    + missing.size() + " khoá; đang dùng giá trị mặc định cho chúng. File của bạn KHÔNG bị ghi đè.");
            if (!missing.isEmpty()) {
                int shown = Math.min(10, missing.size());
                plugin.getLogger().warning("  Ví dụ: " + String.join(", ", missing.subList(0, shown))
                        + (missing.size() > shown ? ", ..." : ""));
            }
        }
    }

    private static String firstLine(String text) {
        if (text == null) {
            return "không rõ";
        }
        String compact = text.replace('\r', ' ').trim();
        int newline = compact.indexOf('\n');
        String first = newline > 0 ? compact.substring(0, newline) : compact;
        // SnakeYAML includes the position ("line X, column Y") further down; keep it when present.
        int lineIdx = compact.indexOf("line ");
        if (lineIdx > 0 && newline > 0 && lineIdx > newline) {
            int end = compact.indexOf('\n', lineIdx);
            first += " (" + compact.substring(lineIdx, end > 0 ? end : compact.length()).trim() + ")";
        }
        return first;
    }
}
