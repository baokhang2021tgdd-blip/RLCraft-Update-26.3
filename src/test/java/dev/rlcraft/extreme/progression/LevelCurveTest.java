package dev.rlcraft.extreme.progression;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LevelCurveTest {

    @Test
    void monotonicLevelsAndProgress() {
        LevelCurve curve = new LevelCurve(100.0, 1.35, 50);
        assertEquals(1, curve.levelForXp(0));
        assertEquals(1, curve.levelForXp(99));
        assertEquals(2, curve.levelForXp(100));
        assertEquals(0.0, curve.progress(0), 0.001);
        assertEquals(0.5, curve.progress(50), 0.001);

        double prev = -1;
        for (int lv = 1; lv <= 50; lv++) {
            double req = curve.xpForLevel(lv);
            assertTrue(req > prev);
            assertEquals(lv, curve.levelForXp(req));
            prev = req;
        }
        assertEquals(50, curve.levelForXp(999_999_999));
        assertEquals(1.0, curve.progress(999_999_999), 0.001);
    }
}
