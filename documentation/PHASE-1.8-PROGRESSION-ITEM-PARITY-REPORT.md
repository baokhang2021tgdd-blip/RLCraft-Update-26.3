# PHASE 1.8 — PROGRESSION & ITEM PARITY REPORT

## 1. Executive Summary

Phase 1.8 completed a deep original-archive investigation of the three remaining parity gaps (`A14-06` Reskillable progression, `A14-08` `firstaid:plaster` item, `A14-10` `realistictorches:matchbox`), validated the Resource Pack end-to-end, verified the full regression suite and Paper 26.3 runtime, and documented a reproducible manual Minecraft Java 26.3 client test guide.

- **Gameplay code modified:** None (strict evidence-first rule: no mod JARs exist inside the official CurseForge modpack ZIP, so no unverified formula, texture, or crafting recipe was invented).
- **Resource Pack modified:** None (preserved at `23` models, `23` textures, `78` entries, SHA-1 `b53bd04c17fe2e153563cdcc087124f9ea71fa0a`).
- **Phase 2 started:** No.
- **Release tag created:** None.
- **JUnit 5:** **32 / 32 PASSED**.
- **Paper 26.3:** **13 / 13 modules enabled (`✔`)**, reload clean (`170ms`), `0` plugin errors.
- **Final Verdict:** **`REPAIR PARTIAL`**

## 2. Starting Commit and Branch

- **Repository:** `https://github.com/baokhang2021tgdd-blip/RLCraft-Update-26.3`
- **Starting commit:** `1b4b578` (`phase-1.7-source-parity-client-verification`, clean working tree)
- **Phase 1.8 branch:** `phase-1.8-progression-item-parity`
- **Original baseline:** `RLCraft 1.12.2 - Release v2.9.3.zip` (CurseForge `285109` / `4612979`, SHA-256 `5caa25d31f47f4ac69846e4faa741811baa9239804747769f6d54f7b1bbf1291`)

## 3. Original Evidence Inspected

- Full archive check (`find /tmp/rlcraft-v293 -name "*.jar"`): **0 JAR files present** (standard CurseForge modpack format contains `manifest.json`, `modlist.html`, and `overrides/` only).
- `modlist.html:38,104,175`: `Realistic Torches (by Chaosyr)`, `Reskillable (by lanse505)`, `First Aid (by ichttt)`.
- `overrides/config/reskillable.cfg` (`lines 8, 1019–1106`).
- `overrides/config/firstaid.cfg` (`lines 1–100, 383–430`).
- `overrides/config/realistictorches.cfg` (`lines 1–30`).
- `overrides/scripts/Shiv.zs` (`lines 263–267, 1149–1175, 1262–1265, 1349`).
- `overrides/config/fantasticlib/reference/items.txt` (`lines 578, 1796, 3228`).
- `overrides/config/fantasticlib/reference/recipes.txt` (`lines 1472, 1476`).
- `overrides/config/betterquesting/DefaultQuests.json` (`lines 18186, 18211, 22133, 22158, 22175`).
- `overrides/config/bountiful/rewards.json` (`line 423`).

## 4. Reskillable Findings (`A14-06`)

- **Status:** **`BLOCKED`**
- **Verified config (`overrides/config/reskillable.cfg`):**
  - `B:"Enable Level-Up Button"=true`
  - All 8 skills (`mining`, `gathering`, `attack`, `defense`, `building`, `farming`, `agility`, `magic`): `I:"Base Level Cost"=1`, `B:Enabled=true`, `I:"Level Cap"=32`, `S:"Level Staggering"=[1|1]`, `B:LevelButton=true`, `I:"Skill Point Interval"=2`.
- **Missing evidence:**
  - The Reskillable JAR / source bytecode is **not included** in the CurseForge modpack archive and is not present locally.
  - Therefore the exact compiled XP level cost formula, skill-point awarding logic, and level-staggering implementation cannot be verified directly.
- **Decision:** Existing `LevelCurve` implementation was **NOT** replaced and no formula was invented.

## 5. Plaster Findings (`A14-08`)

- **Status:** **`PARTIAL`**
- **Verified evidence:**
  - Canonical item ID: `firstaid:plaster` (`fantasticlib/reference/items.txt:3228`, `DefaultQuests.json:22133,22175`, `bountiful/rewards.json:423`).
  - Recipe (`scripts/Shiv.zs:1168`): shapeless `[<ore:string>, <minecraft:paper>]` → `firstaid:plaster`.
  - Healing timing (`firstaid.cfg:414-429`): `applyTime=2000` ms, `secondsPerHeal=2`, `totalHeals=3` (`3 × 1.0 HP` over `6s` after `2s` apply time).
  - Queue implementation already exists in `FirstAidModule.PLASTER_SPEC` and `FirstAidService#queuePlasterHeal` (tested).
- **Missing evidence:**
  - Original `firstaid:plaster` texture PNG is inside the First Aid mod JAR (not present in the CurseForge archive).
  - `firstaid.damage-scale=0.65` in `config.yml` has no matching key in `firstaid.cfg` (`UNVERIFIED`).
- **Decision:** No placeholder texture was added to the Resource Pack; existing 23 models remain untouched.

## 6. Matchbox Findings (`A14-10`)

- **Status:** **`PARTIAL`**
- **New evidence discovered in `overrides/config/fantasticlib/reference/recipes.txt`:**
  - Line `1472`: `realistictorches:matchbox_repair`
  - Line `1476`: `realistictorches:matchbox`
  - This confirms the **Realistic Torches mod itself** registers both a crafting recipe and a repair recipe for `realistictorches:matchbox` (it is also tracked as a quest item in `DefaultQuests.json:18186,18211`).
- **Previously verified config (`realistictorches.cfg`):**
  - `B:matchbox.createsFire=true`
  - `I:matchbox.durability=64`
  - `B:world.generateLitTorches=false`
- **Missing evidence:**
  - Because the Realistic Torches JAR is not included in the CurseForge archive, the exact recipe ingredients/pattern for `realistictorches:matchbox` and `realistictorches:matchbox_repair` and the original matchbox texture are unavailable.
- **Decision:** No arbitrary recipe or placeholder texture was invented.

## 7. Implementation Changes

- **Zero production gameplay files modified** in Phase 1.8.
- **Only file added:** `documentation/PHASE-1.8-PROGRESSION-ITEM-PARITY-REPORT.md`.

## 8. Resource Pack Validation

Validated directly against `releases/RLCraft-ResourcePack-1.0.0.zip` and `src/main/resources/items.yml`:

- **Before / After:** Unchanged (`23` models, `23` textures, `78` entries, `pack_format: 97`).
- **Size:** `28,511 bytes`
- **SHA-1:** `b53bd04c17fe2e153563cdcc087124f9ea71fa0a`
- **ZIP integrity (`testzip()`):** `None`
- **Malformed JSON:** `0`
- **Missing texture references:** `0`
- **`items.yml` CustomModelData:** `23` total, `23` unique (`100001..100023`).

## 9. Unit Test Results

Command: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew clean build --no-daemon`

- **Build result:** `BUILD SUCCESSFUL in 18s` (3 pre-existing Paper 26.3 deprecation warnings unchanged)
- **Total JUnit tests:** **32 / 32 PASSED** (`0` failed, `0` skipped)
  - `BodyHealthMathTest`: 7/7 PASSED
  - `LevelCurveTest`: 1/1 PASSED
  - `SqliteStorageTest`: 3/3 PASSED
  - `YamlStorageAndPhase1Test`: 3/3 PASSED
  - `Phase15DefectRepairTest`: 8/8 PASSED
  - `Phase16ParityGapsTest`: 5/5 PASSED
  - `Phase17AuditRegressionTest`: 5/5 PASSED

## 10. Paper 26.3 Results

- **JAR:** `build/libs/RLCraft-1.0.0.jar` (`301K`) — root contains `plugin.yml`, `config.yml`, `items.yml`, `messages.yml`, `mobs.yml`, `structures.yml`.
- **Isolated server:** `/tmp/rlcraft-p18-server` (port `25582`, offline mode, fresh SQLite DB).
- **Paper version:** `26.3-278-ver/26.3@3ea487e (Implementing API version 26.3.build.278-stable)`
- **Startup:** `Done (22.356s)!` — `RLCraft 1.0.0 đã bật (895 ms). Lưu trữ: SQLite (data.db, schema v3).`
- **Migrations:** `v1 → v2 → v3` clean.
- **Loaded assets:** `23` custom items, `6` custom mobs, `1` dungeon `.nbt`, `7` custom recipes.
- **Modules (boot):** `13 / 13 ✔`
- **`rlcraft debug`:** `RLCraft Debug | v1.0.0`
- **`rlcraft reload`:** `Đã tải lại cấu hình an toàn trong 170ms.` — `13 / 13 ✔`
- **`rlcraft season`:** `Mùa hiện tại: Đầu Xuân | Ngày 1/21 | Ảnh hưởng nhiệt: -3.0°`
- **Shutdown:** Clean exit code `0`, `0` plugin errors/exceptions.

## 11. Client Verification Preparation (Manual Guide — MC Java 26.3)

**Status:** **`NOT TESTED` / `BLOCKED`** (no real Minecraft Java 26.3 client or 2 accounts in this VM).

1. **Server setup:** Run Paper `26.3` on Java `25` with `build/libs/RLCraft-1.0.0.jar` in `plugins/`.
2. **Resource pack:** Configure `resource-pack` and `resource-pack-sha1=b53bd04c17fe2e153563cdcc087124f9ea71fa0a` using `releases/RLCraft-ResourcePack-1.0.0.zip`.
3. **Client connection:** Join with Minecraft Java `26.3`, accept the Resource Pack, confirm no missing purple/black textures.
4. **Custom item inspection:** Test `/rlcraft give <player> <id>` across all 23 custom items (`100001–100023`); verify names, lore, models, and textures.
5. **First Aid item usage:** Take fall/melee damage, use `bandage`, verify bleeding cure + timed healing queue (no instant +4 HP), test vanilla bed sleep heal (`50%` max HP) and `body.nausea` / `head.blindness` cleanup.
6. **Skill progression:** Inspect `/rlcraft profile` and `/rlcraft stats` for all 8 skills, verify equipment lock enforcement, and confirm `COMBAT → ATTACK` persistence after restart.
7. **Sleeping bag & multiplayer (requires 2 accounts):** Player A uses `SLEEPING_BAG` while Player B is awake → verify NO night skip, NO sleep heal, and NO fatigue reset; then have both sleep → verify normal skip & heal.
8. **Recipes & torches:** Test Flint knapping (`0.6`), `flint_knife`-only plant fiber (`0.5`), leaf stick drop (`0.3`), `unlit_torch` + coal/charcoal relight, and torch persistence across server restart.
9. **Seasonal temperature:** Run `/rlcraft season` and confirm `Đầu Xuân | Ngày 1/21 | -3.0°` matches temperature calculation.

## 12. Remaining Defects

- **`A14-06` (`BLOCKED`):** Reskillable compiled XP-level cost formula unavailable without the original mod JAR; awaiting user decision before altering existing progression model.
- **`A14-08` (`PARTIAL`):** `firstaid:plaster` original texture unavailable in CurseForge ZIP; `damage-scale=0.65` remains `UNVERIFIED`.
- **`A14-10` (`PARTIAL`):** `realistictorches:matchbox` / `matchbox_repair` exact ingredients unavailable without the original mod JAR; 3 Paper 26.3 deprecation warnings retained.
- **Client & Multiplayer tests:** **`BLOCKED`** pending real Minecraft Java 26.3 clients.

## 13. Unverified Assumptions

- Exact compiled Reskillable per-level XP cost formula (`UNVERIFIED`).
- `firstaid.damage-scale=0.65` (`UNVERIFIED`).
- Exact ingredients/pattern of `realistictorches:matchbox` and `realistictorches:matchbox_repair` (`UNVERIFIED`).

## 14. Final Verdict

**`REPAIR PARTIAL`**

*(All evidence-backed verifications succeeded cleanly — 32/32 JUnit tests, valid 23/23 Resource Pack, Paper 26.3 13/13 modules + reload. The remaining three parity gaps cannot be finalized without either the original mod JARs for MC 1.12.2 or explicit project-owner approval to adopt a documented Paper-native design.)*
