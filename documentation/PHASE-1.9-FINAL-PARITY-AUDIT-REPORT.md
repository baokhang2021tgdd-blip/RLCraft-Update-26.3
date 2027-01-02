# PHASE 1.9 — FINAL PARITY AUDIT & RELEASE READINESS REPORT

## 1. Executive Summary

Phase 1.9 consolidates all Phase 1 calibration, repair, and parity audits (`Phases 1.3–1.8`) into a single release-readiness assessment against **RLCraft v2.9.3** on **Paper 26.3** (`Java 25`).

- **Audit mode:** Strictly AUDIT-ONLY (zero gameplay code modified, zero assets modified, zero tests removed or weakened).
- **Phase 2 started:** No.
- **Release tag created:** None.
- **Defects `A14-01..A14-10`:** **7 `FIXED`** (`A14-01`, `A14-02`, `A14-03`, `A14-04`, `A14-05`, `A14-07`, `A14-09`), **2 `PARTIAL`** (`A14-08`, `A14-10`), **1 `BLOCKED`** (`A14-06`).
- **Build & Unit Tests:** **`BUILD SUCCESSFUL in 17s`**, **32 / 32 PASSED**.
- **Paper 26.3 Runtime:** **13 / 13 modules `✔`**, reload clean (`270ms`), `0` plugin errors.
- **Resource Pack:** Byte-for-byte identical to Phase 1.3 (`SHA-1: b53bd04c17fe2e153563cdcc087124f9ea71fa0a`).
- **Client & Multiplayer Verification:** **`BLOCKED`** (no MC Java 26.3 client or 2 real accounts).
- **Final Verdict:** **`AUDIT PARTIAL`**

## 2. Repository State

- **Repository:** `https://github.com/baokhang2021tgdd-blip/RLCraft-Update-26.3`
- **Branch:** `phase-1.9-final-parity-audit`
- **Working tree:** Clean prior to adding this report.
- **No history rewritten; no force-push.**

## 3. Starting Commit

- **Base commit (Phase 1.8):** `dc1dd53` (`phase-1.8-progression-item-parity`)
- **Commit chain:** `4eb4b23` (Phase 0 extraction) → `740ddf2` (`v1.1.2-phase1-calibration`) → `df2bbd0` (Phase 1.4 audit) → `e8c15db` (`v1.1.3-phase1-defect-repair`) → `4333308` (Phase 1.6) → `1b4b578` (Phase 1.7) → `dc1dd53` (Phase 1.8) → **Phase 1.9**.

## 4. Consolidated `A14-01` Through `A14-10` Register

| ID | Original Defect | Original Evidence | Current Implementation | Test Coverage | Runtime Verification | Remaining Limitation | Final Status |
|---|---|---|---|---|---|---|---|
| **A14-01** | Vanilla bed sleep didn't heal First Aid | `firstaid.cfg`: `sleepHealPercentage=0.50` | `SleepModule.onBedLeave` calls `applySleepHeal` after valid morning + per-day dedupe | `Phase15DefectRepairTest#a14_01_*` (2 tests) | Paper boot/reload OK; in-game `NOT TESTED` | Client bed UX untested | **FIXED** |
| **A14-02** | `body.nausea=true` unused | `firstaid.cfg`: `body.nausea` (`6.0→100t, 3.0→50t`), `head.nausea=false` | `BodyHealthMath` + `FirstAidModule.onDamage` | `Phase15DefectRepairTest#a14_02_*` | Paper boot/reload OK; in-game `NOT TESTED` | Client visual effect untested | **FIXED** |
| **A14-03** | Direct `addPotionEffect` could clobber external potions | Safety & ownership requirement | `EffectUtil.applySafe` (`boolean`) + `ownedEffects` cleanup | `Phase15DefectRepairTest#a14_03_*` (2 tests) | Paper boot/reload OK; in-game `NOT TESTED` | Live external potion conflict untested | **FIXED** |
| **A14-04** | `SLEEPING_BAG` healed before `awakeOthers > 0` check | Multiplayer safety requirement | `ItemsModule.evaluateSleepingBagEligibility` gates all mutations | `Phase15DefectRepairTest#a14_04_*` | Paper boot/reload OK; 2-player `BLOCKED` | Needs 2 real accounts | **FIXED** |
| **A14-05** | `isKnife()` matched `shadow_dagger` (`DAGGER`) | `notreepunching.cfg`: knife only | `NoTreePunchingModule.isKnifeItemId` strictly `"flint_knife"` | `Phase15DefectRepairTest#a14_05_*` | Paper boot/reload OK; in-game `NOT TESTED` | Client drop test untested | **FIXED** |
| **A14-06** | Missing XP triggers for `FARMING`/`BUILDING`/`AGILITY` | `reskillable.cfg`: `Enable Level-Up Button=true`, `Base Level Cost=1`, `Level Cap=32`, `Level Staggering=1\|1`, `Skill Point Interval=2` | `LevelCurve` (action-XP) kept unchanged; 8 canonical `SkillType` enums present | `Phase17AuditRegressionTest#a14_06_*`, `LevelCurveTest`, `YamlStorageAndPhase1Test` | Paper boot/reload OK | Missing Reskillable JAR/bytecode for exact XP-level cost formula | **BLOCKED** |
| **A14-07** | Fixed seasonal temperature offsets | `simpledifficulty.cfg`: 12 `Early/Mid/Late` values; `seasons.cfg`: 7d × 3 = 21d | `Season.SubSeason` + `TemperatureModule` + `/rlcraft season` | `Phase16ParityGapsTest#a14_07_*` (2), `Phase17AuditRegressionTest#a14_07_*` | Paper `/rlcraft season`: `Đầu Xuân \| Ngày 1/21 \| -3.0°` | None on server/unit level | **FIXED** |
| **A14-08** | Instant bandage, missing plaster, `damage-scale` | `firstaid.cfg`: bandage `3000ms/4s/6×1.0HP`, plaster `2000ms/2s/3×1.0HP`; `Shiv.zs:1168,1170` | `FirstAidModule` HoT queue (`BANDAGE_SPEC`, `PLASTER_SPEC`), single 20-tick task, quit/death/disable cleanup; `BANDAGE` wired | `Phase16ParityGapsTest#a14_08_*` (2), `Phase17AuditRegressionTest#a14_08_*` (3) | Paper boot/reload OK; in-game `NOT TESTED` | `damage-scale=0.65` `UNVERIFIED`; `firstaid:plaster` original texture unavailable in archive | **PARTIAL** |
| **A14-09** | `onLeafDrop` didn't add stick to `event.getItems()` | `notreepunching.cfg`: `leavesStickDropChance=0.3` | `event.getItems().add(stick)` + `shouldAddLeafStick` dedupe | `Phase15DefectRepairTest#a14_09_*` | Paper boot/reload OK; in-game `NOT TESTED` | Live drop interop untested | **FIXED** |
| **A14-10** | Missing `matchbox`, `generateLitTorches`, 3 API warnings | `realistictorches.cfg`: `generateLitTorches=false`, `createsFire=true`, `durability=64`; `fantasticlib/reference/recipes.txt:1472,1476` | `generate-lit-torches: false` + `shouldTrackGeneratedTorch`; no invented `matchbox` recipe; 3 warnings kept | `Phase16ParityGapsTest#a14_10_*` | Paper boot/reload OK | Matchbox recipe ingredients/texture inside missing mod JAR; 3 Paper 26.3 warnings | **PARTIAL** |

## 5. All 13 Module Regression Matrix

| # | Module | Enable/Reload | Cleanup/Persistence | Key Verification | Status |
|---|---|---|---|---|---|
| 1 | `firstaid` | `✔` | `onDisable`/`onQuit`/`onDeath` clear `ownedEffects`, `activeHeals`, `recentResurrect`, `forcingDeath` | 8 regions (`6.0`), HoT queue, safe debuffs | **PARTIAL** (`A14-08`) |
| 2 | `conditions` | `✔` | Player profile backed | Loads/reloads cleanly | **NOT TESTED** (client) |
| 3 | `temperature` | `✔` | `worldOffsets` cleared on disable | 21d cycle, 12 sub-season offsets (`Đầu Xuân: -3.0°`) | **FIXED** (unit + server) |
| 4 | `thirst` | `✔` | Player profile backed | Loads/reloads cleanly | **NOT TESTED** (client) |
| 5 | `sleep` | `✔` | `lastSleepHealDay` cleared on disable/quit/death | Valid completion + per-day dedupe | **FIXED** (unit + server) |
| 6 | `no_tree_punching` | `✔` | Stateless | `flint_knife` strict check, 30% leaf stick via `event.getItems()` | **FIXED** (unit + server) |
| 7 | `realistic_torches` | `✔` | Saves `torches.yml`, clears recipes & map on disable | `28800s`, `generateLitTorches=false` | **PARTIAL** (`A14-10`) |
| 8 | `progression` | `✔` | Profile-backed + V3 `COMBAT→ATTACK` migration | 8 skills, `LevelCurve` (action-XP) | **BLOCKED** (`A14-06`) |
| 9 | `mobs` | `✔` | 6 custom mobs loaded | `setRemoveWhenFarAway` deprecated warning | **PARTIAL** (API warning) |
| 10 | `dungeons` | `✔` | 1 `.nbt` template loaded | Loads/reloads cleanly | **NOT TESTED** (in-game) |
| 11 | `events` | `✔` | DB state table `rlc_event_state` | Loads/reloads cleanly | **NOT TESTED** (in-game) |
| 12 | `items` | `✔` | 23 items, 7 recipes, safe `SLEEPING_BAG` | `ExactChoice` deprecated warning | **PARTIAL** (API warning) |
| 13 | `ui` | `✔` | Player UI prefs in DB | Loads/reloads cleanly | **NOT TESTED** (client) |

## 6. Database Integrity

- **Schema version:** `v3` (`rlc_schema_version`).
- **Migrations (`MigrationRunner.java` & `Migrations.java`):**
  - Transactional execution with automatic pre-migration backup (`*.bak-v<current>`).
  - Downgrade guard rejects databases from newer plugin versions (`SqliteStorageTest#rejectsNewerSchemaVersion` PASSED).
  - `v1 → v2 → v3` tested with lossless `COMBAT → ATTACK` rename (`SqliteStorageTest#migratesV1ToV3WithBackupAndPreservesSkillXp` PASSED).
- **No schema defect found** — schema `v3` retained unchanged.

## 7. Resource Pack Integrity

- **File:** `releases/RLCraft-ResourcePack-1.0.0.zip` (`28,511 bytes`)
- **SHA-1 (current):** `b53bd04c17fe2e153563cdcc087124f9ea71fa0a`
- **SHA-1 (`v1.1.2-phase1-calibration`):** `b53bd04c17fe2e153563cdcc087124f9ea71fa0a` (**identical byte-for-byte**)
- **ZIP integrity (`testzip()`):** `None`
- **Entries:** `78` | **Models:** `23` | **Textures:** `23` | **`pack_format`:** `97` (`[97, 0]..[97, 1]`)
- **CustomModelData:** `23` total, `23` unique (`100001..100023`)
- **Malformed JSON:** `0` | **Missing references:** `0` | **Duplicate mappings:** `0`

## 8. Build and Test Results

Command: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew clean build --no-daemon`

- **Build:** `BUILD SUCCESSFUL in 17s` (3 pre-existing Paper 26.3 warnings, zero suppressed)
- **JUnit 5:** **32 / 32 PASSED** (`0` failed, `0` skipped)
  - `BodyHealthMathTest`: 7/7 | `LevelCurveTest`: 1/1 | `SqliteStorageTest`: 3/3 | `YamlStorageAndPhase1Test`: 3/3
  - `Phase15DefectRepairTest`: 8/8 | `Phase16ParityGapsTest`: 5/5 | `Phase17AuditRegressionTest`: 5/5
- **JAR (`build/libs/RLCraft-1.0.0.jar`, `307,331 bytes`):** Verified root `plugin.yml`, `config.yml`, `items.yml`, `messages.yml`, `mobs.yml`, `structures.yml` and all required module classes.

## 9. Paper 26.3 Results

Isolated server: `/tmp/rlcraft-p19-server` (port `25583`, offline mode, fresh SQLite DB).

- **Paper:** `26.3-278-ver/26.3@3ea487e (Implementing API version 26.3.build.278-stable)`
- **Startup:** `Done (21.697s)!` — `RLCraft 1.0.0 đã bật (912 ms). Lưu trữ: SQLite (data.db, schema v3).`
- **Migrations:** `v1 → v2 → v3` clean.
- **Assets:** `23` custom items, `6` custom mobs, `1` dungeon `.nbt`, `7` custom recipes.
- **Modules:** `13 / 13 ✔` (boot and after `rlcraft reload` in `270ms`).
- **`rlcraft season`:** `Mùa hiện tại: Đầu Xuân | Ngày 1/21 | Ảnh hưởng nhiệt: -3.0°`
- **Shutdown:** Clean exit code `0`, **`0` plugin errors/exceptions** (`ERROR: No key layers in MapLike[{}]` is vanilla flat-world config in temp `server.properties`).

## 10. Client Verification Status

- **Status:** **`BLOCKED`** — headless Linux VM (no Minecraft Java `26.3` client).
- **Reproducible checklist (from Phase 1.8 Section 11):**
  - [ ] Paper 26.3 + Java 25 + `RLCraft-1.0.0.jar` running.
  - [ ] `resource-pack` pointing to `RLCraft-ResourcePack-1.0.0.zip` with `resource-pack-sha1=b53bd04c17fe2e153563cdcc087124f9ea71fa0a`.
  - [ ] Join with MC Java `26.3`, accept pack, confirm 23/23 custom item models/textures render cleanly.
  - [ ] Test `bandage` bleeding cure + HoT queue, bed sleep heal (`50%`), `body.nausea`/`head.blindness` cleanup.
  - [ ] Test Flint knapping (`0.6`), `flint_knife` fiber (`0.5`), leaf stick drop (`0.3`), `unlit_torch` relight & restart persistence.
  - [ ] Test `/rlcraft profile`, `/rlcraft stats`, equipment locks, `/rlcraft season`.

## 11. Multiplayer Verification Status

- **Status:** **`BLOCKED`** — fewer than 2 real Minecraft Java accounts available.
- **2-account checklist:**
  - [ ] Player A uses `SLEEPING_BAG` while Player B is awake → NO night skip, NO heal, NO fatigue reset.
  - [ ] Both players sleep → normal night skip & heal.
  - [ ] Concurrent `FirstAid` HoT queues stay isolated per player.
  - [ ] Disconnect/death clears only that player's active heals & owned effects.

## 12. Phase 0 Provenance

- **Data extraction:** **`DATA EXTRACTION PARTIAL`** (`RLCraft 1.12.2 - Release v2.9.3.zip` acquired & SHA-256 verified; core configs/scripts extracted; no mod JARs present in CurseForge ZIP).
- **Phase 0 acceptance:** **`BLOCKED`** (not silently upgraded; complete reverse engineering NOT claimed).

## 13. Remaining Blockers

1. **`A14-06` (`BLOCKED`):** Reskillable compiled XP-level cost formula requires the original mod JAR (or explicit owner decision to adopt a Paper-native cost formula).
2. **`A14-08` (`PARTIAL`):** `firstaid:plaster` original texture unavailable without First Aid JAR; `damage-scale=0.65` remains `UNVERIFIED`.
3. **`A14-10` (`PARTIAL`):** `realistictorches:matchbox` & `matchbox_repair` exact ingredients/texture unavailable without Realistic Torches JAR; 3 Paper 26.3 deprecation warnings retained.
4. **Real MC Java 26.3 client & 2-account multiplayer tests (`BLOCKED`).**

## 14. Release Readiness

- **Server-side / CI build readiness:** **Ready for controlled testing** (`BUILD SUCCESSFUL`, `32/32` unit tests, `13/13` modules on Paper 26.3, valid `23/23` Resource Pack, lossless SQLite `v3` migrations).
- **1:1 RLCraft v2.9.3 parity / public final release readiness:** **NOT ready** until the blockers in Section 13 are resolved or explicitly waived.

## 15. Final Verdict

**`AUDIT PARTIAL`**

*(No regressions exist and all verified server-side checks pass cleanly, but `A14-06` remains `BLOCKED`, `A14-08`/`A14-10` remain `PARTIAL`, and real MC Java 26.3 client + 2-account multiplayer testing remain `BLOCKED`. Complete 1:1 parity is NOT claimed.)*

## 16. Exact Next Actions

1. Supply the MC `1.12.2` mod JARs (or approve documented Paper-native equivalents) if closing `A14-06`, `A14-08` (`plaster`), and `A14-10` (`matchbox`) is required before Phase 2.
2. Execute the Section 10 client checklist and Section 11 two-account multiplayer checklist on a desktop/server with real Minecraft Java `26.3` clients.
3. Explicitly approve whether to proceed to **Phase 2** with the documented `A14-06`/`A14-08`/`A14-10` limitations waived or resolved first.
