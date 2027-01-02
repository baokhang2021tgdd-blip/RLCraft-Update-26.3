# Phase 1.4 — Independent Audit & Client Verification Report (`RLCraft-Update-26.3`)

## 1. Executive Summary
- **Final Verdict:** **`AUDIT PARTIAL`** *(strictly AUDIT-ONLY; zero gameplay code modified; does NOT claim 1:1 RLCraft parity; Phase 0 remains `DATA EXTRACTION PARTIAL`; Phase 2 NOT STARTED).*
- **Key outcome:** Independent source inspection verified that most numerical constants calibrated in Phase 1.3 (`C01`, `C05`, `C06`, `C08`, `C09`, `C10`) match the official `RLCraft v2.9.3` configs and build/boot cleanly on Paper 26.3 (`14/14` JUnit tests PASSED, `881 ms` startup, `13/13` modules enabled). **However**, skeptical line-by-line review uncovered **10 real defects/gaps (`A14-01` through `A14-10`)** — including **3 `HIGH`** parity/behavior defects in `FirstAid` sleep healing & debuff handling, and a multiplayer free-heal exploit in `SLEEPING_BAG` (`A14-04`). Real Minecraft client and 2-account multiplayer testing are **`BLOCKED` / `NOT TESTED`** in this headless VM.

## 2. Repository & Commit Information
- **Repository:** `https://github.com/baokhang2021tgdd-blip/RLCraft-Update-26.3`
- **Base calibration commit / tag:** `740ddf2` (`v1.1.2-phase1-calibration`) on `phase-1.3-calibration`
- **Audit branch:** `phase-1.4-independent-audit`
- **Original baseline:** `RLCraft 1.12.2 - Release v2.9.3.zip` (CurseForge `285109` / `4612979`, SHA-256 `5caa25d31f47f4ac69846e4faa741811baa9239804747769f6d54f7b1bbf1291`)
- **Runtime:** OpenJDK `25.0.5.1`, Paper `26.3-278-ver/26.3@3ea487e`, plugin `RLCraft 1.0.0`

## 3. C01–C10 Independent Audit Matrix

| ID | Calibration Item | Status | Independent Evidence & Finding |
|---|---|---|---|
| **C01** | First Aid `maxHealth` (all 8 = `6`) | **`PASS`** *(unit + code)* | `BodyPart.java` lines 10–17 & `config.yml` all set `6.0`; `BodyHealthMathTest#allEightRegionsDefaultToSixHp` PASSED. |
| **C02** | First Aid `head.nausea = false`, `blindness = true` | **`PARTIAL`** | Head `nausea` removed and `head.blindness` kept (`FirstAidModule.java:392-395`), **but** `body.nausea = true` in `firstaid.cfg` was dropped (`A14-02`) and `blindness` has no damage-taken trigger / cleanup (`A14-03`). |
| **C03** | First Aid `sleepHealPercentage = 0.50` | **`PARTIAL`** | Formula `maxHp * 0.50` matches `firstaid.cfg` comment (*"% of max health restored when sleeping"*). **Defects:** (1) `SleepModule.onBedLeave` does **NOT** call `applySleepHeal` (`A14-01`); (2) `ItemsModule.java:294` calls `applySleepHeal` **before** checking `awakeOthers > 0`, enabling repeated free healing in multiplayer (`A14-04`). |
| **C04** | First Aid debuff thresholds | **`PARTIAL`** | `BodyHealthMath` matches every boundary verbatim (`BodyHealthMathTest#debuffThresholdBoundariesMatchFirstAidCfg` PASSED). **Defect:** `applyThresholdDebuff` calls `player.addPotionEffect` directly instead of `EffectUtil.applySafe`, risking overwriting stronger external potions (`A14-03`). |
| **C05** | Realistic Torches (`576000` ticks = `28800s`) | **`PASS`** *(server + code)* | `RealisticTorchModule.java` defaults to `28800L`; Paper 26.3 logs `burnSeconds=28800`. Persistence via `torches.yml` verified in Phase 1.2/1.3. |
| **C06** | NTP `flintKnappingChance = 0.6` | **`PASS`** *(config + server)* | `NoTreePunchingModule.java` & `config.yml` set `0.6`; Paper 26.3 logs `knapChance=0.6`. Client feel: `NOT TESTED`. |
| **C07** | NTP `tallGrassDropPlantFiberChance = 0.5` (knife only) | **`FAIL`** *(edge-case defect)* | Probability `0.5` matches (`fiberChance=0.5`), **but** `isKnife()` matches `"DAGGER".equalsIgnoreCase(def.category())`, which erroneously treats `shadow_dagger` (`IRON_SWORD`) as a knife (`A14-05`). |
| **C08** | NTP `leavesStickDropChance = 0.3` | **`PARTIAL`** | Chance `0.3` matches (`leavesStickChance=0.3`), uses `BlockDropItemEvent` and checks for existing sticks; **minor issue:** spawns stick directly into world instead of adding to `event.getItems()` (`A14-09`). |
| **C09** | Serene Seasons (`7×3 = 21` days/season) | **`PASS`** *(unit + server)* | `Season.DEFAULT_DAYS_PER_SEASON = 21`, `config.yml` `days-per-season: 21`, Paper 26.3 logs `Ngày 1/21`, `YamlStorageAndPhase1Test` PASSED. |
| **C10** | Seasonal temperature offsets (`0, +5, 0, -14`) | **`PARTIAL`** | Mid-season values match `simpledifficulty.cfg` and `TemperatureModule` adds them to `calculator.calculate(...)`. **Gap:** lacks Early/Mid/Late sub-season offsets (`A14-07`). |

## 4. Full Phase 1 Module Audit (A–F)

| Module | Verified | Partial / Missing | Defects | Testing Limits |
|---|---|---|---|---|
| **A. First Aid** | 8 regions (`6.0` max), overflow math, fatal Head/Body, `AVERAGE_ALL` sync ratio, SQLite/YAML 8-part round-trip | Timed bandage/plaster (`applyTime`), `body.nausea`, vanilla bed sleep heal, `damage-scale: 0.65` still `[UNVERIFIED]` | `A14-01`, `A14-02`, `A14-03`, `A14-08` | In-game combat/HUD/respawn `NOT TESTED` |
| **B. Temperature & Thirst** | 21-day season cycle, mid-season offsets, Armor Liner PDC, campfire purify, `PARASITES` condition | Sub-season offsets, Rain Collector, Charcoal Filter, biome table calibration | `A14-07` | 5-biome in-game test `NOT TESTED` |
| **C. Torches** | `28800s` burnout, `torches.yml` persistence, 2 relight recipes (`COAL`/`CHARCOAL`) | `matchbox` item, `world.generateLitTorches` | `A14-10` | Real block burn-out `NOT TESTED` |
| **D. Sleeping Bag** | Night check, `8×5×8` monster check, `awakeOthers` skip-night guard | Multiplayer exploit (`applySleepHeal` & fatigue reset before `awakeOthers` check); no group resting tracker | `A14-04` | 2-client test `BLOCKED` |
| **E. Reskillable (8 skills)** | `SkillType` 8 enums, `COMBAT→ATTACK` lossless migration (`150.0` & `0.0`), `ItemFactory.skillLabel` | **`FARMING`, `BUILDING`, `AGILITY` have zero XP award triggers**; no passive traits yet | `A14-06` | In-game XP/GUI `NOT TESTED` |
| **F. Items & Recipes** | `23` items, `23` unique CMDs (`100001..100023`), `23` models, `testzip()=None`, `7` registered recipes | `shadow_dagger` matched as NTP knife; `ExactChoice` deprecated-for-removal | `A14-05`, `A14-10` | Client rendering `NOT TESTED` |

## 5. Client Verification Results
- **Status:** **`NOT TESTED`** (this remote Linux VM is headless and has no Minecraft Java `26.3` client).
- **Manual test procedure for user:**
  1. Start Paper `26.3` (Java `25`) with `RLCraft-1.0.0.jar` from `v1.1.2-phase1-calibration`.
  2. Load `RLCraft-ResourcePack-1.0.0.zip` (`SHA-1: b53bd04c17fe2e153563cdcc087124f9ea71fa0a`) on MC Java `26.3`.
  3. Verify all 23 custom item textures, Flint knapping/crafting, Torch relight with Coal/Charcoal, `/rlc body` healing with Bandage/Golden Apple, First Aid debuffs/sync across fall/melee/drowning, 5 biomes + Armor Liners, `/rlc season`, and Sleeping Bag alone & near mobs.

## 6. Multiplayer Verification Results
- **Status:** **`BLOCKED`** — fewer than two real Minecraft Java accounts are available in this environment. No simulated results claimed.

## 7. Build & Regression Test Results
- **`./gradlew clean build --no-daemon`:** **`BUILD SUCCESSFUL`** (15s, 0 errors, 3 Paper API warnings: `RecipeChoice.ExactChoice` ×2, `LivingEntity#setRemoveWhenFarAway` ×1).
- **JUnit 5:** **`14/14 PASSED`** (`SqliteStorageTest` ×3, `YamlStorageAndPhase1Test` ×3, `LevelCurveTest` ×1, `BodyHealthMathTest` ×7).
- **Resource Pack check:** `models=23, entries=78, testzip()=None`.
- **Independent Paper 26.3 startup (port `25578`):** `v1→v2→v3` migrations OK, `23` items, `6` mobs, `1` dungeon template, `7` recipes, `13/13` modules `✔` (`881 ms`), `Ngày 1/21`, `parts=8`, `scale=0.65`, `fiberChance=0.5`, `knapChance=0.6`, `leavesStickChance=0.3`, `burnSeconds=28800`, 0 errors.

## 8. Defect Register (NO code modified — awaiting authorization)

| ID | Severity | Module | Evidence & Actual Behavior | Expected Behavior | Recommended Fix |
|---|---|---|---|---|---|
| **A14-01** | **`HIGH`** | `SleepModule` / `FirstAid` | `SleepModule.onBedLeave` resets fatigue only; never calls `FirstAidService.applySleepHeal(player)`. | Vanilla bed sleep restores `sleepHealPercentage` (`50%`) of max HP per region. | Call `FirstAidService.applySleepHeal(player)` in `SleepModule.onBedLeave` when night passed. |
| **A14-02** | **`HIGH`** | `FirstAidModule` | `FirstAidModule.java:367` has unused `nausea` variable; `body.nausea = true` from `firstaid.cfg` (`damageTaken: 6.0→100t, 3.0→50t`) is unimplemented. | Taking damage to `BODY` triggers `nausea` per `firstaid.cfg`; `head.nausea` stays `false`. | Trigger `body.nausea` & `head.blindness` from `onDamage` damage-taken amounts matching `firstaid.cfg`. |
| **A14-03** | **`HIGH`** | `FirstAidModule` | `applyThresholdDebuff` calls `player.addPotionEffect` directly (can clobber external potions); `blindness` lacks cleanup. | Preserve stronger/longer external potions and cleanly clear First Aid debuffs on recovery. | Track/use `EffectUtil.applySafe` and manage `blindness` through the same safe cleanup path. |
| **A14-04** | **`MEDIUM`** | `ItemsModule` (`SLEEPING_BAG`) | `ItemsModule.java:292-295` resets fatigue & calls `applySleepHeal` **before** checking `if (awakeOthers > 0)`. | Do not grant repeatable full sleep heal / 100% fatigue reset every 10s when night is not skipped. | Move sleep heal & full fatigue reset inside the night-skip branch (or add proper rest cooldown). |
| **A14-05** | **`MEDIUM`** | `NoTreePunchingModule` | `isKnife()` matches `"DAGGER".equalsIgnoreCase(def.category())`, so `shadow_dagger` (`IRON_SWORD`) drops `plant_fiber`. | Only actual knives (`flint_knife` / configured knife list) trigger `plant_fiber` drops. | Restrict `isKnife()` to `flint_knife` (or explicit `knife` tag/list). |
| **A14-06** | **`MEDIUM`** | `ProgressionModule` | Only 5 skills award XP (`ATTACK, DEFENSE, MINING, GATHERING, MAGIC`); `FARMING`, `BUILDING`, `AGILITY` have no XP triggers. | All 8 Reskillable skills earn XP through gameplay. | Add XP hooks in Phase 2 (or dedicated pre-Phase-2 patch) for `FARMING`, `BUILDING`, `AGILITY`. |
| **A14-07** | **`MEDIUM`** | `Season` / `TemperatureModule` | Flat Mid-season offsets (`0, +5, 0, -14`) used for all 21 days. | Early/Mid/Late sub-season offsets matching `simpledifficulty.cfg` (e.g. `SeasonLateWinter=-7`). | Add `SubSeason` (7 days each) reading Early/Mid/Late values from `simpledifficulty.cfg`. |
| **A14-08** | **`MEDIUM`** | `FirstAidModule` | `bandage` heals instantly (`4.0`); `plaster` item missing; `damage-scale: 0.65` still `[UNVERIFIED]`. | Timed `applyTime`/`secondsPerHeal`/`totalHeals` for `bandage` and `plaster`. | Implement timed healing queue & `plaster` item calibrated to `firstaid.cfg`. |
| **A14-09** | **`LOW`** | `NoTreePunchingModule` | `onLeafDrop` calls `dropItemNaturally` instead of adding to `event.getItems()`. | Prefer registering dropped item in `event.getItems()` for plugin interoperability. | Spawn `Item` and add to `event.getItems()` (or document if API forbids mutation). |
| **A14-10** | **`LOW`** | `RealisticTorch` / Paper API | Missing `matchbox` & `world.generateLitTorches`; 3 deprecation warnings (`ExactChoice` ×2, `setRemoveWhenFarAway` ×1). | Track against future Paper 26.x API updates. | Keep monitored; no blocker on build 278. |

## 9. Known Limitations
- Headless Linux VM: no Minecraft Java `26.3` client, no 2-account multiplayer test.
- Phase 0 remains **`DATA EXTRACTION PARTIAL`**; Phase 1.3 `CALIBRATION COMPLETE` only covered the 10 requested numeric items, not full 1:1 parity across all RLCraft systems.

## 10. Recommended Next Steps
1. Approve a focused **Phase 1.5 defect-fix pass** for `A14-01`, `A14-02`, `A14-03`, `A14-04`, `A14-05` (and optionally `A14-07`/`A14-09`).
2. Run the manual MC Java `26.3` client & 2-player checklist (Section 5–6).
3. Only after those pass, begin **Phase 2** (Reskillable 8-skill XP/traits, Level Up! Reloaded, Random Spawn, Waystones, Death Scroll).

---

## Final Verdict: **`AUDIT PARTIAL`**
