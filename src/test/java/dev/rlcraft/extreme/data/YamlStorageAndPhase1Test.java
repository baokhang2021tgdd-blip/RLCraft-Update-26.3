package dev.rlcraft.extreme.data;

import dev.rlcraft.extreme.data.storage.YamlDataStore;
import dev.rlcraft.extreme.progression.SkillType;
import dev.rlcraft.extreme.survival.temperature.Season;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class YamlStorageAndPhase1Test {

    @Test
    void yamlDataStorePersistsAllEightBodyParts(@TempDir Path dir) throws Exception {
        try (YamlDataStore store = new YamlDataStore(dir, false)) {
            store.open();
            UUID id = UUID.randomUUID();
            Map<String, Double> parts = Map.of(
                    "HEAD", 2.5, "BODY", 4.0,
                    "LEFT_ARM", 3.0, "RIGHT_ARM", 3.5,
                    "LEFT_LEG", 2.0, "RIGHT_LEG", 1.0,
                    "LEFT_FOOT", 0.5, "RIGHT_FOOT", 4.0
            );
            ProfileSnapshot snap = new ProfileSnapshot(
                    id, "YamlUser", 55.0, 14.0, 20.0, 0.0, 0,
                    Map.of("PARASITES", new ProfileSnapshot.ConditionEntry(1, 60)),
                    Map.of("ATTACK", 120.0, "FARMING", 30.0),
                    parts,
                    false, true, 999L
            );
            store.saveProfile(snap);

            ProfileSnapshot loaded = store.loadProfile(id).orElseThrow();
            assertEquals(8, loaded.bodyParts().size());
            assertEquals(2.5, loaded.bodyParts().get("HEAD"), 0.001);
            assertEquals(0.5, loaded.bodyParts().get("LEFT_FOOT"), 0.001);
            assertEquals(120.0, loaded.skillXp().get("ATTACK"), 0.001);
            assertEquals(30.0, loaded.skillXp().get("FARMING"), 0.001);
            assertEquals(60, loaded.conditions().get("PARASITES").remainingSeconds());
        }
    }

    @Test
    void skillTypeHasEightSkillsAndParsesLegacyCombat() {
        assertEquals(8, SkillType.values().length);
        assertSame(SkillType.ATTACK, SkillType.parse("COMBAT"));
        assertSame(SkillType.ATTACK, SkillType.parse("attack"));
        assertSame(SkillType.FARMING, SkillType.parse("FARMING"));
        assertSame(SkillType.BUILDING, SkillType.parse("BUILDING"));
        assertSame(SkillType.AGILITY, SkillType.parse("AGILITY"));
    }

    @Test
    void seasonCyclesDeterministically() {
        assertSame(Season.SPRING, Season.ofDay(0, 24));
        assertSame(Season.SUMMER, Season.ofDay(24, 24));
        assertSame(Season.AUTUMN, Season.ofDay(48, 24));
        assertSame(Season.WINTER, Season.ofDay(72, 24));
        assertSame(Season.SPRING, Season.ofDay(96, 24));
    }
}
