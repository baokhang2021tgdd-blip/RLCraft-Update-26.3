package dev.rlcraft.extreme;

import dev.rlcraft.extreme.core.util.EffectUtil;
import dev.rlcraft.extreme.earlygame.NoTreePunchingModule;
import dev.rlcraft.extreme.survival.firstaid.BodyHealthMath;
import dev.rlcraft.extreme.survival.sleep.SleepModule;
import dev.rlcraft.extreme.weapon.ItemsModule;
import dev.rlcraft.extreme.weapon.ItemsModule.SleepBagOutcome;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deterministic unit tests for Phase 1.5 authorized defect repairs:
 * A14-01, A14-02, A14-03, A14-04, A14-05, A14-09.
 */
class Phase15DefectRepairTest {

    // --- A14-01: Vanilla bed sleep completion & per-day deduplication ---

    @Test
    void a14_01_validSleepCompletionChecksMorningWindow() {
        assertTrue(SleepModule.isValidSleepCompletion(0L), "Dawn (tick 0) is valid sleep completion");
        assertTrue(SleepModule.isValidSleepCompletion(1000L), "Morning (tick 1000) is valid sleep completion");
        assertTrue(SleepModule.isValidSleepCompletion(1999L), "Just before 2000 is valid");
        assertTrue(SleepModule.isValidSleepCompletion(22001L), "Just after 22000 is valid");

        assertFalse(SleepModule.isValidSleepCompletion(2000L), "Tick 2000 is outside completion window");
        assertFalse(SleepModule.isValidSleepCompletion(13000L), "Leaving bed mid-night is interrupted sleep");
        assertFalse(SleepModule.isValidSleepCompletion(18000L), "Leaving bed at midnight is interrupted sleep");
        assertFalse(SleepModule.isValidSleepCompletion(22000L), "Tick 22000 is outside completion window");
    }

    @Test
    void a14_01_canGrantSleepHealPreventsDuplicateSameDay() {
        assertTrue(SleepModule.canGrantSleepHeal(null, 0L), "First sleep on day 0 should heal");
        assertFalse(SleepModule.canGrantSleepHeal(0L, 0L), "Repeated bed-leave on day 0 must not heal twice");
        assertTrue(SleepModule.canGrantSleepHeal(0L, 1L), "Sleep on next day (day 1) should heal again");
        assertFalse(SleepModule.canGrantSleepHeal(5L, 5L), "Repeated bed-leave on day 5 must not heal twice");
    }

    // --- A14-02: Body nausea & head blindness damage-taken durations (firstaid.cfg) ---

    @Test
    void a14_02_headBlindnessAndBodyNauseaMatchFirstAidConfig() {
        // head.blindnessconditions: 6.0 -> 50t, 3.0 -> 30t
        assertEquals(0, BodyHealthMath.headBlindnessDurationTicks(0.0));
        assertEquals(0, BodyHealthMath.headBlindnessDurationTicks(2.99));
        assertEquals(30, BodyHealthMath.headBlindnessDurationTicks(3.0));
        assertEquals(30, BodyHealthMath.headBlindnessDurationTicks(5.99));
        assertEquals(50, BodyHealthMath.headBlindnessDurationTicks(6.0));
        assertEquals(50, BodyHealthMath.headBlindnessDurationTicks(12.0));

        // body.nauseaconditions: 6.0 -> 100t, 3.0 -> 50t
        assertEquals(0, BodyHealthMath.bodyNauseaDurationTicks(0.0));
        assertEquals(0, BodyHealthMath.bodyNauseaDurationTicks(2.99));
        assertEquals(50, BodyHealthMath.bodyNauseaDurationTicks(3.0));
        assertEquals(50, BodyHealthMath.bodyNauseaDurationTicks(5.99));
        assertEquals(100, BodyHealthMath.bodyNauseaDurationTicks(6.0));
        assertEquals(100, BodyHealthMath.bodyNauseaDurationTicks(10.0));
    }

    // --- A14-03: Safe potion effect application & plugin-owned cleanup ---

    @Test
    void a14_03_shouldApplySafePreservesStrongerOrLongerEffects() {
        assertTrue(EffectUtil.shouldApplySafe(false, 0, 0, 60, 0), "Applies when no existing effect");
        assertFalse(EffectUtil.shouldApplySafe(false, 0, 0, 0, 0), "Rejects non-positive duration");
        assertFalse(EffectUtil.shouldApplySafe(false, 0, 0, 60, -1), "Rejects negative amplifier");

        assertFalse(EffectUtil.shouldApplySafe(true, 2, 40, 60, 0), "Must not overwrite stronger amplifier");
        assertFalse(EffectUtil.shouldApplySafe(true, 1, 200, 60, 1), "Must not overwrite meaningfully longer same-amp effect");

        assertTrue(EffectUtil.shouldApplySafe(true, 0, 40, 60, 0), "Refreshes weaker/shorter same-amp effect");
        assertTrue(EffectUtil.shouldApplySafe(true, 0, 200, 60, 1), "Upgrades to stronger amplifier");
    }

    @Test
    void a14_03_shouldRemoveOwnedOnlyClearsShortAmbientOwnedEffects() {
        assertTrue(EffectUtil.shouldRemoveOwned(true, true, 60, true, 80), "Removes owned short ambient effect");
        assertFalse(EffectUtil.shouldRemoveOwned(false, true, 60, true, 80), "Never removes unowned external effect");
        assertFalse(EffectUtil.shouldRemoveOwned(true, false, 60, true, 80), "No-op when effect not present");
        assertFalse(EffectUtil.shouldRemoveOwned(true, true, 60, false, 80), "Never removes non-ambient potion effect");
        assertFalse(EffectUtil.shouldRemoveOwned(true, true, 200, true, 80), "Never removes longer external effect");
    }

    // --- A14-04: Sleeping bag strict validation order ---

    @Test
    void a14_04_sleepingBagValidatesAllConditionsBeforeSuccess() {
        long night = 14000L;
        long day = 6000L;

        assertEquals(SleepBagOutcome.FAIL_DAYTIME,
                ItemsModule.evaluateSleepingBagEligibility(day, false, false, 0));
        assertEquals(SleepBagOutcome.FAIL_DAYTIME,
                ItemsModule.evaluateSleepingBagEligibility(day, true, true, 2));
        assertEquals(SleepBagOutcome.FAIL_MONSTERS,
                ItemsModule.evaluateSleepingBagEligibility(night, true, false, 0));
        assertEquals(SleepBagOutcome.FAIL_COOLDOWN,
                ItemsModule.evaluateSleepingBagEligibility(night, false, true, 0));
        assertEquals(SleepBagOutcome.FAIL_OTHERS_AWAKE,
                ItemsModule.evaluateSleepingBagEligibility(night, false, false, 1));
        assertEquals(SleepBagOutcome.FAIL_OTHERS_AWAKE,
                ItemsModule.evaluateSleepingBagEligibility(night, false, false, 3));
        assertEquals(SleepBagOutcome.SUCCESS_SKIP_NIGHT,
                ItemsModule.evaluateSleepingBagEligibility(night, false, false, 0));
    }

    // --- A14-05: Strict knife identification ---

    @Test
    void a14_05_onlyFlintKnifeQualifiesAsKnife() {
        assertTrue(NoTreePunchingModule.isKnifeItemId("flint_knife"));
        assertFalse(NoTreePunchingModule.isKnifeItemId("shadow_dagger"));
        assertFalse(NoTreePunchingModule.isKnifeItemId("iron_sword"));
        assertFalse(NoTreePunchingModule.isKnifeItemId("custom_dagger"));
        assertFalse(NoTreePunchingModule.isKnifeItemId(""));
        assertFalse(NoTreePunchingModule.isKnifeItemId(null));
    }

    // --- A14-09: Leaf stick drop deduplication & probability ---

    @Test
    void a14_09_shouldAddLeafStickRespectsProbabilityAndPreventsDuplicates() {
        assertTrue(NoTreePunchingModule.shouldAddLeafStick(false, 0.0, 0.3));
        assertTrue(NoTreePunchingModule.shouldAddLeafStick(false, 0.299, 0.3));
        assertFalse(NoTreePunchingModule.shouldAddLeafStick(false, 0.3, 0.3));
        assertFalse(NoTreePunchingModule.shouldAddLeafStick(false, 0.85, 0.3));
        assertFalse(NoTreePunchingModule.shouldAddLeafStick(true, 0.0, 0.3), "Must not duplicate existing vanilla stick");
        assertFalse(NoTreePunchingModule.shouldAddLeafStick(true, 0.1, 0.3), "Must not duplicate existing vanilla stick");
    }
}
