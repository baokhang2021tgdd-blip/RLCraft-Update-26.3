package dev.rlcraft.extreme.data.storage;

import dev.rlcraft.extreme.data.ProfileSnapshot;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Fallback YAML backend used when {@code storage.type: yaml} or when SQLite fails to open
 * and {@code storage.fallback-to-yaml: true}.
 */
public final class YamlDataStore implements DataStore {

    private final Path dataDir;
    private final Path playersDir;
    private final Path stateFile;
    private final boolean fallback;

    public YamlDataStore(Path dataDir, boolean fallback) {
        this.dataDir = dataDir;
        this.playersDir = dataDir.resolve("players");
        this.stateFile = dataDir.resolve("runtime-state.yml");
        this.fallback = fallback;
    }

    @Override
    public String describe() {
        return fallback ? "YAML (dự phòng sau lỗi SQLite)" : "YAML";
    }

    @Override
    public void open() throws IOException {
        Files.createDirectories(playersDir);
        if (!Files.exists(stateFile)) {
            Files.writeString(stateFile, "", StandardCharsets.UTF_8);
        }
    }

    @Override
    public Optional<ProfileSnapshot> loadProfile(UUID uuid) throws IOException {
        Path file = playersDir.resolve(uuid + ".yml");
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        YamlConfiguration y = read(file);
        return Optional.of(new ProfileSnapshot(
                uuid,
                y.getString("last-name", ""),
                y.getDouble("temperature", 50.0),
                y.getDouble("thirst", 20.0),
                y.getDouble("fatigue", 0.0),
                y.getDouble("temp-buff-amount", 0.0),
                y.getInt("temp-buff-ticks", 0),
                ProfileSnapshot.decodeConditions(y.getString("conditions", "")),
                ProfileSnapshot.decodeSkills(y.getString("skill-xp", "")),
                ProfileSnapshot.decodeBodyParts(y.getString("body-parts", "")),
                y.getBoolean("scoreboard-enabled", true),
                y.getBoolean("actionbar-enabled", true),
                y.getLong("updated-at", 0L)
        ));
    }

    @Override
    public void saveProfile(ProfileSnapshot s) throws IOException {
        YamlConfiguration y = new YamlConfiguration();
        y.set("last-name", s.lastName());
        y.set("temperature", s.temperature());
        y.set("thirst", s.thirst());
        y.set("fatigue", s.fatigue());
        y.set("temp-buff-amount", s.tempBuffAmount());
        y.set("temp-buff-ticks", s.tempBuffTicks());
        y.set("conditions", ProfileSnapshot.encodeConditions(s.conditions()));
        y.set("skill-xp", ProfileSnapshot.encodeSkills(s.skillXp()));
        y.set("body-parts", ProfileSnapshot.encodeBodyParts(s.bodyParts()));
        y.set("scoreboard-enabled", s.scoreboardEnabled());
        y.set("actionbar-enabled", s.actionBarEnabled());
        y.set("updated-at", s.updatedAt());
        Files.writeString(playersDir.resolve(s.uuid() + ".yml"), y.saveToString(), StandardCharsets.UTF_8);
    }

    @Override
    public void saveProfiles(List<ProfileSnapshot> snapshots) throws IOException {
        for (ProfileSnapshot s : snapshots) {
            saveProfile(s);
        }
    }

    @Override
    public Map<String, Long> loadEventCooldowns() throws IOException {
        YamlConfiguration y = read(stateFile);
        Map<String, Long> map = new LinkedHashMap<>();
        ConfigurationSection section = y.getConfigurationSection("events");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                map.put(key, section.getLong(key));
            }
        }
        return map;
    }

    @Override
    public void saveEventCooldown(String eventId, long nextAllowedEpochMs) throws IOException {
        YamlConfiguration y = read(stateFile);
        y.set("events." + eventId, nextAllowedEpochMs);
        Files.writeString(stateFile, y.saveToString(), StandardCharsets.UTF_8);
    }

    @Override
    public List<DungeonRecord> loadDungeons() throws IOException {
        YamlConfiguration y = read(stateFile);
        List<DungeonRecord> list = new ArrayList<>();
        ConfigurationSection section = y.getConfigurationSection("dungeons");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                ConfigurationSection d = section.getConfigurationSection(id);
                if (d == null) {
                    continue;
                }
                list.add(new DungeonRecord(id, d.getString("template", ""), d.getString("world", ""),
                        d.getInt("x"), d.getInt("y"), d.getInt("z"), d.getLong("created-at")));
            }
        }
        return list;
    }

    @Override
    public void saveDungeon(DungeonRecord r) throws IOException {
        YamlConfiguration y = read(stateFile);
        String base = "dungeons." + r.id() + ".";
        y.set(base + "template", r.templateId());
        y.set(base + "world", r.world());
        y.set(base + "x", r.x());
        y.set(base + "y", r.y());
        y.set(base + "z", r.z());
        y.set(base + "created-at", r.createdAt());
        Files.writeString(stateFile, y.saveToString(), StandardCharsets.UTF_8);
    }

    @Override
    public void deleteDungeon(String id) throws IOException {
        YamlConfiguration y = read(stateFile);
        y.set("dungeons." + id, null);
        Files.writeString(stateFile, y.saveToString(), StandardCharsets.UTF_8);
    }

    private YamlConfiguration read(Path file) throws IOException {
        YamlConfiguration y = new YamlConfiguration();
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                y.load(reader);
            } catch (Exception e) {
                throw new IOException("Lỗi đọc file YAML " + file.getFileName() + ": " + e.getMessage(), e);
            }
        }
        return y;
    }

    @Override
    public void close() {
        // Nothing to hold open.
    }
}
