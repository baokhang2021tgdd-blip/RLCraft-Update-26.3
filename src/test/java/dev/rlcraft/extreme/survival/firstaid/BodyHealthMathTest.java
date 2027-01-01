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
    void footDamageOverflowsThroughLegToBody() {
        Map<BodyPart, Double> max = fullMax();
        Map<BodyPart, Double> cur = new EnumMap<>(max);
        // 4 (foot) + 4 (leg) + 2 (body) = 10 damage
        BodyHealthMath.DamageResult res = BodyHealthMath.applyDamage(cur, max, BodyPart.LEFT_FOOT, 10.0);
        assertFalse(res.fatal());
        assertEquals(0.0, res.remaining().get(BodyPart.LEFT_FOOT), 0.001);
        assertEquals(0.0, res.remaining().get(BodyPart.LEFT_LEG), 0.001);
        assertEquals(4.0, res.remaining().get(BodyPart.BODY), 0.001);
    }

    @Test
    void headZeroIsFatal() {
        Map<BodyPart, Double> max = fullMax();
        Map<BodyPart, Double> cur = new EnumMap<>(max);
        BodyHealthMath.DamageResult res = BodyHealthMath.applyDamage(cur, max, BodyPart.HEAD, 4.0);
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
    void hitHeightMappingCoversAllZones() {
        assertEquals(BodyPart.HEAD, BodyHealthMath.partForHitHeight(0.9, false));
        assertEquals(BodyPart.BODY, BodyHealthMath.partForHitHeight(0.6, true));
        assertEquals(BodyPart.RIGHT_LEG, BodyHealthMath.partForHitHeight(0.3, true));
        assertEquals(BodyPart.LEFT_FOOT, BodyHealthMath.partForHitHeight(0.1, false));
    }
}
