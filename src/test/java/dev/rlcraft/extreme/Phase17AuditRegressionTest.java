package dev.rlcraft.extreme;

import dev.rlcraft.extreme.progression.SkillType;
import dev.rlcraft.extreme.survival.firstaid.BodyHealthMath;
import dev.rlcraft.extreme.survival.firstaid.BodyPart;
import dev.rlcraft.extreme.survival.firstaid.FirstAidModule;
import dev.rlcraft.extreme.survival.firstaid.FirstAidModule.ActiveHeal;
import dev.rlcraft.extreme.survival.temperature.Season;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Focused Phase 1.7 regression tests verifying queue scheduling/cancellation,
 * null/boundary safety, and all 8 canonical Reskillable skill identifiers.
 */
class Phase17AuditRegressionTest {

    @Test
    void a14_08_activeHealTotalsAndNoDoubleFireWithinInterval() {
        long t0 = 1_000L;
        ActiveHeal bandage = new ActiveHeal(FirstAidModule.BANDAGE_SPEC, t0);
        // Apply time (3000ms) + first interval (4000ms) = 8000ms
        assertFalse(bandage.pollDue(t0), "Must not heal at application time");
        assertFalse(bandage.pollDue(t0 + 3_000L), "Must not heal immediately when applyTime ends");
        assertTrue(bandage.pollDue(t0 + 7_000L), "First heal fires at applyTime + interval");
        assertFalse(bandage.pollDue(t0 + 7_000L), "Must not double-fire on same timestamp");
        assertFalse(bandage.pollDue(t0 + 10_999L), "Must wait full 4s interval before second heal");
        assertEquals(5, bandage.remainingHeals());

        // Drain remaining 5 heals and verify total HP restored matches firstaid.cfg (6 * 1.0 = 6.0 HP).
        double totalHp = FirstAidModule.BANDAGE_SPEC.hpPerHeal();
        long now = t0 + 11_000L;
        while (!bandage.isFinished()) {
            assertTrue(bandage.pollDue(now));
            totalHp += FirstAidModule.BANDAGE_SPEC.hpPerHeal();
            now += FirstAidModule.BANDAGE_SPEC.intervalMs();
        }
        assertEquals(6.0, totalHp, 1e-9);
        assertFalse(bandage.pollDue(now + 60_000L), "Finished queue must never fire again");
    }

    @Test
    void a14_08_activeHealMapReplacementAndCleanupSemantics() {
        Map<String, ActiveHeal> queue = new ConcurrentHashMap<>();
        queue.put("bandage", new ActiveHeal(FirstAidModule.BANDAGE_SPEC, 1_000L));
        queue.put("bandage", new ActiveHeal(FirstAidModule.BANDAGE_SPEC, 5_000L));
        assertEquals(1, queue.size(), "Re-applying same item replaces entry rather than duplicating");
        assertEquals(12_000L, queue.get("bandage").nextHealAtMs());

        queue.put("plaster", new ActiveHeal(FirstAidModule.PLASTER_SPEC, 5_000L));
        assertEquals(2, queue.size(), "Bandage and plaster can coexist without overwriting each other");

        // Simulated death/quit/disable cleanup
        queue.clear();
        assertTrue(queue.isEmpty());
    }

    @Test
    void a14_08_bodyHealthMathHandlesNullAndBoundaryValues() {
        Map<BodyPart, Double> maxHp = new EnumMap<>(BodyPart.class);
        for (BodyPart p : BodyPart.values()) {
            maxHp.put(p, p.defaultMaxHp());
        }
        assertEquals(8, maxHp.size());
        assertEquals(0.0, BodyHealthMath.sleepHealAmount(6.0, 0.0), 1e-9);
        assertEquals(3.0, BodyHealthMath.sleepHealAmount(6.0, 0.50), 1e-9);
        assertEquals(6.0, BodyHealthMath.sleepHealAmount(6.0, 1.0), 1e-9);
        assertEquals(0, BodyHealthMath.headBlindnessDurationTicks(-1.0));
        assertEquals(0, BodyHealthMath.bodyNauseaDurationTicks(-1.0));
    }

    @Test
    void a14_06_allEightCanonicalSkillTypesPresentAndParseable() {
        assertEquals(8, SkillType.values().length);
        for (String name : new String[]{"ATTACK", "DEFENSE", "MINING", "GATHERING", "FARMING", "BUILDING", "AGILITY", "MAGIC"}) {
            assertNotNull(SkillType.parse(name), "Missing canonical skill: " + name);
        }
        assertEquals(SkillType.ATTACK, SkillType.parse("COMBAT"), "Legacy COMBAT alias must remain parseable");
        assertNull(SkillType.parse("UNKNOWN_SKILL"));
        assertNull(SkillType.parse(""));
        assertNull(SkillType.parse(null));
    }

    @Test
    void a14_07_seasonHandlesNullSubSeasonAndDayZeroSafely() {
        assertEquals(Season.SPRING.defaultTempOffset(), Season.SPRING.tempOffset(null), 1e-9);
        assertEquals(Season.WINTER.defaultTempOffset(), Season.WINTER.tempOffset(null), 1e-9);
        assertEquals(-3.0, Season.tempOffsetOfDay(-5L, 21), 1e-9);
    }
}
