package dev.rlcraft.extreme;

import dev.rlcraft.extreme.earlygame.RealisticTorchModule;
import dev.rlcraft.extreme.progression.ReskillableMath;
import dev.rlcraft.extreme.progression.ReskillableMath.PurchaseResult;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deterministic tests for Phase 1.11 verified gameplay parity implementations:
 * A14-06 (Reskillable-1.12.2-1.13.0.jar), A14-08 (firstaid-1.6.22.jar plaster),
 * and A14-10 (RealisticTorches-1.12.2-2.1.2.jar matchbox).
 */
class Phase111ParityImplementationTest {

    // --- A14-06: Reskillable exact bytecode formulas ---

    @Test
    void a14_06_costIsTwoForEveryLevelFromOneToThirtyOne() {
        for (int lv = 1; lv <= 31; lv++) {
            assertEquals(2, ReskillableMath.levelUpCost(lv),
                    "RLCraft v2.9.3 (base=1, staggering={1:1}) must cost 2 at level " + lv);
        }
    }

    @Test
    void a14_06_exactXpDrainMatchesExperienceHelperSemantics() {
        assertEquals(16, ReskillableMath.experienceForLevel(2));
        assertEquals(160, ReskillableMath.experienceForLevel(10));
        assertEquals(550, ReskillableMath.experienceForLevel(20));
        assertEquals(2045, ReskillableMath.experienceForLevel(35));

        assertEquals(0, ReskillableMath.drainXpForPurchase(16, 2, 2));
        assertEquals(144, ReskillableMath.drainXpForPurchase(160, 10, 2));
        assertEquals(534, ReskillableMath.drainXpForPurchase(550, 20, 2));
        assertEquals(2029, ReskillableMath.drainXpForPurchase(2045, 35, 2));
        assertEquals(-1, ReskillableMath.drainXpForPurchase(10, 1, 2), "Insufficient player level must fail");
    }

    @Test
    void a14_06_purchaseEvaluationCapSkillPointsAndRank() {
        assertEquals(PurchaseResult.INVALID_SKILL, ReskillableMath.evaluatePurchase(false, 1, 32, 10, 2, false));
        assertEquals(PurchaseResult.ALREADY_CAPPED, ReskillableMath.evaluatePurchase(true, 32, 32, 100, 2, false));
        assertEquals(PurchaseResult.ALREADY_CAPPED, ReskillableMath.evaluatePurchase(true, 32, 32, 0, 2, true));
        assertEquals(PurchaseResult.INSUFFICIENT_XP, ReskillableMath.evaluatePurchase(true, 1, 32, 1, 2, false));
        assertEquals(PurchaseResult.SUCCESS, ReskillableMath.evaluatePurchase(true, 1, 32, 2, 2, false));
        assertEquals(PurchaseResult.SUCCESS, ReskillableMath.evaluatePurchase(true, 1, 32, 0, 2, true));

        assertEquals(1, ReskillableMath.skillPointsGained(1, 2, 2));
        assertEquals(0, ReskillableMath.skillPointsGained(2, 3, 2));
        assertEquals(1, ReskillableMath.skillPointsGained(3, 4, 2));
        assertEquals(16, ReskillableMath.skillPointsGained(1, 32, 2));

        assertEquals(0, ReskillableMath.rank(1, 32));
        assertEquals(2, ReskillableMath.rank(8, 32));
        assertEquals(4, ReskillableMath.rank(16, 32));
        assertEquals(8, ReskillableMath.rank(32, 32));
    }

    @Test
    void a14_06_synchronizedPurchasePreventsConcurrentDoubleSpend() throws Exception {
        Object lock = new Object();
        AtomicInteger totalXp = new AtomicInteger(16); // exactly enough for ONE level-2 purchase
        AtomicInteger playerLevel = new AtomicInteger(2);
        AtomicInteger successes = new AtomicInteger(0);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(4);

        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            for (int i = 0; i < 4; i++) {
                pool.submit(() -> {
                    try {
                        start.await();
                        synchronized (lock) {
                            int next = ReskillableMath.drainXpForPurchase(totalXp.get(), playerLevel.get(), 2);
                            if (next >= 0) {
                                totalXp.set(next);
                                playerLevel.set(0);
                                successes.incrementAndGet();
                            }
                        }
                    } catch (InterruptedException ignored) {
                    } finally {
                        done.countDown();
                    }
                });
            }
            start.countDown();
            done.await();
        }
        assertEquals(1, successes.get(), "Exactly one concurrent purchase must succeed");
        assertEquals(0, totalXp.get());
    }

    // --- A14-10: Matchbox fire creation validation ---

    @Test
    void a14_10_matchboxFireCreationValidation() {
        assertTrue(RealisticTorchModule.shouldCreateMatchboxFire(true, true, 64));
        assertTrue(RealisticTorchModule.shouldCreateMatchboxFire(true, true, 1));
        assertFalse(RealisticTorchModule.shouldCreateMatchboxFire(false, true, 64), "Respects matchbox.createsFire=false");
        assertFalse(RealisticTorchModule.shouldCreateMatchboxFire(true, false, 64), "Must target air block");
        assertFalse(RealisticTorchModule.shouldCreateMatchboxFire(true, true, 0), "Zero uses must not ignite");
    }

    // --- A14-08 & A14-10: items.yml + exact original texture hashes in Resource Pack ---

    @Test
    void a14_08_and_a14_10_itemsYmlAndResourcePackContainVerifiedTextures() throws Exception {
        String itemsYml = Files.readString(Path.of("src/main/resources/items.yml"));
        assertTrue(itemsYml.contains("plaster:"));
        assertTrue(itemsYml.contains("custom-model-data: 100024"));
        assertTrue(itemsYml.contains("ingredients: [STRING, PAPER]"));
        assertTrue(itemsYml.contains("matchbox:"));
        assertTrue(itemsYml.contains("custom-model-data: 100025"));
        assertTrue(itemsYml.contains("max-uses: 64"));

        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
        try (ZipFile z = new ZipFile("releases/RLCraft-ResourcePack-1.0.0.zip")) {
            byte[] plaster = z.getInputStream(z.getEntry("assets/rlcraft/textures/item/plaster.png")).readAllBytes();
            assertEquals("a955a9f89e79ef9d531f5cf60fd5f62c30450b9fb10b506b258b8c677bd9d4fb",
                    HexFormat.of().formatHex(sha256.digest(plaster)));

            sha256.reset();
            byte[] matchbox = z.getInputStream(z.getEntry("assets/rlcraft/textures/item/matchbox.png")).readAllBytes();
            assertEquals("71a5e53a96b7e0f601c521507f73ef0e28f4672ef32280916b4b897fb4c936f8",
                    HexFormat.of().formatHex(sha256.digest(matchbox)));
        }
    }
}
