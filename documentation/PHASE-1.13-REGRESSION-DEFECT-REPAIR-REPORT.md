# PHASE 1.13 — REGRESSION DEFECT REPAIR REPORT

## 1. Executive Summary

Phase 1.13 repaired all three defects discovered during the Phase 1.12 Independent Regression Audit (`be411b8`): **`D12-01`**, **`D12-02`**, and **`D12-03`**.

- **`D12-01` (`HIGH`):** **`FIXED`** *(exact `ExperienceHelper#getPlayerXP` calculation, `/rlcraft levelup <skill>` command + tab-complete, legacy action-XP listeners gated behind `action-xp-enabled: false`)*
- **`D12-02` (`HIGH`):** **`FIXED`** *(damaged matchboxes accepted via PDC identity in `PrepareItemCraftEvent`, container-item `uses - 1` return in `CraftItemEvent`, shift-click dupe prevented, `matchboxDurability` synced to `ItemFactory`)*
- **`D12-03` (`MEDIUM`):** **`FIXED`** *(`bandage` recipe updated to `Shiv.zs:1170` `shaped ["SWS"]` → `amount: 2`, `ItemsModule` now supports `recipe.amount`)*
- **Third-party JARs committed:** `0`
- **Release tag created:** None
- **Phase 2 started:** No
- **Build & JUnit 5:** **`BUILD SUCCESSFUL in 19s`**, **44 / 44 PASSED** (`4` compiler warnings, down from `5`)
- **Paper 26.3:** **13 / 13 modules `✔`**, reload clean (`307ms`), `0` plugin errors
- **Final Verdict:** **`REPAIR COMPLETE`** *(for the three authorized defects `D12-01..D12-03`; client/multiplayer testing remains `BLOCKED` and `firstaid.damage-scale=0.65` remains `UNVERIFIED`)*

## 2. Baseline Commit & Branch

- **Baseline (Phase 1.12 audit):** `be411b8` (`phase-1.12-independent-regression-audit`)
- **Repair branch:** `phase-1.13-regression-defect-repair`

## 3. Defect Repair Details

### `D12-01` — Reskillable XP Calculation, `/rlcraft levelup <skill>`, and Legacy Action-XP Gating — **`FIXED`**
- **Original behavior (`Reskillable-1.12.2-1.13.0.jar`):** `ExperienceHelper#getPlayerXP` computes `getExperienceForLevel(level) + (int)(exp * expToLevel)`. Skills advance via vanilla XP level purchasing, not action-XP grants.
- **Previous incorrect behavior:** `ProgressionModule#purchaseLevelUp` read `player.getTotalExperience()` (can be stale in Paper), had no player command entry point, and left action-XP listeners enabled alongside it.
- **Implemented correction:**
  - Added `ReskillableMath#currentPlayerXp(int level, float expProgress, int expToLevel)` with `[0.0, 1.0]` clamping.
  - Updated `ProgressionModule#purchaseLevelUp` to drain from `currentPlayerXp(...)` under per-player synchronization.
  - Added `action-xp-enabled: false` in `config.yml` and gated XP grants in `onBreak`, `onKill`, `onDamageByEntity`, `onFish`, and `onEnchant` (equipment requirement gates remain intact).
  - Added `/rlcraft levelup <skill>` in `RLCraftCommand.java` (permission `rlcraft.player`, player-only, validates all 8 canonical skills, tab-completes all 8 skills, rejects capped/insufficient/invalid requests with clear messages, no admin bypass).
- **Regression evidence:** `Phase113DefectRepairTest#d12_01_*` (3 tests PASSED) + `Phase111ParityImplementationTest#a14_06_*` (4 tests PASSED) + Paper console guard verified.

### `D12-02` — Damaged Matchbox Matching & Container-Item Return — **`FIXED`**
- **Original behavior (`RealisticTorches-1.12.2-2.1.2.jar`):** `torch_lit.json` accepts `realistictorches:matchbox` at any damage (`data: 32767`) and `ItemMatchbox#getContainerItem` returns a copy with `damage + 1` (consumed only when depleted). `matchbox_repair.json` combines two matchboxes into one.
- **Previous incorrect behavior:** `ExactChoice(List.of(freshMatchbox))` rejected damaged matchboxes (PDC/lore mismatch), consumed the entire matchbox on `relight_torch_matchbox`, and did not sync `matchboxDurability` to `ItemFactory`.
- **Implemented correction:**
  - Registered `matchbox_repair` and `relight_torch_matchbox` with `Material.FLINT_AND_STEEL` placeholder and strictly validated custom PDC identity in `PrepareItemCraftEvent` (vanilla flint-and-steel rejected).
  - Added `computeMatchboxRepairUses`, `computeRemainingMatchboxUses`, `isValidMatchboxRepair`, `isValidMatchboxRelight`.
  - Added `CraftItemEvent` handler returning the damaged matchbox (`uses - 1`) to the matrix slot (or inventory / ground drop on full inventory), consuming it on the final use, and canceling shift-click to prevent duplication.
  - Synced `matchboxDurability` to `ItemFactory.setUses` when building the recipe template.
- **Regression evidence:** `Phase113DefectRepairTest#d12_02_*` (2 tests PASSED) + `Phase111ParityImplementationTest#a14_10_*` (PASSED).

### `D12-03` — Bandage Recipe (`Shiv.zs:1170`) — **`FIXED`**
- **Original behavior (`overrides/scripts/Shiv.zs:1170`):** Shaped `["SWS"]` (`S = STRING`, `W = WHITE_WOOL`) → `2 × firstaid:bandage`.
- **Previous incorrect behavior:** `items.yml` had `shapeless [PAPER, STRING, WHITE_WOOL] → 1`.
- **Implemented correction:** Added `recipe.amount` support in `ItemsModule#registerRecipes` (clamped `1..64`) and updated `bandage` in `items.yml` to `type: shaped`, `amount: 2`, `shape: ["SWS"]`, `S: STRING`, `W: WHITE_WOOL`.
- **Regression evidence:** `Phase113DefectRepairTest#d12_03_bandageRecipeIsShapedSWSProducingTwo` (PASSED).

## 4. Files Changed

- `src/main/java/dev/rlcraft/extreme/progression/ReskillableMath.java`
- `src/main/java/dev/rlcraft/extreme/progression/ProgressionModule.java`
- `src/main/java/dev/rlcraft/extreme/command/RLCraftCommand.java`
- `src/main/java/dev/rlcraft/extreme/earlygame/RealisticTorchModule.java`
- `src/main/java/dev/rlcraft/extreme/weapon/ItemsModule.java`
- `src/main/resources/config.yml`
- `src/main/resources/items.yml`
- `src/test/java/dev/rlcraft/extreme/Phase113DefectRepairTest.java` *(new)*
- `documentation/PHASE-1.13-REGRESSION-DEFECT-REPAIR-REPORT.md` *(new)*

## 5. Database Compatibility

- Schema remains **`v3`** (zero breaking changes, zero migrations needed). Existing `skill_xp` and `body_parts` records remain 100% compatible.

## 6. Build and Test Results

- **Command:** `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew clean build --no-daemon`
- **Result:** `BUILD SUCCESSFUL in 19s`
- **JUnit 5:** **44 / 44 PASSED** (`0` failed, `0` skipped) — includes 6 new tests in `Phase113DefectRepairTest`.
- **Compiler warnings:** `4` (`setRemoveWhenFarAway` ×1, `RecipeChoice.ExactChoice` ×3 — reduced from `5`).

## 7. Paper 26.3 Runtime Results

- **Isolated server:** `/tmp/rlcraft-p113-server` (port `25586`, fresh SQLite DB)
- **Paper:** `26.3-278-ver/26.3@3ea487e (Implementing API version 26.3.build.278-stable)`
- **Startup:** `Done (20.634s)!` — `RLCraft 1.0.0 đã bật (1072 ms). Lưu trữ: SQLite (data.db, schema v3).`
- **Loaded:** `25` custom items, `6` custom mobs, `1` dungeon `.nbt`, `8` `items.yml` recipes (+ 5 torch/matchbox recipes).
- **Modules:** `13 / 13 ✔` (boot and after `rlcraft reload` in `307ms`).
- **`rlcraft levelup attack` (console):** `Chỉ người chơi mới dùng được lệnh này.` (player-only guard clean).
- **`rlcraft season`:** `Mùa hiện tại: Đầu Xuân | Ngày 1/21 | Ảnh hưởng nhiệt: -3.0°`.
- **Shutdown:** Clean exit code `0`, `0` plugin errors/exceptions.

## 8. Remaining Defects & Limitations

- `firstaid.damage-scale=0.65` remains **`UNVERIFIED`** (no equivalent key in `firstaid.cfg`).
- Live Minecraft Java `26.3` client testing (shift-click crafting UI, damaged matchbox container return, `/rlcraft levelup` XP bar visuals, bandage `SWS → 2` crafting grid) and 2-account multiplayer testing remain **`BLOCKED`** in this headless VM.

## 9. Final Verdict

**`REPAIR COMPLETE`** *(for `D12-01`, `D12-02`, and `D12-03`; no release tag created; Phase 2 not started).*
