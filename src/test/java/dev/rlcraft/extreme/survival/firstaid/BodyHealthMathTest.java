package dev.rlcraft.extreme.survival.firstaid;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BodyHealthMathTest {

    private static Map<BodyPart, Double> fullMax() {
        Map<BodyPart, Double> m = new EnumMap<>(BodyPart.class);
        for (BodyPart p : BodyPart.values()) {
            m.put(p, p.defaultMaxHp());
        }
        return m;
    }

    @Test
    void allEightRegionsDefaultToSixHp() {
        assertEquals(8, BodyPart.values().length);
        for (BodyPart p : BodyPart.values()) {
            assertEquals(6.0, p.defaultMaxHp(), 0.001, p.name());
        }
    }

    @Test
    void footDamageOverflowsThroughLegToBody() {
        Map<BodyPart, Double> max = fullMax();
        Map<BodyPart, Double> cur = new EnumMap<>(max);
        // 6 (foot) + 6 (leg) + 2 (body) = 14 damage
        BodyHealthMath.DamageResult res = BodyHealthMath.applyDamage(cur, max, BodyPart.LEFT_FOOT, 14.0);
        assertFalse(res.fatal());
        assertEquals(0.0, res.remaining().get(BodyPart.LEFT_FOOT), 0.001);
        assertEquals(0.0, res.remaining().get(BodyPart.LEFT_LEG), 0.001);
        assertEquals(4.0, res.remaining().get(BodyPart.BODY), 0.001);
    }

    @Test
    void headZeroIsFatal() {
        Map<BodyPart, Double> max = fullMax();
        Map<BodyPart, Double> cur = new EnumMap<>(max);
        BodyHealthMath.DamageResult res = BodyHealthMath.applyDamage(cur, max, BodyPart.HEAD, 6.0);
        assertTrue(res.fatal());
        assertEquals(0.0, res.remaining().get(BodyPart.HEAD), 0.001);
    }

    @Test
    void armOverflowKillsWhenBodyDepleted() {
        Map<BodyPart, Double> max = fullMax();
        Map<BodyPart, Double> cur = new EnumMap<>(max);
        cur.put(BodyPart.RIGHT_ARM, 1.0);
        cur.put(BodyPart.BODY, 2.0);
        BodyHealthMath.DamageResult res = BodyHealthMath.applyDamage(cur, max, BodyPart.RIGHT_ARM, 3.0);
        assertTrue(res.fatal());
        assertEquals(0.0, res.remaining().get(BodyPart.BODY), 0.001);
    }

    @Test
    void sleepHealPercentageMatchesOriginal() {
        assertEquals(3.0, BodyHealthMath.sleepHealAmount(6.0, 0.50), 0.001);
        assertEquals(0.0, BodyHealthMath.sleepHealAmount(6.0, 0.0), 0.001);
        assertEquals(6.0, BodyHealthMath.sleepHealAmount(6.0, 1.5), 0.001);
    }

    @Test
    void debuffThresholdBoundariesMatchFirstAidCfg() {
        // Arms: <= 0.01 -> 2, <= 0.21 -> 1, else 0
        assertEquals(2, BodyHealthMath.armFatigueStrength(0.0));
        assertEquals(2, BodyHealthMath.armFatigueStrength(0.01));
        assertEquals(1, BodyHealthMath.armFatigueStrength(0.0101));
        assertEquals(1, BodyHealthMath.armFatigueStrength(0.21));
        assertEquals(0, BodyHealthMath.armFatigueStrength(0.2101));

        // Legs and feet: <= 0.01 -> 4, <= 0.21 -> 2, <= 0.41 -> 1, else 0
        assertEquals(4, BodyHealthMath.legSlownessStrength(0.0));
        assertEquals(4, BodyHealthMath.legSlownessStrength(0.01));
        assertEquals(2, BodyHealthMath.legSlownessStrength(0.0101));
        assertEquals(2, BodyHealthMath.legSlownessStrength(0.21));
        assertEquals(1, BodyHealthMath.legSlownessStrength(0.2101));
        assertEquals(1, BodyHealthMath.legSlownessStrength(0.41));
        assertEquals(0, BodyHealthMath.legSlownessStrength(0.4101));

        // Body weakness: <= 0.11 -> 2, <= 0.21 -> 1, else 0
        assertEquals(2, BodyHealthMath.bodyWeaknessStrength(0.11));
        assertEquals(1, BodyHealthMath.bodyWeaknessStrength(0.1101));
        assertEquals(1, BodyHealthMath.bodyWeaknessStrength(0.21));
        assertEquals(0, BodyHealthMath.bodyWeaknessStrength(0.2101));
    }

    @Test
    void hitHeightMappingCoversAllZones() {
        assertEquals(BodyPart.HEAD, BodyHealthMath.partForHitHeight(0.9, false));
        assertEquals(BodyPart.BODY, BodyHealthMath.partForHitHeight(0.6, true));
        assertEquals(BodyPart.RIGHT_LEG, BodyHealthMath.partForHitHeight(0.3, true));
        assertEquals(BodyPart.LEFT_FOOT, BodyHealthMath.partForHitHeight(0.1, false));
    }
}
