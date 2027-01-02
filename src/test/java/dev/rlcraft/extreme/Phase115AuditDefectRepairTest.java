package dev.rlcraft.extreme;

import dev.rlcraft.extreme.data.PlayerProfile;
import dev.rlcraft.extreme.data.ProfileSnapshot;
import dev.rlcraft.extreme.data.storage.YamlDataStore;
import dev.rlcraft.extreme.earlygame.RealisticTorchModule;
import dev.rlcraft.extreme.progression.ReskillableMath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Dedicated regression tests for Phase 1.15 audit defect repairs:
 * D14-02 (skill point persistence), D14-03 (transaction-safe matchbox craft),
 * D14-04 (closed/switched inventory safety), and D14-05 (Tag.WOOL bandage recipe).
 */
class Phase115AuditDefectRepairTest {

    // --- D14-02: Skill point award interval & persistence ---

    @Test
    void d14_02_skillPointsAwardAndPersistAcrossRoundTrip(@TempDir Path tempDir) throws Exception {
        UUID id = UUID.randomUUID();
        PlayerProfile profile = new PlayerProfile(id, "Tester");
        assertEquals(0, profile.skillPoints("ATTACK"));

        // Level 1 -> 2 (+1), 2 -> 3 (+0), 3 -> 4 (+1), 31 -> 32 (+1)
        profile.addSkillPoints("ATTACK", ReskillableMath.skillPointsGained(1, 2, 2));
        assertEquals(1, profile.skillPoints("ATTACK"));
        profile.addSkillPoints("ATTACK", ReskillableMath.skillPointsGained(2, 3, 2));
        assertEquals(1, profile.skillPoints("ATTACK"));
        profile.addSkillPoints("ATTACK", ReskillableMath.skillPointsGained(3, 4, 2));
        assertEquals(2, profile.skillPoints("ATTACK"));
        profile.addSkillPoints("ATTACK", ReskillableMath.skillPointsGained(31, 32, 2));
        assertEquals(3, profile.skillPoints("ATTACK"));

        // Legacy COMBAT alias maps to ATTACK
        assertEquals(3, profile.skillPoints("COMBAT"));

        // Round-trip via YamlDataStore (same skill_xp map format used by SQLite v3)
        YamlDataStore store = new YamlDataStore(tempDir, false);
        store.open();
        ProfileSnapshot snap = profile.snapshot();
        store.saveProfile(snap);
        PlayerProfile loaded = PlayerProfile.fromSnapshot(store.loadProfile(id).orElseThrow());
        assertEquals(3, loaded.skillPoints("ATTACK"));
    }

    // --- D14-03: Matchbox craft action & cursor compatibility ---

    @Test
    void d14_03_isSafeCraftTakeActionRejectsUnsafeAndShiftClicks() {
        assertTrue(RealisticTorchModule.isSafeCraftTakeAction("PICKUP_ALL", false));
        assertTrue(RealisticTorchModule.isSafeCraftTakeAction("PICKUP_ONE", false));
        assertTrue(RealisticTorchModule.isSafeCraftTakeAction("DROP_ONE_SLOT", false));
        assertTrue(RealisticTorchModule.isSafeCraftTakeAction("HOTBAR_SWAP", false));

        assertFalse(RealisticTorchModule.isSafeCraftTakeAction("PICKUP_ALL", true), "Shift-click blocked");
        assertFalse(RealisticTorchModule.isSafeCraftTakeAction("MOVE_TO_OTHER_INVENTORY", false));
        assertFalse(RealisticTorchModule.isSafeCraftTakeAction("NOTHING", false));
        assertFalse(RealisticTorchModule.isSafeCraftTakeAction("SWAP_WITH_CURSOR", false));
        assertFalse(RealisticTorchModule.isSafeCraftTakeAction("COLLECT_TO_CURSOR", false));
        assertFalse(RealisticTorchModule.isSafeCraftTakeAction(null, false));
    }

    @Test
    void d14_03_isCursorCompatibleForCraftHandlesEmptyMatchAndOverflow() {
        assertTrue(RealisticTorchModule.isCursorCompatibleForCraft(true, false, 0, 1, 64));
        assertTrue(RealisticTorchModule.isCursorCompatibleForCraft(false, true, 10, 1, 64));
        assertTrue(RealisticTorchModule.isCursorCompatibleForCraft(false, true, 63, 1, 64));
        assertFalse(RealisticTorchModule.isCursorCompatibleForCraft(false, true, 64, 1, 64), "Full torch stack");
        assertFalse(RealisticTorchModule.isCursorCompatibleForCraft(false, false, 1, 1, 64), "Incompatible item on cursor");
    }

    // --- D14-04: Closed / switched inventory write-back safety ---

    @Test
    void d14_04_shouldWriteBackToMatrixRequiresSameOpenViewAndEmptySlot() {
        assertTrue(RealisticTorchModule.shouldWriteBackToMatrix(true, true));
        assertFalse(RealisticTorchModule.shouldWriteBackToMatrix(true, false), "Occupied slot must not overwrite");
        assertFalse(RealisticTorchModule.shouldWriteBackToMatrix(false, true), "Closed/different view must not modify");
        assertFalse(RealisticTorchModule.shouldWriteBackToMatrix(false, false));
    }

    // --- D14-05: Bandage recipe uses Tag.WOOL (W: WOOL, shaped SWS -> 2) ---

    @Test
    void d14_05_bandageRecipeUsesWoolTagAndOutputsTwo() throws Exception {
        String itemsYml = Files.readString(Path.of("src/main/resources/items.yml"));
        int idx = itemsYml.indexOf("\n  bandage:\n");
        int nextIdx = itemsYml.indexOf("\n  antibiotic:\n", idx);
        String block = itemsYml.substring(idx, nextIdx);
        assertTrue(block.contains("type: shaped"));
        assertTrue(block.contains("amount: 2"));
        assertTrue(block.contains("shape: [\"SWS\"]"));
        assertTrue(block.contains("S: STRING"));
        assertTrue(block.contains("W: WOOL"));
        assertFalse(block.contains("WHITE_WOOL"));

        String itemsModule = Files.readString(Path.of("src/main/java/dev/rlcraft/extreme/weapon/ItemsModule.java"));
        assertTrue(itemsModule.contains("org.bukkit.Tag.WOOL"));
    }
}
