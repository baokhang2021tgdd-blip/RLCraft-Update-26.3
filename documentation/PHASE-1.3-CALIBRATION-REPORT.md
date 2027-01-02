# Phase 1.3 — Calibration Report (`RLCraft-Update-26.3`)

## 1. Executive Summary
- **Final Verdict:** **`CALIBRATION COMPLETE`** *(calibrated strictly against verified official `RLCraft 1.12.2 - Release v2.9.3.zip` configs for all 10 items `C01–C10`; no Phase 2 work started, no unrelated gameplay added, no player data reset, no third-party archive committed).*
- **Branch:** `phase-1.3-calibration`
- **Tag:** `v1.1.2-phase1-calibration`
- **Phase 0 status:** Remains **`DATA EXTRACTION PARTIAL`** (not marked `PASS`).
- **In-game client status:** **`NOT TESTED`** (no graphical Minecraft 26.3 client in this headless Linux VM).

## 2. Before / After Commit Hashes
- **Before (baseline extraction commit):** `4eb4b23`
- **After:** Recorded on branch `phase-1.3-calibration` at tag `v1.1.2-phase1-calibration`.

## 3. C01–C10 Calibration Matrix

| ID | System | Original `v2.9.3` (`VERIFIED`) | Before | After | Source Config Evidence | Test Coverage |
|---|---|---|---|---|---|---|
| **C01** | First Aid `maxHealth` (8 regions) | All 8 regions = **`6`** | Body=`6`, other 7=`4` | **All 8 = `6.0`** | `overrides/config/firstaid.cfg` lines 53–81 | `BodyHealthMathTest#allEightRegionsDefaultToSixHp` |
| **C02** | First Aid `head.nausea` | **`false`** (`blindness=true`) | `nausea` applied on head | **Removed** (head `blindness` preserved) | `overrides/config/firstaid.cfg` lines 207–209 | Code verified (`FirstAidModule.tickDebuffs`) |
| **C03** | First Aid `sleepHealPercentage` | **`0.50`** (*"% of max health restored when sleeping"*) | Fixed `+1.0` HP | **`maxHp * 0.50`** (`3.0` HP on 6.0 max) | `overrides/config/firstaid.cfg` lines 193–196 | `BodyHealthMathTest#sleepHealPercentageMatchesOriginal` |
| **C04** | First Aid debuff thresholds | Arms: `<=0.01→2, <=0.21→1`; Legs/Feet: `<=0.01→4, <=0.21→2, <=0.41→1`; Body: `<=0.11→2, <=0.21→1` | `< 0.30` amp `0/1` | **Exact thresholds** + safe cleanup when recovered | `overrides/config/firstaid.cfg` lines 295–371 | `BodyHealthMathTest#debuffThresholdBoundariesMatchFirstAidCfg` |
| **C05** | Realistic Torches `burnoutTime` | **`576000` ticks = `28800s` (8h)** | `3600s` (1h) | **`28800s`** (preserved in `torches.yml`) | `overrides/config/realistictorches.cfg` | Paper 26.3 double-boot (`burnSeconds=28800`, `trackedTorches=2`) |
| **C06** | NTP `flintKnappingChance` | **`0.6`** | `0.35` | **`0.6`** | `overrides/config/notreepunching.cfg` line 30 | Paper 26.3 (`knapChance=0.6`) |
| **C07** | NTP `tallGrassDropPlantFiberChance` | **`0.5`**, **knife only** | `0.45`, any tool | **`0.5`**, **knife only** (`flint_knife` / `DAGGER`) | `overrides/config/notreepunching.cfg` lines 47–50 | Paper 26.3 (`fiberChance=0.5`) |
| **C08** | NTP `leavesStickDropChance` | **`0.3`** | Not implemented | **`0.3`** via `BlockDropItemEvent` (no duplicate sticks, preserves vanilla drops) | `overrides/config/notreepunching.cfg` line 40 | Paper 26.3 (`leavesStickChance=0.3`) |
| **C09** | Serene Seasons duration | `Sub Season Duration=7` × 3 = **`21` days/season** | `24` days/season | **`21` days/season** | `overrides/config/sereneseasons/seasons.cfg` line 34 | `YamlStorageAndPhase1Test#seasonCyclesDeterministically` + Paper 26.3 (`Ngày 1/21`) |
| **C10** | SimpleDifficulty mid-season offsets | `Spring=0, Summer=+5, Autumn=0, Winter=-14` | `0, +12, -2, -16` | **`0.0, +5.0, 0.0, -14.0`** | `overrides/config/simpledifficulty.cfg` lines 237–252 | `YamlStorageAndPhase1Test#seasonCyclesDeterministically` |

## 4. Changed Files & Reasons
- `src/main/java/dev/rlcraft/extreme/survival/firstaid/BodyPart.java` — C01 (all 8 default max HP → `6.0`).
- `src/main/java/dev/rlcraft/extreme/survival/firstaid/BodyHealthMath.java` — C03 (`sleepHealAmount`) & C04 (exact `armFatigueStrength`, `legSlownessStrength`, `bodyWeaknessStrength`).
- `src/main/java/dev/rlcraft/extreme/survival/firstaid/FirstAidService.java` — C03 (`getSleepHealPercentage`, `applySleepHeal`).
- `src/main/java/dev/rlcraft/extreme/survival/firstaid/FirstAidModule.java` — C02 (disable head nausea), C03 (`applySleepHeal`), C04 (exact debuff thresholds + cleanup of short ambient debuffs only).
- `src/main/java/dev/rlcraft/extreme/weapon/ItemsModule.java` — C03 (`SLEEPING_BAG` delegates to `FirstAidService.applySleepHeal`).
- `src/main/java/dev/rlcraft/extreme/earlygame/RealisticTorchModule.java` — C05 (`28800s` default burnout).
- `src/main/java/dev/rlcraft/extreme/earlygame/NoTreePunchingModule.java` — C06 (`0.6`), C07 (`0.5` knife-only), C08 (`0.3` deduplicated `BlockDropItemEvent`).
- `src/main/java/dev/rlcraft/extreme/survival/temperature/Season.java` — C09 (`DEFAULT_DAYS_PER_SEASON = 21`) & C10 (`0.0, +5.0, 0.0, -14.0`).
- `src/main/java/dev/rlcraft/extreme/survival/temperature/TemperatureModule.java` & `src/main/java/dev/rlcraft/extreme/command/RLCraftCommand.java` — C09 (use `Season.DEFAULT_DAYS_PER_SEASON`).
- `src/main/resources/config.yml` — C01, C03, C05, C06, C07, C08, C09 calibrated defaults with `[VERIFIED]` provenance comments (`damage-scale` explicitly kept `[UNVERIFIED]`).
- `src/test/java/dev/rlcraft/extreme/survival/firstaid/BodyHealthMathTest.java` & `src/test/java/dev/rlcraft/extreme/data/YamlStorageAndPhase1Test.java` — deterministic unit tests for C01, C03, C04, C09, C10.
- `releases/RLCraft-1.0.0.jar` — rebuilt calibrated binary.

## 5. Build & Test Results
- **`./gradlew clean build --no-daemon`:** **`BUILD SUCCESSFUL`** (26s, 0 errors, 3 pre-existing Paper API warnings from D11: `RecipeChoice.ExactChoice` ×2, `LivingEntity#setRemoveWhenFarAway` ×1).
- **JUnit 5 tests:** **`14/14 PASSED`**:
  - `SqliteStorageTest`: 3/3 (including `V1→V3`, `COMBAT:150.0` & `COMBAT:0.0`, 8 `bodyParts` round-trip)
  - `YamlStorageAndPhase1Test`: 3/3 (8 `bodyParts`, 8 `SkillType` + legacy `COMBAT`, 21-day `Season` & `0/+5/0/-14` offsets)
  - `LevelCurveTest`: 1/1
  - `BodyHealthMathTest`: 7/7 (all 8 regions = `6.0`, overflow, fatal head, sleep heal 50%, exact C04 boundaries, hit-height mapping)
- **SnakeYAML:** **`6/6` OK** (`config.yml`, `items.yml`, `messages.yml`, `mobs.yml`, `plugin.yml`, `structures.yml`).
- **Resource Pack integrity:** `23` models, `78` entries, `testzip()=None`.

## 6. Paper 26.3 Startup & Restart Results
- **Isolated server:** `/tmp/rlcraft-cal-server` (port `25577`, Java 25, Paper `26.3-278-ver/26.3@3ea487e`).
- **`CAL_BOOT1` (`872 ms`):** `v1→v2→v3` migrations OK, `23` items, `7` recipes, `13/13` modules `✔`, `Mùa hiện tại: Xuân | Ngày 1/21 | Ảnh hưởng nhiệt: +0.0°`, `fiberChance=0.5`, `knapChance=0.6`, `leavesStickChance=0.3`, `trackedTorches=2`, `burnSeconds=28800`, 0 errors.
- **`CAL_BOOT2` (`902 ms`):** All calibrated values + `2/2` torches reloaded cleanly from `torches.yml`, 0 errors.

## 7. Regression Analysis
- No player data reset; existing SQLite V3 schema and YAML storage format are fully preserved.
- Legacy `COMBAT` → `ATTACK` migration and alias behavior verified unchanged.
- Existing First Aid `damage-scale: 0.65` left untouched as `[UNVERIFIED]`.

## 8. Known Limitations
1. **No in-game Minecraft client test** (`NOT TESTED` in this headless VM).
2. **Sub-season interpolation:** `simpledifficulty.cfg` also specifies Early/Mid/Late sub-season offsets (e.g. `SeasonLateWinter=-7`); C10 calibrates the requested mid-season values (`0, +5, 0, -14`).
3. **Existing `config.yml` on already-deployed servers:** admins keep their existing file (no overwrite policy); updated calibrated defaults apply to new installs or manually updated keys.
4. **3 pre-existing Paper 26.3 deprecation warnings** (D11) remain unchanged.
5. **1:1 parity NOT claimed:** Phase 0 remains `DATA EXTRACTION PARTIAL` and Phases 2–8 are not started.
