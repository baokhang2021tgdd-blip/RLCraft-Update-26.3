package dev.rlcraft.extreme.data.storage;

import dev.rlcraft.extreme.data.ProfileSnapshot;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Persistence backend contract. All methods may block and must be invoked off the main thread. */
public interface DataStore extends AutoCloseable {

    String describe();

    void open() throws Exception;

    Optional<ProfileSnapshot> loadProfile(UUID uuid) throws Exception;

    void saveProfile(ProfileSnapshot snapshot) throws Exception;

    void saveProfiles(List<ProfileSnapshot> snapshots) throws Exception;

    Map<String, Long> loadEventCooldowns() throws Exception;

    void saveEventCooldown(String eventId, long nextAllowedEpochMs) throws Exception;

    record DungeonRecord(String id, String templateId, String world, int x, int y, int z, long createdAt) {
    }

    List<DungeonRecord> loadDungeons() throws Exception;

    void saveDungeon(DungeonRecord record) throws Exception;

    void deleteDungeon(String id) throws Exception;

    @Override
    void close();
}
