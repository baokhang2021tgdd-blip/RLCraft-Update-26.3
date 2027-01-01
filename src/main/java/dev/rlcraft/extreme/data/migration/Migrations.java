package dev.rlcraft.extreme.data.migration;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/** Registry of all schema migrations in order. Never edit a released migration; append a new one. */
public final class Migrations {

    private Migrations() {
    }

    public static List<Migration> all() {
        return List.of(
                new V1InitialSchema(),
                new V2DungeonAndPreferences(),
                new V3FirstAidAndReskillablePrep()
        );
    }

    private static final class V1InitialSchema implements Migration {
        @Override
        public int version() {
            return 1;
        }

        @Override
        public String description() {
            return "Khởi tạo bảng người chơi (rlc_players) và trạng thái sự kiện (rlc_event_state)";
        }

        @Override
        public void apply(Connection c) throws SQLException {
            try (Statement st = c.createStatement()) {
                st.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS rlc_players (
                            uuid TEXT PRIMARY KEY,
                            last_name TEXT NOT NULL DEFAULT '',
                            temperature REAL NOT NULL DEFAULT 50.0,
                            thirst REAL NOT NULL DEFAULT 20.0,
                            fatigue REAL NOT NULL DEFAULT 0.0,
                            temp_buff_amount REAL NOT NULL DEFAULT 0.0,
                            temp_buff_ticks INTEGER NOT NULL DEFAULT 0,
                            conditions TEXT NOT NULL DEFAULT '',
                            skill_xp TEXT NOT NULL DEFAULT '',
                            updated_at INTEGER NOT NULL DEFAULT 0
                        )
                        """);
                st.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS rlc_event_state (
                            event_id TEXT PRIMARY KEY,
                            next_allowed_at INTEGER NOT NULL DEFAULT 0
                        )
                        """);
            }
        }
    }

    private static final class V2DungeonAndPreferences implements Migration {
        @Override
        public int version() {
            return 2;
        }

        @Override
        public String description() {
            return "Thêm tuỳ chọn UI cho người chơi và bảng dungeon đã đặt (rlc_dungeons)";
        }

        @Override
        public void apply(Connection c) throws SQLException {
            try (Statement st = c.createStatement()) {
                st.executeUpdate("ALTER TABLE rlc_players ADD COLUMN scoreboard_enabled INTEGER NOT NULL DEFAULT 1");
                st.executeUpdate("ALTER TABLE rlc_players ADD COLUMN actionbar_enabled INTEGER NOT NULL DEFAULT 1");
                st.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS rlc_dungeons (
                            id TEXT PRIMARY KEY,
                            template_id TEXT NOT NULL,
                            world TEXT NOT NULL,
                            x INTEGER NOT NULL,
                            y INTEGER NOT NULL,
                            z INTEGER NOT NULL,
                            created_at INTEGER NOT NULL
                        )
                        """);
                st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_rlc_dungeons_world ON rlc_dungeons(world)");
            }
        }
    }

    private static final class V3FirstAidAndReskillablePrep implements Migration {
        @Override
        public int version() {
            return 3;
        }

        @Override
        public String description() {
            return "Thêm HP 8 vùng cơ thể (First Aid), bảng traits/perks, và migrate an toàn kỹ năng COMBAT -> ATTACK";
        }

        @Override
        public void apply(Connection c) throws SQLException {
            try (Statement st = c.createStatement()) {
                st.executeUpdate("ALTER TABLE rlc_players ADD COLUMN body_parts TEXT NOT NULL DEFAULT ''");
                st.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS rlc_player_traits (
                            uuid TEXT NOT NULL,
                            trait_id TEXT NOT NULL,
                            enabled INTEGER NOT NULL DEFAULT 1,
                            unlocked_at INTEGER NOT NULL DEFAULT 0,
                            PRIMARY KEY (uuid, trait_id)
                        )
                        """);
                st.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS rlc_player_perks (
                            uuid TEXT NOT NULL,
                            perk_id TEXT NOT NULL,
                            level INTEGER NOT NULL DEFAULT 0,
                            updated_at INTEGER NOT NULL DEFAULT 0,
                            PRIMARY KEY (uuid, perk_id)
                        )
                        """);
                // Lossless rename of legacy COMBAT skill key -> ATTACK inside serialized skill_xp.
                try (java.sql.ResultSet rs = st.executeQuery("SELECT uuid, skill_xp FROM rlc_players WHERE skill_xp LIKE '%COMBAT:%'");
                     java.sql.PreparedStatement upd = c.prepareStatement("UPDATE rlc_players SET skill_xp = ? WHERE uuid = ?")) {
                    while (rs.next()) {
                        String uuid = rs.getString("uuid");
                        String raw = rs.getString("skill_xp");
                        if (raw == null || raw.isBlank()) continue;
                        java.util.Map<String, Double> skills = dev.rlcraft.extreme.data.ProfileSnapshot.decodeSkills(raw);
                        Double combatXp = skills.remove("COMBAT");
                        if (combatXp != null) {
                            if (combatXp > 0.0) {
                                skills.merge("ATTACK", combatXp, Double::sum);
                            } else {
                                skills.putIfAbsent("ATTACK", 0.0);
                            }
                            upd.setString(1, dev.rlcraft.extreme.data.ProfileSnapshot.encodeSkills(skills));
                            upd.setString(2, uuid);
                            upd.addBatch();
                        }
                    }
                    upd.executeBatch();
                }
            }
        }
    }
}
