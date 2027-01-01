package dev.rlcraft.extreme.data;

import dev.rlcraft.extreme.data.migration.MigrationRunner;
import dev.rlcraft.extreme.data.migration.Migrations;
import dev.rlcraft.extreme.data.storage.DataStore;
import dev.rlcraft.extreme.data.storage.SqliteDataStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class SqliteStorageTest {

    private static final Logger LOG = Logger.getLogger("RLCraftTest");

    @Test
    void createsSchemaAndPersistsRoundTrip(@TempDir Path dir) throws Exception {
        Path db = dir.resolve("data.db");
        try (SqliteDataStore store = new SqliteDataStore(db, LOG)) {
            store.open();
            assertTrue(Files.exists(db));

            UUID id = UUID.randomUUID();
            ProfileSnapshot snap = new ProfileSnapshot(
                    id, "NguyễnTest", 68.5, 11.25, 42.0, -8.0, 90,
                    Map.of("BLEEDING", new ProfileSnapshot.ConditionEntry(2, 45),
                            "INFECTION", new ProfileSnapshot.ConditionEntry(1, 120)),
                    Map.of("COMBAT", 345.5, "MINING", 88.0),
                    false, true, 123456789L
            );
            store.saveProfile(snap);

            Optional<ProfileSnapshot> loadedOpt = store.loadProfile(id);
            assertTrue(loadedOpt.isPresent());
            ProfileSnapshot loaded = loadedOpt.get();
            assertEquals("NguyễnTest", loaded.lastName());
            assertEquals(68.5, loaded.temperature(), 0.001);
            assertEquals(11.25, loaded.thirst(), 0.001);
            assertEquals(42.0, loaded.fatigue(), 0.001);
            assertEquals(2, loaded.conditions().get("BLEEDING").level());
            assertEquals(120, loaded.conditions().get("INFECTION").remainingSeconds());
            assertEquals(345.5, loaded.skillXp().get("COMBAT"), 0.001);
            assertFalse(loaded.scoreboardEnabled());
            assertTrue(loaded.actionBarEnabled());

            store.saveEventCooldown("blood_moon", 9999L);
            assertEquals(9999L, store.loadEventCooldowns().get("blood_moon"));

            store.saveDungeon(new DataStore.DungeonRecord("d1", "crypt", "world", 100, 30, -50, 777L));
            List<DataStore.DungeonRecord> dungeons = store.loadDungeons();
            assertEquals(1, dungeons.size());
            assertEquals("crypt", dungeons.getFirst().templateId());
            store.deleteDungeon("d1");
            assertTrue(store.loadDungeons().isEmpty());
        }
    }

    @Test
    void migratesV1ToV3WithBackupAndPreservesSkillXp(@TempDir Path dir) throws Exception {
        Path db = dir.resolve("migrate.db");
        UUID playerId = UUID.randomUUID();
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db)) {
            MigrationRunner onlyV1 = new MigrationRunner(List.of(Migrations.all().getFirst()), LOG);
            assertEquals(1, onlyV1.run(c, db));
            try (Statement st = c.createStatement()) {
                st.executeUpdate("INSERT INTO rlc_players (uuid, last_name, skill_xp) VALUES ('"
                        + playerId + "', 'Legacy', 'COMBAT:150.0;MINING:40.0')");
            }
        }
        try (SqliteDataStore store = new SqliteDataStore(db, LOG)) {
            store.open();
            assertTrue(store.describe().contains("schema v3"));
            assertTrue(Files.exists(dir.resolve("migrate.db.bak-v1")));
            ProfileSnapshot loaded = store.loadProfile(playerId).orElseThrow();
            assertEquals(150.0, loaded.skillXp().get("ATTACK"), 0.001);
            assertNull(loaded.skillXp().get("COMBAT"));
            assertEquals(40.0, loaded.skillXp().get("MINING"), 0.001);
        }
    }

    @Test
    void rejectsNewerSchemaVersion(@TempDir Path dir) throws Exception {
        Path db = dir.resolve("future.db");
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db);
             Statement st = c.createStatement()) {
            st.executeUpdate("CREATE TABLE rlc_schema_version(version INTEGER PRIMARY KEY, description TEXT NOT NULL, applied_at INTEGER NOT NULL)");
            st.executeUpdate("INSERT INTO rlc_schema_version VALUES (99, 'future', 0)");
        }
        try (SqliteDataStore store = new SqliteDataStore(db, LOG)) {
            assertThrows(IllegalStateException.class, store::open);
        }
    }
}
