package dev.rlcraft.extreme;

import dev.rlcraft.extreme.earlygame.RealisticTorchModule;
import dev.rlcraft.extreme.survival.firstaid.FirstAidModule;
import dev.rlcraft.extreme.survival.firstaid.FirstAidModule.ActiveHeal;
import dev.rlcraft.extreme.survival.temperature.Season;
import dev.rlcraft.extreme.survival.temperature.Season.SubSeason;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deterministic unit tests for Phase 1.6 remaining parity gap repairs (A14-07, A14-08, A14-10).
 * A14-06 remains BLOCKED because original Reskillable v2.9.3 does not define action-based XP tables.
 */
class Phase16ParityGapsTest {

    // --- A14-07: Early/Mid/Late sub-seasons & exact SimpleDifficulty offsets ---

    @Test
    void a14_07_allTwelveSubSeasonOffsetsMatchSimpleDifficultyCfg() {
        assertEquals(-3.0, Season.SPRING.tempOffset(SubSeason.EARLY));
        assertEquals(0.0, Season.SPRING.tempOffset(SubSeason.MID));
        assertEquals(2.0, Season.SPRING.tempOffset(SubSeason.LATE));

        assertEquals(3.0, Season.SUMMER.tempOffset(SubSeason.EARLY));
        assertEquals(5.0, Season.SUMMER.tempOffset(SubSeason.MID));
        assertEquals(3.0, Season.SUMMER.tempOffset(SubSeason.LATE));

        assertEquals(2.0, Season.AUTUMN.tempOffset(SubSeason.EARLY));
        assertEquals(0.0, Season.AUTUMN.tempOffset(SubSeason.MID));
        assertEquals(-3.0, Season.AUTUMN.tempOffset(SubSeason.LATE));

        assertEquals(-7.0, Season.WINTER.tempOffset(SubSeason.EARLY));
        assertEquals(-14.0, Season.WINTER.tempOffset(SubSeason.MID));
        assertEquals(-7.0, Season.WINTER.tempOffset(SubSeason.LATE));
    }

    @Test
    void a14_07_subSeasonTransitionsAtExactSevenDayBoundaries() {
        int daysPerSeason = Season.DEFAULT_DAYS_PER_SEASON; // 21

        // Spring (days 0..20)
        assertEquals(SubSeason.EARLY, Season.subSeasonOfDay(0, daysPerSeason));
        assertEquals(-3.0, Season.tempOffsetOfDay(0, daysPerSeason));
        assertEquals(SubSeason.EARLY, Season.subSeasonOfDay(6, daysPerSeason));
        assertEquals(SubSeason.MID, Season.subSeasonOfDay(7, daysPerSeason));
        assertEquals(0.0, Season.tempOffsetOfDay(7, daysPerSeason));
        assertEquals(SubSeason.MID, Season.subSeasonOfDay(13, daysPerSeason));
        assertEquals(SubSeason.LATE, Season.subSeasonOfDay(14, daysPerSeason));
        assertEquals(2.0, Season.tempOffsetOfDay(14, daysPerSeason));
        assertEquals(SubSeason.LATE, Season.subSeasonOfDay(20, daysPerSeason));

        // Summer (days 21..41)
        assertEquals(Season.SUMMER, Season.ofDay(21, daysPerSeason));
        assertEquals(3.0, Season.tempOffsetOfDay(21, daysPerSeason));
        assertEquals(5.0, Season.tempOffsetOfDay(28, daysPerSeason));
        assertEquals(3.0, Season.tempOffsetOfDay(35, daysPerSeason));

        // Autumn (days 42..62)
        assertEquals(Season.AUTUMN, Season.ofDay(42, daysPerSeason));
        assertEquals(2.0, Season.tempOffsetOfDay(42, daysPerSeason));
        assertEquals(0.0, Season.tempOffsetOfDay(49, daysPerSeason));
        assertEquals(-3.0, Season.tempOffsetOfDay(56, daysPerSeason));

        // Winter (days 63..83)
        assertEquals(Season.WINTER, Season.ofDay(63, daysPerSeason));
        assertEquals(-7.0, Season.tempOffsetOfDay(63, daysPerSeason));
        assertEquals(-14.0, Season.tempOffsetOfDay(70, daysPerSeason));
        assertEquals(-7.0, Season.tempOffsetOfDay(77, daysPerSeason));

        // Full year rollover -> Early Spring
        assertEquals(Season.SPRING, Season.ofDay(84, daysPerSeason));
        assertEquals(SubSeason.EARLY, Season.subSeasonOfDay(84, daysPerSeason));
        assertEquals(-3.0, Season.tempOffsetOfDay(84, daysPerSeason));
    }

    // --- A14-08: Verified bandage & plaster HoT queue ---

    @Test
    void a14_08_bandageSpecAndQueueMatchFirstAidCfg() {
        assertEquals(3000L, FirstAidModule.BANDAGE_SPEC.applyTimeMs());
        assertEquals(4, FirstAidModule.BANDAGE_SPEC.secondsPerHeal());
        assertEquals(6, FirstAidModule.BANDAGE_SPEC.totalHeals());
        assertEquals(1.0, FirstAidModule.BANDAGE_SPEC.hpPerHeal());

        long t0 = 10_000L;
        ActiveHeal heal = new ActiveHeal(FirstAidModule.BANDAGE_SPEC, t0);
        // First heal is due at t0 + 3000ms (applyTime) + 4000ms (secondsPerHeal) = 17_000ms
        assertFalse(heal.pollDue(16_999L));
        int count = 0;
        long cursor = 17_000L;
        for (int i = 0; i < 8; i++) {
            if (heal.pollDue(cursor)) {
                count++;
            }
            cursor += 4_000L;
        }
        assertEquals(6, count);
        assertTrue(heal.isFinished());
    }

    @Test
    void a14_08_plasterSpecAndQueueMatchFirstAidCfg() {
        assertEquals(2000L, FirstAidModule.PLASTER_SPEC.applyTimeMs());
        assertEquals(2, FirstAidModule.PLASTER_SPEC.secondsPerHeal());
        assertEquals(3, FirstAidModule.PLASTER_SPEC.totalHeals());
        assertEquals(1.0, FirstAidModule.PLASTER_SPEC.hpPerHeal());

        long t0 = 5_000L;
        ActiveHeal heal = new ActiveHeal(FirstAidModule.PLASTER_SPEC, t0);
        // First heal is due at t0 + 2000ms (applyTime) + 2000ms (secondsPerHeal) = 9_000ms
        assertFalse(heal.pollDue(8_999L));
        assertTrue(heal.pollDue(9_000L));
        assertEquals(2, heal.remainingHeals());
        assertFalse(heal.pollDue(10_999L));
        assertTrue(heal.pollDue(11_000L));
        assertTrue(heal.pollDue(13_000L));
        assertTrue(heal.isFinished());
        assertFalse(heal.pollDue(15_000L));
    }

    // --- A14-10: world.generateLitTorches duplicate tracking prevention ---

    @Test
    void a14_10_shouldTrackGeneratedTorchRespectsFlagAndPreventsDuplicates() {
        assertFalse(RealisticTorchModule.shouldTrackGeneratedTorch(false, false),
                "Default false (realistictorches.cfg) must not track generated torches");
        assertFalse(RealisticTorchModule.shouldTrackGeneratedTorch(false, true));
        assertTrue(RealisticTorchModule.shouldTrackGeneratedTorch(true, false));
        assertFalse(RealisticTorchModule.shouldTrackGeneratedTorch(true, true),
                "Must not duplicate already tracked torch coordinates");
    }
}
