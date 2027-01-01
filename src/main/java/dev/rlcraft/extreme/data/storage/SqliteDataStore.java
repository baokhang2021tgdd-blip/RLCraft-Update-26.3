package dev.rlcraft.extreme.data.storage;

import dev.rlcraft.extreme.data.ProfileSnapshot;
import dev.rlcraft.extreme.data.migration.MigrationRunner;
import dev.rlcraft.extreme.data.migration.Migrations;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * SQLite backend. Paper 26.3 ships {@code org.xerial:sqlite-jdbc:3.49.1.0} inside the server runtime,
 * so no extra JAR needs to be shaded. All methods must run on the single {@link DatabaseExecutor} thread.
 */
public final class SqliteDataStore implements DataStore {

    private final Path dbFile;
    private final Logger logger;
    private Connection connection;
    private int schemaVersion;

    public SqliteDataStore(Path dbFile, Logger logger) {
        this.dbFile = dbFile;
        this.logger = logger;
    }

    @Override
    public String describe() {
        return "SQLite (" + dbFile.getFileName() + ", schema v" + schemaVersion + ")";
    }

    @Override
    public void open() throws SQLException, IOException {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new SQLException("Thiếu driver SQLite (org.sqlite.JDBC). Hãy kiểm tra phiên bản Paper hoặc chuyển storage.type sang 'yaml'.", e);
        }

        Path parent = dbFile.getParent();
        if (parent != null && !Files.exists(parent)) {
            Files.createDirectories(parent);
        }

        String url = "jdbc:sqlite:" + dbFile.toAbsolutePath();
        connection = DriverManager.getConnection(url);
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA journal_mode=WAL");
            st.execute("PRAGMA synchronous=NORMAL");
            st.execute("PRAGMA busy_timeout=5000");
            st.execute("PRAGMA foreign_keys=ON");
        }

        MigrationRunner runner = new MigrationRunner(Migrations.all(), logger);
        schemaVersion = runner.run(connection, dbFile);
    }

    @Override
    public Optional<ProfileSnapshot> loadProfile(UUID uuid) throws SQLException {
        ensureOpen();
        String sql = """
                SELECT last_name, temperature, thirst, fatigue, temp_buff_amount, temp_buff_ticks,
                       conditions, skill_xp, body_parts, scoreboard_enabled, actionbar_enabled, updated_at
                FROM rlc_players WHERE uuid = ?
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new ProfileSnapshot(
                        uuid,
                        rs.getString("last_name"),
                        rs.getDouble("temperature"),
                        rs.getDouble("thirst"),
                        rs.getDouble("fatigue"),
                        rs.getDouble("temp_buff_amount"),
                        rs.getInt("temp_buff_ticks"),
                        ProfileSnapshot.decodeConditions(rs.getString("conditions")),
                        ProfileSnapshot.decodeSkills(rs.getString("skill_xp")),
                        ProfileSnapshot.decodeBodyParts(rs.getString("body_parts")),
                        rs.getInt("scoreboard_enabled") != 0,
                        rs.getInt("actionbar_enabled") != 0,
                        rs.getLong("updated_at")
                ));
            }
        }
    }

    @Override
    public void saveProfile(ProfileSnapshot s) throws SQLException {
        ensureOpen();
        try (PreparedStatement ps = connection.prepareStatement(UPSERT_PLAYER)) {
            bindPlayer(ps, s);
            ps.executeUpdate();
        }
    }

    @Override
    public void saveProfiles(List<ProfileSnapshot> snapshots) throws SQLException {
        if (snapshots == null || snapshots.isEmpty()) {
            return;
        }
        ensureOpen();
        boolean prevAuto = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try (PreparedStatement ps = connection.prepareStatement(UPSERT_PLAYER)) {
            for (ProfileSnapshot s : snapshots) {
                bindPlayer(ps, s);
                ps.addBatch();
            }
            ps.executeBatch();
            connection.commit();
        } catch (SQLException e) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {
            }
            throw e;
        } finally {
            connection.setAutoCommit(prevAuto);
        }
    }

    private static final String UPSERT_PLAYER = """
            INSERT INTO rlc_players (
                uuid, last_name, temperature, thirst, fatigue, temp_buff_amount, temp_buff_ticks,
                conditions, skill_xp, body_parts, scoreboard_enabled, actionbar_enabled, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(uuid) DO UPDATE SET
                last_name = excluded.last_name,
                temperature = excluded.temperature,
                thirst = excluded.thirst,
                fatigue = excluded.fatigue,
                temp_buff_amount = excluded.temp_buff_amount,
                temp_buff_ticks = excluded.temp_buff_ticks,
                conditions = excluded.conditions,
                skill_xp = excluded.skill_xp,
                body_parts = excluded.body_parts,
                scoreboard_enabled = excluded.scoreboard_enabled,
                actionbar_enabled = excluded.actionbar_enabled,
                updated_at = excluded.updated_at
            """;

    private static void bindPlayer(PreparedStatement ps, ProfileSnapshot s) throws SQLException {
        ps.setString(1, s.uuid().toString());
        ps.setString(2, s.lastName());
        ps.setDouble(3, s.temperature());
        ps.setDouble(4, s.thirst());
        ps.setDouble(5, s.fatigue());
        ps.setDouble(6, s.tempBuffAmount());
        ps.setInt(7, s.tempBuffTicks());
        ps.setString(8, ProfileSnapshot.encodeConditions(s.conditions()));
        ps.setString(9, ProfileSnapshot.encodeSkills(s.skillXp()));
        ps.setString(10, ProfileSnapshot.encodeBodyParts(s.bodyParts()));
        ps.setInt(11, s.scoreboardEnabled() ? 1 : 0);
        ps.setInt(12, s.actionBarEnabled() ? 1 : 0);
        ps.setLong(13, s.updatedAt());
    }

    @Override
    public Map<String, Long> loadEventCooldowns() throws SQLException {
        ensureOpen();
        Map<String, Long> result = new LinkedHashMap<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT event_id, next_allowed_at FROM rlc_event_state")) {
            while (rs.next()) {
                result.put(rs.getString("event_id"), rs.getLong("next_allowed_at"));
            }
        }
        return result;
    }

    @Override
    public void saveEventCooldown(String eventId, long nextAllowedEpochMs) throws SQLException {
        ensureOpen();
        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO rlc_event_state(event_id, next_allowed_at) VALUES (?, ?)
                ON CONFLICT(event_id) DO UPDATE SET next_allowed_at = excluded.next_allowed_at
                """)) {
            ps.setString(1, eventId);
            ps.setLong(2, nextAllowedEpochMs);
            ps.executeUpdate();
        }
    }

    @Override
    public List<DungeonRecord> loadDungeons() throws SQLException {
        ensureOpen();
        List<DungeonRecord> list = new ArrayList<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, template_id, world, x, y, z, created_at FROM rlc_dungeons")) {
            while (rs.next()) {
                list.add(new DungeonRecord(
                        rs.getString("id"),
                        rs.getString("template_id"),
                        rs.getString("world"),
                        rs.getInt("x"),
                        rs.getInt("y"),
                        rs.getInt("z"),
                        rs.getLong("created_at")
                ));
            }
        }
        return list;
    }

    @Override
    public void saveDungeon(DungeonRecord r) throws SQLException {
        ensureOpen();
        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO rlc_dungeons(id, template_id, world, x, y, z, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    template_id = excluded.template_id,
                    world = excluded.world,
                    x = excluded.x,
                    y = excluded.y,
                    z = excluded.z,
                    created_at = excluded.created_at
                """)) {
            ps.setString(1, r.id());
            ps.setString(2, r.templateId());
            ps.setString(3, r.world());
            ps.setInt(4, r.x());
            ps.setInt(5, r.y());
            ps.setInt(6, r.z());
            ps.setLong(7, r.createdAt());
            ps.executeUpdate();
        }
    }

    @Override
    public void deleteDungeon(String id) throws SQLException {
        ensureOpen();
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM rlc_dungeons WHERE id = ?")) {
            ps.setString(1, id);
            ps.executeUpdate();
        }
    }

    private void ensureOpen() throws SQLException {
        if (connection == null || connection.isClosed()) {
            throw new SQLException("Kết nối SQLite chưa mở hoặc đã đóng.");
        }
    }

    @Override
    public void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
            }
            connection = null;
        }
    }
}
