# PHASE 1.5 — GAMEPLAY DEFECT REPAIR REPORT

## 1. Executive Summary

Phase 1.5 repaired the **exact 6 authorized defects** (`A14-01`, `A14-02`, `A14-03`, `A14-04`, `A14-05`, `A14-09`) identified during the Phase 1.4 Independent Audit (`df2bbd0`).

- **Defects repaired:** **6 / 6 (`FIXED`)**
- **Out-of-scope defects untouched:** `A14-06`, `A14-07`, `A14-08`, `A14-10`
- **Phase 2 started:** No
- **Phase 0 status:** Remains `BLOCKED` (unchanged)
- **Graphical Minecraft client testing:** Not performed (no real client available in this environment)
- **Final Verdict:** **`REPAIR COMPLETE`**

## 2. Before and After Commit Hashes

- **Branch:** `phase-1.5-gameplay-defect-repair`
- **Base commit (Phase 1.4 audit):** `df2bbd0`
- **Phase 1.3 calibration baseline:** `740ddf2`
- **Release tag (created after commit):** `v1.1.3-phase1-defect-repair`
- **Commit hash:** Recorded in the final summary after committing this report (same commit).

## 3. Defect Repair Matrix (Authorized Scope Only)

| Defect ID | Severity | Summary | Status | Evidence |
|---|---|---|---|---|
| **A14-01** | HIGH | Vanilla bed sleep healing (`SleepModule.onBedLeave` → `FirstAidService.applySleepHeal`) | **FIXED** | `SleepModule.java`, `Phase15DefectRepairTest#a14_01_*` |
| **A14-02** | HIGH | Implement `body.nausea = true` (`damageTaken`: `6.0→100t`, `3.0→50t`), keep `head.nausea = false`, keep `head.blindness = true` (`6.0→50t`, `3.0→30t`) | **FIXED** | `BodyHealthMath.java`, `FirstAidModule.java`, `Phase15DefectRepairTest#a14_02_*` |
| **A14-03** | HIGH | Safe potion effect management via `EffectUtil.applySafe` and plugin-owned cleanup | **FIXED** | `EffectUtil.java`, `FirstAidModule.java`, `Phase15DefectRepairTest#a14_03_*` |
| **A14-04** | MEDIUM | `SLEEPING_BAG` validates all eligibility conditions before healing/fatigue reduction | **FIXED** | `ItemsModule.java`, `Phase15DefectRepairTest#a14_04_*` |
| **A14-05** | MEDIUM | Restrict `NoTreePunchingModule.isKnife()` strictly to `flint_knife` | **FIXED** | `NoTreePunchingModule.java`, `Phase15DefectRepairTest#a14_05_*` |
| **A14-09** | LOW | Add 30% leaf stick drop into `BlockDropItemEvent.getItems()` and prevent duplicates | **FIXED** | `NoTreePunchingModule.java`, `Phase15DefectRepairTest#a14_09_*` |

## 4. Root Cause for Each Defect

- **A14-01:** `SleepModule.onBedLeave` reset fatigue and cured `EXHAUSTION` on morning transition, but never called `FirstAidService.applySleepHeal(player)` and did not deduplicate repeated `PlayerBedLeaveEvent` firings on the same world day.
- **A14-02:** `FirstAidModule.tickDebuffs` declared an unused `nausea` local variable while `body.nausea` damage-taken triggers from `firstaid.cfg` (`damageTaken: 6.0→100t, 3.0→50t`) were never wired into `onDamage`.
- **A14-03:** `FirstAidModule.applyThresholdDebuff` and head blindness directly invoked `player.addPotionEffect(...)`, risking overwriting stronger/longer external potion effects and lacking explicit ownership tracking for cleanup.
- **A14-04:** `ItemsModule` (`SLEEPING_BAG` branch) executed `reduceFatigue(player, 100.0)` and `applySleepHeal(player)` **before** checking `awakeOthers > 0`.
- **A14-05:** `NoTreePunchingModule.isKnife(ItemStack)` matched `"DAGGER".equalsIgnoreCase(def.category())`, falsely accepting `shadow_dagger` (`IRON_SWORD`) as a plant-fiber knife.
- **A14-09:** `NoTreePunchingModule.onLeafDrop` called `world.dropItemNaturally(...)` without registering the spawned `Item` in `event.getItems()`.

## 5. Files Changed

- `src/main/java/dev/rlcraft/extreme/survival/sleep/SleepModule.java` (`A14-01`)
- `src/main/java/dev/rlcraft/extreme/survival/firstaid/BodyHealthMath.java` (`A14-02`)
- `src/main/java/dev/rlcraft/extreme/core/util/EffectUtil.java` (`A14-03`)
- `src/main/java/dev/rlcraft/extreme/survival/firstaid/FirstAidModule.java` (`A14-02`, `A14-03`)
- `src/main/java/dev/rlcraft/extreme/weapon/ItemsModule.java` (`A14-04`)
- `src/main/java/dev/rlcraft/extreme/earlygame/NoTreePunchingModule.java` (`A14-05`, `A14-09`)
- `src/test/java/dev/rlcraft/extreme/Phase15DefectRepairTest.java` (new unit test suite)
- `documentation/PHASE-1.5-GAMEPLAY-DEFECT-REPAIR-REPORT.md` (this report)

## 6. Implementation Details

- **A14-01 (`SleepModule.java`):**
  - Added `lastSleepHealDay` (`ConcurrentHashMap<UUID, Long>`), cleared in `onDisable()`, `onQuit()`, and `onDeath()`.
  - Added pure helpers `isValidSleepCompletion(long worldTime)` (`< 2000L || > 22000L`) and `canGrantSleepHeal(Long lastHealedDay, long currentWorldDay)`.
  - Calls `FirstAidService.applySleepHeal(player)` only after valid morning completion and per-day deduplication.
- **A14-02 (`BodyHealthMath.java`, `FirstAidModule.java`):**
  - Added `BodyHealthMath.headBlindnessDurationTicks(double)` (`>=6.0→50`, `>=3.0→30`, else `0`) and `BodyHealthMath.bodyNauseaDurationTicks(double)` (`>=6.0→100`, `>=3.0→50`, else `0`).
  - Wired both into the non-fatal damage path of `FirstAidModule.onDamage` via `applyOwnedEffect(...)`. Kept `head.nausea = false`.
  - Removed the dead `nausea` local variable in `tickDebuffs` and routed `head.blindness` through `applyThresholdDebuff`.
- **A14-03 (`EffectUtil.java`, `FirstAidModule.java`):**
  - Added pure helpers `EffectUtil.shouldApplySafe(...)` and `EffectUtil.shouldRemoveOwned(...)`.
  - Updated `EffectUtil.applySafe(...)` to return `boolean` (source-compatible with existing callers) so callers record ownership only when the effect was actually applied.
  - Added `ownedEffects` (`Map<UUID, Set<PotionEffectType>>`) in `FirstAidModule`, cleaned on `onDisable()` and `onQuit()`. Cleanup only removes short ambient effects (`<= 80` ticks) owned by the plugin.
- **A14-04 (`ItemsModule.java`):**
  - Added `SleepBagOutcome` enum (`SUCCESS_SKIP_NIGHT`, `FAIL_DAYTIME`, `FAIL_MONSTERS`, `FAIL_COOLDOWN`, `FAIL_OTHERS_AWAKE`) and `evaluateSleepingBagEligibility(...)`.
  - Only `SUCCESS_SKIP_NIGHT` triggers `reduceFatigue(100.0)`, `applySleepHeal(player)`, `setTime(1000L)`, weather clear, and cooldown.
- **A14-05 (`NoTreePunchingModule.java`):**
  - Added `isKnifeItemId(String customItemId)` returning `"flint_knife".equals(customItemId)`.
  - Delegated `isKnife(ItemStack)` to `isKnifeItemId(def.id())`, removing the `DAGGER` category match.
- **A14-09 (`NoTreePunchingModule.java`):**
  - Added `shouldAddLeafStick(boolean alreadyHasStick, double roll, double chance)` (`!alreadyHasStick && roll < chance`).
  - Registered the spawned stick entity via `event.getItems().add(stick)` while preserving all unrelated vanilla drops and the `0.3` probability.

## 7. Tests Added

New test class: `src/test/java/dev/rlcraft/extreme/Phase15DefectRepairTest.java` (**8 tests, 8 passed**):

1. `a14_01_validSleepCompletionChecksMorningWindow()`
2. `a14_01_canGrantSleepHealPreventsDuplicateSameDay()`
3. `a14_02_headBlindnessAndBodyNauseaMatchFirstAidConfig()`
4. `a14_03_shouldApplySafePreservesStrongerOrLongerEffects()`
5. `a14_03_shouldRemoveOwnedOnlyClearsShortAmbientOwnedEffects()`
6. `a14_04_sleepingBagValidatesAllConditionsBeforeSuccess()`
7. `a14_05_onlyFlintKnifeQualifiesAsKnife()`
8. `a14_09_shouldAddLeafStickRespectsProbabilityAndPreventsDuplicates()`

## 8. Build Results

Command: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew clean build --no-daemon`

- **Result:** `BUILD SUCCESSFUL in 16s`
- **Artifact:** `build/libs/RLCraft-1.0.0.jar` (`301,628 bytes`)
- **Compiler warnings:** 3 pre-existing Paper 26.3 warnings (out of scope for Phase 1.5):
  - `RealisticTorchModule.java:116`: `RecipeChoice.ExactChoice(List<ItemStack>)` deprecated for removal
  - `ItemsModule.java:159`: `RecipeChoice.ExactChoice(List<ItemStack>)` deprecated for removal
  - `MobModule.java:228`: `LivingEntity#setRemoveWhenFarAway(boolean)` deprecated
- **Total JUnit tests:** **22 / 22 PASSED** (14 existing regression + 8 new Phase 1.5 tests)

## 9. Paper 26.3 Validation

Isolated test directory: `/tmp/rlcraft-p15-server` (port `25579`, offline mode, fresh SQLite DB).

- **Paper version:** `26.3-278-ver/26.3@3ea487e (2026-12-23T17:38:36Z) (Implementing API version 26.3.build.278-stable)`
- **Startup:** `Done (20.151s)!` — `RLCraft 1.0.0 đã bật (846 ms). Lưu trữ: SQLite (data.db, schema v3).`
- **Schema migrations:** `v1 → v2 → v3` executed cleanly.
- **Loaded assets:** `23` custom items, `6` custom mobs, `1` dungeon structure (`.nbt`), `7` custom crafting recipes.
- **Modules (boot):** `firstaid✔ conditions✔ temperature✔ thirst✔ sleep✔ no_tree_punching✔ realistic_torches✔ progression✔ mobs✔ dungeons✔ events✔ items✔ ui✔` (13/13)
- **`rlcraft debug`:** `RLCraft Debug | v1.0.0` (`firstaid [BẬT]`)
- **`rlcraft reload`:** `Đã tải lại cấu hình an toàn trong 168ms.` — 13/13 modules `✔`
- **`rlcraft season`:** `Mùa hiện tại: Xuân | Ngày 1/21 | Ảnh hưởng nhiệt: +0.0°`
- **Shutdown:** `Stopping server` → `Disabling RLCraft v1.0.0` (exit code `0`)
- **Plugin errors/exceptions:** `0` (the single `ERROR: No key layers in MapLike[{}]` line comes from vanilla flat-world config in the temp `server.properties`, not the plugin).

## 10. Regression Results

All existing regression suites passed alongside the new tests:
- `SqliteStorageTest`: 3/3 PASSED (schema round-trip, V1→V3 migration with backup preserving skill XP, newer schema rejection)
- `YamlStorageAndPhase1Test`: 3/3 PASSED (8 body parts persistence, 8 skills + legacy `COMBAT` parsing, deterministic season cycle)
- `BodyHealthMathTest`: 7/7 PASSED (all 8 regions default to 6 HP, fatal head/body, overflow chains, hit height zones, sleep heal 50%, debuff threshold boundaries)
- `LevelCurveTest`: 1/1 PASSED
- **Resource Pack Integrity:** `releases/RLCraft-ResourcePack-1.0.0.zip` — `28,511 bytes`, SHA-1 `b53bd04c17fe2e153563cdcc087124f9ea71fa0a`, `testzip() = None`, `78` entries, `23` custom item models.

## 11. Known Limitations

- **No graphical Minecraft client test:** Rendering, HUD visuals, interactive bed/sleeping-bag animations, and live multiplayer two-account tests remain unverified until tested with real clients.
- **Unit test scope:** Pure static decision helpers were tested deterministically without a live Bukkit mock framework (`MockBukkit`).
- **Out-of-scope defects retained:** `A14-06`, `A14-07`, `A14-08`, and `A14-10` were intentionally left untouched.
- **Phase 0 status:** Still `BLOCKED` pending remaining unverified RLCraft v2.9.3 source data.
- **1:1 Parity claim:** Not claimed.
