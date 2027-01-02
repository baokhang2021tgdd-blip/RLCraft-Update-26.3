# PHASE 1.7 — SOURCE PARITY & CLIENT VERIFICATION REPORT

## 1. Executive Summary

Phase 1.7 performed an evidence-backed source-parity audit and regression verification of `RLCraft-Update-26.3` against the official **RLCraft v2.9.3** archive (`RLCraft 1.12.2 - Release v2.9.3.zip`, CurseForge `285109` / `4612979`).

- **Production gameplay code modified:** None (strict audit + additive regression tests only).
- **Phase 2 started:** No.
- **Release tag `v1.1.5`:** **NOT created**.
- **Build & JUnit 5:** **`BUILD SUCCESSFUL in 27s`**, **32 / 32 PASSED** (`+5` new regression tests in `Phase17AuditRegressionTest`).
- **Paper 26.3 isolated server:** **13 / 13 modules enabled (`✔`)**, reload clean (`167ms`), `0` plugin errors.
- **Resource Pack:** Valid (`28,511 bytes`, SHA-1 `b53bd04c17fe2e153563cdcc087124f9ea71fa0a`, `testzip()=None`, `78` entries, `23` models, `23` textures).
- **Real Minecraft Java 26.3 Client Verification:** **`BLOCKED`** (headless Linux VM; no client installed).
- **2-Account Multiplayer Verification:** **`BLOCKED`** (no real accounts available).
- **Final Verdict:** **`AUDIT PARTIAL`**

## 2. Starting Commit and Branch

- **Repository:** `https://github.com/baokhang2021tgdd-blip/RLCraft-Update-26.3`
- **Starting commit:** `4333308` (`phase-1.6-remaining-parity-gaps`, clean working tree)
- **Prior repair baseline:** `e8c15db` (tag `v1.1.3-phase1-defect-repair`)
- **Phase 1.7 branch:** `phase-1.7-source-parity-client-verification`
- **Original baseline:** RLCraft v2.9.3 (`Minecraft 1.12.2`, `Forge 14.23.5.2860`)

## 3. Original Evidence Inspected

- `documentation/original-specs/DATA-PROVENANCE.md`
- `documentation/original-specs/PHASE-0-DATA-EXTRACTION-REPORT.md`
- `documentation/original-specs/manifest-verified.md`
- `documentation/PHASE-1.3-CALIBRATION-REPORT.md`
- `documentation/PHASE-1.4-INDEPENDENT-AUDIT-REPORT.md`
- `documentation/PHASE-1.5-GAMEPLAY-DEFECT-REPAIR-REPORT.md`
- `documentation/PHASE-1.6-REMAINING-PARITY-GAPS-REPORT.md`
- Official extracted configs (`/tmp/rlcraft-v293/overrides/`):
  - `config/reskillable.cfg`
  - `config/firstaid.cfg`
  - `config/realistictorches.cfg`
  - `config/simpledifficulty.cfg`
  - `config/sereneseasons/seasons.cfg`
  - `scripts/Shiv.zs`
  - `modlist.html`

## 4. A14-06 Findings and Verdict (`Reskillable / Skill XP`)

- **Status:** **`BLOCKED`**
- **Original evidence:**
  - `modlist.html:104`: `Reskillable (by lanse505)`
  - `config/reskillable.cfg:8`: `B:"Enable Level-Up Button"=true`
  - `config/reskillable.cfg:1019-1106`: All 8 skills (`mining`, `gathering`, `attack`, `defense`, `building`, `farming`, `agility`, `magic`) define:
    - `I:"Base Level Cost"=1`
    - `B:Enabled=true`
    - `I:"Level Cap"=32`
    - `S:"Level Staggering" = [ 1|1 ]`
    - `B:LevelButton=true`
    - `I:"Skill Point Interval"=2`
- **Finding:** Reskillable v2.9.3 uses **vanilla XP level purchasing** via the Level-Up button — it does **NOT** award XP from gameplay actions.
- **Exact missing evidence / blocker:**
  1. The exact per-level vanilla XP cost formula combining `Base Level Cost=1` and `Level Staggering=1|1` resides in compiled Reskillable Java code, not verbatim in `reskillable.cfg`.
  2. Switching from the plugin's existing Phase 1 `LevelCurve` (action-XP) to vanilla-XP-level purchasing is a breaking gameplay model change requiring explicit user approval before modifying existing progression behavior.
- **Implemented value:** `SkillType` contains all 8 canonical skills + legacy `COMBAT → ATTACK` parsing (`Phase17AuditRegressionTest#a14_06_allEightCanonicalSkillTypesPresentAndParseable` PASSED).

## 5. A14-08 Findings and Verdict (`First Aid Completion`)

- **Status:** **`PARTIAL`**
- **Verified original evidence (`overrides/config/firstaid.cfg` & `scripts/Shiv.zs`):**
  - `internalhealing.bandage`: `applyTime=3000`, `secondsPerHeal=4`, `totalHeals=6` (1 heal = 0.5 heart = `1.0` HP → `6.0` HP total) — **implemented & tested**.
  - `internalhealing.plaster`: `applyTime=2000`, `secondsPerHeal=2`, `totalHeals=3` (1 heal = 0.5 heart = `1.0` HP → `3.0` HP total) — **queue spec implemented & tested; item/texture NOT added**.
  - `general.scaleMaxHealth=true`, `general.hardMode=true`, `general.vanillaHealthCalculation=AVERAGE_ALL`.
  - `scripts/Shiv.zs:1168`: `recipes.addShapeless("lolarecipe10", <firstaid:plaster>, [<ore:string>, <minecraft:paper>]);`
  - `scripts/Shiv.zs:1170`: `recipes.addShaped("lolarecipe11", <firstaid:bandage>*2, [[<ore:string>, <minecraft:wool:*>, <ore:string>]]);`
- **Remaining gaps:**
  - `damage-scale: 0.65` in `config.yml:200` has **no matching key in `firstaid.cfg`** → remains **`UNVERIFIED`**.
  - `plaster` item registration & texture are intentionally deferred to avoid adding placeholder assets to the verified 23-model Resource Pack.

## 6. A14-10 Findings and Verdict (`Realistic Torches & Paper API Warnings`)

- **Status:** **`PARTIAL`**
- **Verified original evidence (`overrides/config/realistictorches.cfg` & `scripts/Shiv.zs`):**
  - `B:world.generateLitTorches=false` (line 26) — **implemented** (`config.yml`, `RealisticTorchModule`).
  - `B:matchbox.createsFire=true` (line 5) — **verified in config, item not implemented**.
  - `I:matchbox.durability=64` (line 8) — **verified in config, item not implemented**.
  - `I:torch.burnoutTime=576000` (line 11) — **implemented** (`burn-seconds: 28800`).
  - `scripts/Shiv.zs:1263`: only reference to `matchbox` is inside a commented-out campfire recipe; **no matchbox crafting recipe exists in `overrides/scripts/`**.
  - `scripts/Shiv.zs:1349`: confirms relighting `torch_unlit` with `flint_and_steel`.
- **3 Paper 26.3 compiler warnings (NOT suppressed, retained for safety):**
  1. `RealisticTorchModule.java:126`: `RecipeChoice.ExactChoice(List<ItemStack>)` deprecated-for-removal — required for PDC-exact custom `unlit_torch` matching.
  2. `ItemsModule.java:159`: `RecipeChoice.ExactChoice(List<ItemStack>)` deprecated-for-removal — required for PDC-exact custom ingredient matching.
  3. `MobModule.java:228`: `LivingEntity#setRemoveWhenFarAway(boolean)` deprecated — `setPersistenceRequired()` does not exist on `LivingEntity` in `paper-api:26.3.build.278-stable`.

## 7. Full 13-Module Regression Matrix

| Test ID | Module | Expected Behavior | Actual Behavior | Evidence | Result |
|---|---|---|---|---|---|
| M01 | `firstaid` | 8 regions (`6.0` max), HoT queue, sleep heal, safe debuffs | Enabled, `parts=8`, all unit tests pass | `BodyHealthMathTest`, `Phase15`, `Phase16`, `Phase17`, Paper boot | **PARTIAL** (`damage-scale` `UNVERIFIED`, no `plaster` item) |
| M02 | `conditions` | Body condition tracking & cures | Enabled & reloads cleanly | Paper 26.3 boot/reload | **NOT TESTED** (in-game) |
| M03 | `temperature` | 21-day cycle, 12 `Early/Mid/Late` offsets | `Đầu Xuân \| Ngày 1/21 \| -3.0°` | `Phase16ParityGapsTest`, `Phase17`, Paper `rlcraft season` | **FIXED** (unit + server) |
| M04 | `thirst` | Thirst drain & water handling | Enabled & reloads cleanly | Paper 26.3 boot/reload | **NOT TESTED** (in-game) |
| M05 | `sleep` | Valid sleep completion & per-day dedupe | Enabled, helpers pass | `Phase15DefectRepairTest#a14_01_*` | **FIXED** (unit + server) |
| M06 | `no_tree_punching` | Knife-only fiber (`flint_knife`), 30% leaf stick via `event.getItems()` | Enabled, helpers pass | `Phase15DefectRepairTest#a14_05_*`, `#a14_09_*` | **FIXED** (unit + server) |
| M07 | `realistic_torches` | `28800s` burnout, `generateLitTorches=false`, relight recipes | Enabled & reloads cleanly | `Phase16ParityGapsTest#a14_10_*`, Paper boot | **PARTIAL** (`matchbox` missing, `ExactChoice` warning) |
| M08 | `progression` | 8 canonical skills, `COMBAT→ATTACK` migration | Enabled, migration passes | `SqliteStorageTest`, `YamlStorageAndPhase1Test`, `Phase17` | **BLOCKED** (`A14-06` XP model) |
| M09 | `mobs` | 6 custom mobs loaded | `Đã tải 6 quái vật tuỳ chỉnh.` | Paper 26.3 boot/reload | **PARTIAL** (`setRemoveWhenFarAway` warning) |
| M10 | `dungeons` | 1 `.nbt` structure loaded | `Đã tải 1 cấu trúc dungeon (.nbt).` | Paper 26.3 boot/reload | **NOT TESTED** (in-game) |
| M11 | `events` | Random events module active | Enabled & reloads cleanly | Paper 26.3 boot/reload | **NOT TESTED** (in-game) |
| M12 | `items` | 23 custom items, 7 recipes, safe `SLEEPING_BAG` | `23` items, `7` recipes, eligibility tests pass | `Phase15DefectRepairTest#a14_04_*`, Paper boot | **PARTIAL** (`ExactChoice` warning) |
| M13 | `ui` | ActionBar/Scoreboard/GUI module active | Enabled & reloads cleanly | Paper 26.3 boot/reload | **NOT TESTED** (client) |

## 8. Unit Test Results

Command: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew clean build --no-daemon`

- **Total:** **32 / 32 PASSED** (`0` failed, `0` skipped)
  - `BodyHealthMathTest`: 7/7 PASSED
  - `LevelCurveTest`: 1/1 PASSED
  - `SqliteStorageTest`: 3/3 PASSED
  - `YamlStorageAndPhase1Test`: 3/3 PASSED
  - `Phase15DefectRepairTest`: 8/8 PASSED
  - `Phase16ParityGapsTest`: 5/5 PASSED
  - `Phase17AuditRegressionTest`: 5/5 PASSED *(new)*

## 9. Build Results

- **Status:** `BUILD SUCCESSFUL in 27s`
- **Artifact:** `build/libs/RLCraft-1.0.0.jar` (`307,331 bytes`)
- **JAR verification (`jar tf`):** Contains `plugin.yml`, `config.yml`, `items.yml`, `FirstAidModule` (+ `$ActiveHeal`, `$HealingSpec`), `RealisticTorchModule` (+ `$TorchPos`), `Season` (+ `$SubSeason`), `NoTreePunchingModule`.
- **Compiler warnings:** 3 pre-existing Paper 26.3 warnings (see Section 6).

## 10. Paper 26.3 Verification

Isolated server: `/tmp/rlcraft-p17-server` (port `25581`, offline mode, fresh SQLite DB).

- **Paper version:** `26.3-278-ver/26.3@3ea487e (2026-12-23T17:38:36Z) (Implementing API version 26.3.build.278-stable)`
- **Startup:** `Done (20.468s)!` — `RLCraft 1.0.0 đã bật (802 ms). Lưu trữ: SQLite (data.db, schema v3).`
- **Migrations:** `v1 → v2 → v3` clean.
- **Assets loaded:** `23` custom items, `6` custom mobs, `1` dungeon structure (`.nbt`), `7` custom recipes.
- **Modules (boot):** `13 / 13 ✔`
- **`rlcraft debug`:** `RLCraft Debug | v1.0.0`
- **`rlcraft reload`:** `Đã tải lại cấu hình an toàn trong 167ms.` — `13 / 13 ✔`
- **`rlcraft season`:** `Mùa hiện tại: Đầu Xuân | Ngày 1/21 | Ảnh hưởng nhiệt: -3.0°`
- **Shutdown:** `Stopping server` → `Disabling RLCraft v1.0.0` (exit code `0`)
- **Plugin errors/exceptions:** `0` (`ERROR: No key layers in MapLike[{}]` is vanilla flat-world config in temp `server.properties`).

## 11. Client Verification Status

- **Status:** **`BLOCKED`**
- **Reason:** Headless Linux VM (`minecraft-launcher` not installed, `~/.minecraft` absent). No simulated client claim is made.
- **Requirements to unblock:** Real Minecraft Java `26.3` client connected to Paper `26.3` with `RLCraft-ResourcePack-1.0.0.zip` (`SHA-1: b53bd04c17fe2e153563cdcc087124f9ea71fa0a`) verifying custom textures, recipes, First Aid HUD/debuffs, seasonal temperature display, torch burnout/relight, and sleeping bag UX.

## 12. Multiplayer Verification Status

- **Status:** **`BLOCKED`**
- **Reason:** Fewer than two real Minecraft Java accounts available in this environment.
- **Requirements to unblock:** Two real clients testing `SLEEPING_BAG` with one player awake, isolated First Aid healing queues, disconnect cleanup, and concurrent item usage.

## 13. Resource Pack Integrity and Model Count

- **File:** `releases/RLCraft-ResourcePack-1.0.0.zip`
- **Size:** `28,511 bytes`
- **SHA-1:** `b53bd04c17fe2e153563cdcc087124f9ea71fa0a`
- **ZIP integrity (`testzip()`):** `None` (no corrupt entries)
- **Entries:** `78`
- **Custom item models:** `23` (`assets/rlcraft/models/item/*.json`)
- **Custom item textures:** `23` (`assets/rlcraft/textures/item/*.png`)
- **`pack.mcmeta`:** `pack_format: 97`, `min_format: [97, 0]`, `max_format: [97, 1]`

## 14. Remaining Defects

- **`A14-06` (`BLOCKED`):** Reskillable vanilla-XP-level purchasing vs action-XP mismatch.
- **`A14-08` (`PARTIAL`):** `damage-scale=0.65` unverified; `plaster` item/texture deferred.
- **`A14-10` (`PARTIAL`):** `matchbox` recipe absent from `overrides/scripts/` and item/texture deferred; 3 Paper 26.3 deprecation warnings retained.

## 15. Unverified Assumptions

- `firstaid.damage-scale: 0.65` has no direct key in `overrides/config/firstaid.cfg` (`UNVERIFIED`).
- Exact compiled Reskillable per-level XP cost formula for `Base Level Cost=1`, `Level Staggering=1|1` (`UNVERIFIED`).
- In-game visual rendering, sound playback, combat feel, and 2-player interactions (`NOT TESTED` / `BLOCKED`).

## 16. Phase 0 Provenance Status

Kept explicitly separated:
1. **Data extraction status:** `DATA EXTRACTION PARTIAL` (official `RLCraft 1.12.2 - Release v2.9.3.zip` archive acquired & SHA-256 verified; core Phase 1 configs extracted; 187 mod semvers and 506 Lycanites JSONs not fully parsed).
2. **Original-source provenance status:** `VERIFIED` for cited Phase 1 keys (`firstaid.cfg`, `simpledifficulty.cfg`, `sereneseasons/seasons.cfg`, `realistictorches.cfg`, `reskillable.cfg`, `scripts/Shiv.zs`).
3. **Phase 0 acceptance status:** Remains **`BLOCKED`** (not silently upgraded).

## 17. Final Verdict

**`AUDIT PARTIAL`**

*(All repairable verified Phase 1 items are in place, 32/32 JUnit tests pass, Paper 26.3 startup/reload passes cleanly with 13/13 modules, and the Resource Pack is intact. Full acceptance remains partial because `A14-06` is `BLOCKED`, `A14-08`/`A14-10` are `PARTIAL`, and real Minecraft Java 26.3 client + 2-account multiplayer verification are `BLOCKED`.)*

## 18. Recommended Next Steps

1. Decide `A14-06` progression model: keep custom action-XP (outside 1:1 claims) or approve migrating to vanilla-XP-level purchasing (after verifying Reskillable's exact cost formula).
2. Decide whether to add `plaster` and `matchbox` items/textures (updating the Resource Pack from 23 → 25 models) using verified `Shiv.zs` / `realistictorches.cfg` data.
3. Run manual MC Java `26.3` client and 2-account multiplayer verification on an external desktop/server setup.
4. Keep **Phase 2** paused until those decisions and client tests are reviewed.
