# PHASE 1.6 — REMAINING PARITY GAPS REPAIR REPORT

## 1. Executive Summary

Phase 1.6 addressed the remaining four audit items (`A14-06`, `A14-07`, `A14-08`, `A14-10`) from the Phase 1.4 Independent Audit (`df2bbd0`) against verified original **RLCraft v2.9.3** configuration files.

- **Defects resolved (`FIXED`):** **1 / 4** (`A14-07`)
- **Defects partially resolved (`PARTIAL`):** **2 / 4** (`A14-08`, `A14-10`)
- **Defects blocked on missing original spec (`BLOCKED`):** **1 / 4** (`A14-06`)
- **Tag `v1.1.4-phase1-parity-repair`:** **NOT created** (not all 4 authorized defects are `FIXED`).
- **Phase 2 started:** No.
- **Graphical Minecraft client testing:** Not performed (no real client available).
- **Final Verdict:** **`REPAIR PARTIAL`**

## 2. Before and After Commit Hashes

- **Branch:** `phase-1.6-remaining-parity-gaps`
- **Base commit (Phase 1.5 repair):** `e8c15db` (tag `v1.1.3-phase1-defect-repair`)
- **Phase 1.4 audit baseline:** `df2bbd0`
- **Commit hash:** Recorded in the final response after committing this report.

## 3. Audit & Repair Matrix (`A14-06` through `A14-10`)

| ID | Summary | Status | Notes |
|---|---|---|---|
| **A14-06** | Missing XP triggers (`FARMING`, `BUILDING`, `AGILITY`) | **BLOCKED** | Official `reskillable.cfg` uses vanilla XP levels via the Level-Up button — it does NOT define action-based XP award tables. No XP numbers were invented. |
| **A14-07** | Seasonal temperature (`Early` / `Mid` / `Late`) | **FIXED** | Implemented all 12 verified sub-season offsets from `simpledifficulty.cfg` and 7-day sub-seasons (21 days/season) from `sereneseasons/seasons.cfg`. |
| **A14-08** | First Aid healing system (`bandage` / `plaster` HoT) | **PARTIAL** | Implemented verified `firstaid.cfg` `internalhealing` HoT queue (`bandage`: `3000ms / 4s / 6×1.0HP`, `plaster`: `2000ms / 2s / 3×1.0HP`), single 20-tick scheduler, death/quit/disable cleanup, and wired `BANDAGE` consumable. `damage-scale=0.65` remains `UNVERIFIED`; `plaster` item/resource-pack entry deferred to preserve the 23/23 pack. |
| **A14-10** | Matchbox, `world.generateLitTorches`, Paper API warnings | **PARTIAL** | Verified `world.generateLitTorches=false` added to `config.yml`, `RealisticTorchModule`, and `debugInfo()` with duplicate-tracking guard. `matchbox` (`createsFire=true`, `durability=64`) has no crafting recipe in `overrides/scripts/` and no resource-pack asset. 3 Paper 26.3 compiler warnings remain because no safe non-breaking replacement exists. |

## 4. Original Source Evidence (RLCraft v2.9.3 Archive)

- **`config/reskillable.cfg`:** Defines `S:"Skill Locks"` and `B:"Enable Level-Up Button"=true` — no action-based XP award configuration exists for `FARMING`, `BUILDING`, or `AGILITY`.
- **`config/sereneseasons/seasons.cfg`:**
  - `I:"Day Duration"=24000`
  - `I:"Starting Sub Season"=1` (`Early Spring`)
  - `I:"Sub Season Duration"=7` (`21` days per season)
- **`config/simpledifficulty.cfg` (`"serene seasons"` section, lines 193–253):**
  - Spring: `Early=-3`, `Mid=0`, `Late=+2`
  - Summer: `Early=+3`, `Mid=+5`, `Late=+3`
  - Autumn: `Early=+2`, `Mid=0`, `Late=-3`
  - Winter: `Early=-7`, `Mid=-14`, `Late=-7`
- **`config/firstaid.cfg` (`internalhealing`, lines 391–429):**
  - `bandage`: `applyTime=3000`, `secondsPerHeal=4`, `totalHeals=6` (1 heal = 0.5 heart = `1.0` HP)
  - `plaster`: `applyTime=2000`, `secondsPerHeal=2`, `totalHeals=3` (1 heal = 0.5 heart = `1.0` HP)
- **`config/realistictorches.cfg`:**
  - `B:world.generateLitTorches=false`
  - `B:matchbox.createsFire=true`
  - `I:matchbox.durability=64`
  - `I:torch.burnoutTime=576000`
- **`scripts/Shiv.zs`:** Only references `realistictorches:matchbox` inside a commented-out campfire recipe (lines 1262–1265); no matchbox crafting recipe is present.

## 5. Root Cause

- **A14-06:** Architectural mismatch between the plugin's action-XP progression model and Reskillable v2.9.3's vanilla-XP-level purchasing model.
- **A14-07:** `Season.java` previously applied a single fixed offset per season instead of the 12 `Early`/`Mid`/`Late` sub-season offsets configured in `simpledifficulty.cfg`.
- **A14-08:** `BANDAGE` previously healed instantaneously instead of queueing healing over time with `applyTime`, `secondsPerHeal`, and `totalHeals`.
- **A14-10:** `world.generateLitTorches` was not explicitly configured/tracked, and `RecipeChoice.ExactChoice` / `LivingEntity#setRemoveWhenFarAway` emit Paper 26.3 deprecation warnings without safe drop-in replacements for PDC custom items or mob persistence.

## 6. Files Changed

- `src/main/java/dev/rlcraft/extreme/survival/temperature/Season.java` (`A14-07`)
- `src/main/java/dev/rlcraft/extreme/survival/temperature/TemperatureModule.java` (`A14-07`)
- `src/main/java/dev/rlcraft/extreme/command/RLCraftCommand.java` (`A14-07`)
- `src/main/java/dev/rlcraft/extreme/survival/firstaid/FirstAidService.java` (`A14-08`)
- `src/main/java/dev/rlcraft/extreme/survival/firstaid/FirstAidModule.java` (`A14-08`)
- `src/main/java/dev/rlcraft/extreme/weapon/ItemsModule.java` (`A14-08`)
- `src/main/java/dev/rlcraft/extreme/earlygame/RealisticTorchModule.java` (`A14-10`)
- `src/main/resources/config.yml` (`A14-10`)
- `src/test/java/dev/rlcraft/extreme/Phase16ParityGapsTest.java` (new JUnit 5 test suite)
- `documentation/PHASE-1.6-REMAINING-PARITY-GAPS-REPORT.md` (this report)

## 7. Tests Added

New test class: `src/test/java/dev/rlcraft/extreme/Phase16ParityGapsTest.java` (**5 tests, 5 passed**):

1. `a14_07_allTwelveSubSeasonOffsetsMatchSimpleDifficultyCfg()`
2. `a14_07_subSeasonTransitionsAtExactSevenDayBoundaries()`
3. `a14_08_bandageSpecAndQueueMatchFirstAidCfg()`
4. `a14_08_plasterSpecAndQueueMatchFirstAidCfg()`
5. `a14_10_shouldTrackGeneratedTorchRespectsFlagAndPreventsDuplicates()`

## 8. Build Results

Command: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew clean build --no-daemon`

- **Result:** `BUILD SUCCESSFUL in 24s`
- **Compiler warnings:** 3 pre-existing Paper 26.3 warnings (no safe replacement on `paper-api:26.3.build.278-stable`):
  - `RealisticTorchModule.java:126`: `RecipeChoice.ExactChoice(List<ItemStack>)` deprecated for removal
  - `ItemsModule.java:159`: `RecipeChoice.ExactChoice(List<ItemStack>)` deprecated for removal
  - `MobModule.java:228`: `LivingEntity#setRemoveWhenFarAway(boolean)` deprecated
- **Total JUnit tests:** **27 / 27 PASSED** (14 baseline + 8 Phase 1.5 + 5 Phase 1.6)

## 9. Paper 26.3 Validation

Isolated directory: `/tmp/rlcraft-p16-server` (port `25580`, offline mode, fresh SQLite DB).

- **Paper version:** `26.3-278-ver/26.3@3ea487e (2026-12-23T17:38:36Z) (Implementing API version 26.3.build.278-stable)`
- **Startup:** `Done (20.122s)!` — `RLCraft 1.0.0 đã bật (813 ms). Lưu trữ: SQLite (data.db, schema v3).`
- **Schema migrations:** `v1 → v2 → v3` clean.
- **Loaded assets:** `23` custom items, `6` custom mobs, `1` dungeon structure (`.nbt`), `7` custom crafting recipes.
- **Modules (boot):** 13/13 `✔`
- **`rlcraft debug`:** `RLCraft Debug | v1.0.0`
- **`rlcraft reload`:** `Đã tải lại cấu hình an toàn trong 212ms.` — 13/13 `✔`
- **`rlcraft season`:** `Mùa hiện tại: Đầu Xuân | Ngày 1/21 | Ảnh hưởng nhiệt: -3.0°` (matches `Early Spring = -3.0` from `simpledifficulty.cfg`!)
- **Shutdown:** `Stopping server` → `Disabling RLCraft v1.0.0` (exit code `0`)
- **Plugin errors/exceptions:** `0` (the single `ERROR: No key layers in MapLike[{}]` is vanilla flat-world config in the temp `server.properties`).

## 10. Regression Results

All prior test suites passed with zero changes or weakening:
- `Phase15DefectRepairTest`: 8/8 PASSED
- `SqliteStorageTest`: 3/3 PASSED
- `YamlStorageAndPhase1Test`: 3/3 PASSED
- `BodyHealthMathTest`: 7/7 PASSED
- `LevelCurveTest`: 1/1 PASSED
- `Phase16ParityGapsTest`: 5/5 PASSED
- **Resource Pack:** Unchanged (`releases/RLCraft-ResourcePack-1.0.0.zip`, 23/23 custom models).

## 11. Unresolved Limitations

- **`A14-06` (`BLOCKED`):** Reskillable v2.9.3 has no action-based XP award table for `FARMING`, `BUILDING`, or `AGILITY`. Decision needed on whether to switch to vanilla-XP-level purchasing or keep custom XP rates outside 1:1 claims.
- **`A14-08` (`PARTIAL`):** `damage-scale = 0.65` remains `UNVERIFIED`. Adding a playable `plaster` item requires updating `items.yml` and the Resource Pack (23 → 24 items).
- **`A14-10` (`PARTIAL`):** `matchbox` lacks a crafting recipe in `overrides/scripts/` and a Resource Pack texture. Paper 26.3's 3 deprecation warnings remain until upstream provides PDC-safe / `setPersistenceRequired` replacements.
- **No graphical Minecraft client / 2-account multiplayer test** performed in this environment.
