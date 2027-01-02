package dev.rlcraft.extreme;

import dev.rlcraft.extreme.earlygame.RealisticTorchModule;
import dev.rlcraft.extreme.progression.ReskillableMath;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deterministic regression tests for Phase 1.13 defect repairs:
 * D12-01 (Reskillable currentPlayerXp, /rlcraft levelup, action-xp-enabled=false),
 * D12-02 (damaged matchbox matching, repair uses, remaining container item),
 * and D12-03 (bandage shaped SWS x2 recipe matching Shiv.zs:1170).
 */
class Phase113DefectRepairTest {

    // --- D12-01: ExperienceHelper#getPlayerXP parity & action-xp gating ---

    @Test
    void d12_01_currentPlayerXpMatchesExperienceHelperAtMultipleLevels() {
        assertEquals(0, ReskillableMath.currentPlayerXp(0, 0.0f, 7));
        assertEquals(3, ReskillableMath.currentPlayerXp(0, 0.5f, 7));   // (int)(0.5 * 7) = 3
        assertEquals(7, ReskillableMath.currentPlayerXp(1, 0.0f, 9));
        assertEquals(16, ReskillableMath.currentPlayerXp(2, 0.0f, 11));
        assertEquals(55, ReskillableMath.currentPlayerXp(5, 0.0f, 17));
        assertEquals(63, ReskillableMath.currentPlayerXp(5, 0.5f, 17));  // 55 + 8
        assertEquals(160, ReskillableMath.currentPlayerXp(10, 0.0f, 27));
        assertEquals(550, ReskillableMath.currentPlayerXp(20, 0.0f, 52));
        assertEquals(1395, ReskillableMath.currentPlayerXp(30, 0.0f, 112));

        // Partial progress clamping safety
        assertEquals(16, ReskillableMath.currentPlayerXp(2, -0.5f, 11));
        assertEquals(27, ReskillableMath.currentPlayerXp(2, 1.5f, 11));
    }

    @Test
    void d12_01_drainWithPartialProgressPreservesFractionalXp() {
        // Player at level 5 with ~50% bar progress (55 + 8 = 63 XP); cost 2 levels drains 16 XP -> 47 XP.
        int current = ReskillableMath.currentPlayerXp(5, 0.5f, 17);
        assertEquals(63, current);
        assertEquals(47, ReskillableMath.drainXpForPurchase(current, 5, 2));
        // Player at level 1 with 90% bar progress (7 + 8 = 15 XP) still has level < 2 -> REJECTED.
        int lv1 = ReskillableMath.currentPlayerXp(1, 0.9f, 9);
        assertEquals(15, lv1);
        assertEquals(-1, ReskillableMath.drainXpForPurchase(lv1, 1, 2));
    }

    @Test
    void d12_01_configDisablesLegacyActionXpByDefault() throws Exception {
        String cfg = Files.readString(Path.of("src/main/resources/config.yml"));
        assertTrue(cfg.contains("action-xp-enabled: false"),
                "Legacy action XP must be disabled by default to match Reskillable v2.9.3");
    }

    // --- D12-02: Damaged matchbox repair, relight & container-item remaining uses ---

    @Test
    void d12_02_matchboxRepairAcceptsDamagedAndClampsToMaxUses() {
        assertTrue(RealisticTorchModule.isValidMatchboxRepair(true, 64, true, 64));
        assertTrue(RealisticTorchModule.isValidMatchboxRepair(true, 30, true, 12));
        assertTrue(RealisticTorchModule.isValidMatchboxRepair(true, 1, true, 1));
        assertFalse(RealisticTorchModule.isValidMatchboxRepair(false, 64, true, 64), "Reject vanilla flint & steel");
        assertFalse(RealisticTorchModule.isValidMatchboxRepair(true, 64, false, 64), "Reject vanilla flint & steel");
        assertFalse(RealisticTorchModule.isValidMatchboxRepair(true, 0, true, 10), "Reject depleted matchbox");

        assertEquals(42, RealisticTorchModule.computeMatchboxRepairUses(30, 12, 64));
        assertEquals(64, RealisticTorchModule.computeMatchboxRepairUses(50, 40, 64), "Clamps to maxUses=64");
        assertEquals(2, RealisticTorchModule.computeMatchboxRepairUses(1, 1, 64));
        assertEquals(0, RealisticTorchModule.computeMatchboxRepairUses(10, 10, 0));
    }

    @Test
    void d12_02_matchboxRelightAndRemainingContainerUses() {
        assertTrue(RealisticTorchModule.isValidMatchboxRelight(true, true, 64));
        assertTrue(RealisticTorchModule.isValidMatchboxRelight(true, true, 32));
        assertTrue(RealisticTorchModule.isValidMatchboxRelight(true, true, 1));
        assertFalse(RealisticTorchModule.isValidMatchboxRelight(false, true, 64), "Reject non-unlit torch");
        assertFalse(RealisticTorchModule.isValidMatchboxRelight(true, false, 64), "Reject vanilla flint & steel");
        assertFalse(RealisticTorchModule.isValidMatchboxRelight(true, true, 0), "Reject empty matchbox");

        assertEquals(63, RealisticTorchModule.computeRemainingMatchboxUses(64));
        assertEquals(31, RealisticTorchModule.computeRemainingMatchboxUses(32));
        assertEquals(0, RealisticTorchModule.computeRemainingMatchboxUses(1), "Final use consumes matchbox");
        assertEquals(0, RealisticTorchModule.computeRemainingMatchboxUses(0));
    }

    // --- D12-03: Bandage recipe matches Shiv.zs:1170 (shaped SWS -> 2) ---

    @Test
    void d12_03_bandageRecipeIsShapedSWSProducingTwo() throws Exception {
        String itemsYml = Files.readString(Path.of("src/main/resources/items.yml"));
        int idx = itemsYml.indexOf("\n  bandage:\n");
        assertTrue(idx >= 0, "bandage entry must exist in items.yml");
        int nextIdx = itemsYml.indexOf("\n  antibiotic:\n", idx);
        String block = itemsYml.substring(idx, nextIdx);

        assertTrue(block.contains("type: shaped"), "bandage recipe must be shaped");
        assertTrue(block.contains("amount: 2"), "bandage recipe must output 2");
        assertTrue(block.contains("shape: [\"SWS\"]"), "bandage recipe shape must be [\"SWS\"]");
        assertTrue(block.contains("S: STRING"));
        assertTrue(block.contains("W: WHITE_WOOL"));
        assertFalse(block.contains("type: shapeless"));
    }
}
