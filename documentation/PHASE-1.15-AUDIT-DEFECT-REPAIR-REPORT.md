# PHASE 1.15 — AUDIT DEFECT REPAIR REPORT

## 1. Executive Summary

Phase 1.15 repaired all four defects (`D14-02`, `D14-03`, `D14-04`, `D14-05`) discovered during the Phase 1.14 Independent Regression Audit (`49cc692`) and completed the `D14-01` XP event investigation.

- **`D14-02` (`MEDIUM`):** **`FIXED`** *(skill points awarded at `skillPointInterval = 2` and persisted via `PlayerProfile` / `skill_xp` without altering SQLite schema `v3`)*
- **`D14-03` (`HIGH`):** **`FIXED`** *(split shift-click guard at `HIGH` from read-only container-item return at `MONITOR`, verifying craft-taking action, cursor compatibility, and actual `unlit_torch` consumption)*
- **`D14-04` (`MEDIUM`):** **`FIXED`** *(deferred callback verifies player online/valid state and exact `CraftingInventory` reference `== inv` before writing back; falls back safely to inventory/ground)*
- **`D14-05` (`LOW`):** **`FIXED`** *(`ItemsModule#resolveIngredientChoice` supports `Tag.WOOL`, `bandage` updated to `W: WOOL` shaped `["SWS"] → 2` matching `scripts/Shiv.zs:1170`)*
- **`D14-01` (`INFO`):** **`INVESTIGATED & ACCEPTED`** *(zero internal `PlayerExpChangeEvent` listeners; `Player#giveExp(int)` does NOT fire `PlayerExpChangeEvent` in Paper — only orb pickup does)*
- **Database schema:** Unchanged (`v3`)
- **Resource Pack:** Unchanged (`SHA-1: b8d902bf366d077506a0f300129b6339a3537a1d`)
- **Third-party JARs committed:** `0`
- **Release tag created:** None
- **Phase 2 started:** No
- **Build & JUnit 5:** **`BUILD SUCCESSFUL in 19s`**, **49 / 49 PASSED** (`4` pre-existing deprecation warnings)
- **Paper 26.3 Runtime:** **13 / 13 modules `✔`**, reload clean (`236ms`), `0` plugin errors
- **Final Verdict:** **`REPAIR COMPLETE`**

## 2. Baseline Commit & Branch

- **Repository:** `https://github.com/baokhang2021tgdd-blip/RLCraft-Update-26.3`
- **Baseline commit (Phase 1.14):** `49cc692` (`phase-1.14-independent-regression-audit`)
- **Repair branch:** `phase-1.15-audit-defect-repair`

## 3. Exact Changes by Defect ID & 4. Before / After Behavior

### `D14-02` — Skill Point Persistence
- **Files:** `PlayerProfile.java`, `ProgressionService.java`, `ProgressionModule.java`, `RLCraftCommand.java`
- **Before:** `ReskillableMath#skillPointsGained` existed, but `ProgressionModule#purchaseLevelUp` did not store awarded skill points in `PlayerProfile`.
- **After:** Added `skillPoints(skillId)`, `setSkillPoints(skillId, points)`, and `addSkillPoints(skillId, delta)` on `PlayerProfile` backed by reserved `PTS_<SKILL>` keys inside the existing `skillXp` map (preserving SQLite `v3` and YAML serialization without schema changes). `purchaseLevelUp` awards `ReskillableMath.skillPointsGained(currentLevel, nextLevel, skillPointInterval)` inside the per-player synchronized block only after successful XP deduction, and `/rlcraft levelup <skill>` displays the updated skill-point total.

### `D14-03` — Matchbox Crafting Duplication Risk
- **File:** `RealisticTorchModule.java`
- **Before:** `onMatchboxCraft` ran at `EventPriority.HIGH` without checking cursor compatibility, safe craft-taking actions, or whether a `HIGHEST` listener cancelled the craft, allowing a cancelled/aborted craft to trigger `addItem(returned)` duplication one tick later.
- **After:**
  1. `onMatchboxShiftClickGuard` runs at `EventPriority.HIGH` (`ignoreCancelled = true`) solely to block shift-click crafting on `relight_torch_matchbox`.
  2. `onMatchboxCraft` runs at `EventPriority.MONITOR` (`ignoreCancelled = true`), never mutating the event. It validates `isSafeCraftTakeAction` and `isCursorCompatibleForCraft`, records `torchCountBefore`, and at tick `+1` verifies `torchAfter < expectedTorchBefore` when the same crafting view is open so an aborted transaction never returns an extra matchbox.

### `D14-04` — Closed / Switched Inventory Safety
- **File:** `RealisticTorchModule.java`
- **Before:** Deferred `later(1L, ...)` callback wrote to `inv.setMatrix(current)` without verifying the player was still online or still viewing `inv`.
- **After:** Checks `Player#isOnline()` and `crafter.isValid()`, then checks exact object identity `crafter.getOpenInventory().getTopInventory() == inv` and `shouldWriteBackToMatrix(true, slotEmpty)`. If the player closed the crafting table or opened another inventory, `inv` is never modified and the returned matchbox is safely added to `crafter.getInventory()` (or dropped naturally on overflow).

### `D14-05` — Bandage Recipe Wool Tag Compatibility
- **Files:** `ItemsModule.java`, `src/main/resources/items.yml`
- **Before:** `bandage` accepted only `WHITE_WOOL`.
- **After:** `ItemsModule#resolveIngredientChoice` maps `WOOL` / `#WOOL` / `TAG:WOOL` to `new RecipeChoice.MaterialChoice(Tag.WOOL)`, and `items.yml` sets `W: WOOL` on `bandage` (`shaped ["SWS"]`, `amount: 2`), matching `<minecraft:wool:*>` in `scripts/Shiv.zs:1170`.

## 5. Test Evidence

Command: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew clean build --no-daemon`

- **Build result:** `BUILD SUCCESSFUL in 19s`
- **Total JUnit 5 tests:** **49 / 49 PASSED** (`0` failed, `0` skipped)
- **New test suite (`Phase115AuditDefectRepairTest`, 5/5 PASSED):**
  1. `d14_02_skillPointsAwardAndPersistAcrossRoundTrip`: verifies `1→2 (+1)`, `2→3 (+0)`, `3→4 (+1)`, `31→32 (+1)`, `COMBAT` alias, and `YamlDataStore` save/load round-trip.
  2. `d14_03_isSafeCraftTakeActionRejectsUnsafeAndShiftClicks`: verifies single-take actions vs shift-click / `NOTHING` / `SWAP_WITH_CURSOR` / `COLLECT_TO_CURSOR`.
  3. `d14_03_isCursorCompatibleForCraftHandlesEmptyMatchAndOverflow`: verifies empty cursor, matching partial stack, full stack rejection, and mismatched cursor rejection.
  4. `d14_04_shouldWriteBackToMatrixRequiresSameOpenViewAndEmptySlot`: verifies matrix write-back requires exact open view and empty slot.
  5. `d14_05_bandageRecipeUsesWoolTagAndOutputsTwo`: verifies `Tag.WOOL`, `shape: ["SWS"]`, and `amount: 2`.

## 6. Paper 26.3 Runtime Evidence

Isolated server: `/tmp/rlcraft-p115-server` (port `25588`, fresh SQLite DB).

- **Paper:** `26.3-278-ver/26.3@3ea487e (Implementing API version 26.3.build.278-stable)`
- **Startup:** `Done (22.273s)!` — `RLCraft 1.0.0 đã bật (1019 ms). Lưu trữ: SQLite (data.db, schema v3).`
- **Migrations:** `v1 → v2 → v3` clean.
- **Loaded:** `25` custom items, `6` custom mobs, `1` dungeon `.nbt`, `8` `items.yml` recipes (including `Tag.WOOL` bandage) + `5` torch/matchbox recipes.
- **Modules:** `13 / 13 ✔` (boot and after `rlcraft reload` in `236ms`).
- **`rlcraft levelup attack` (console):** `Chỉ người chơi mới dùng được lệnh này.`
- **`rlcraft season`:** `Mùa hiện tại: Đầu Xuân | Ngày 1/21 | Ảnh hưởng nhiệt: -3.0°`.
- **Shutdown:** Clean exit code `0`, **`0` plugin errors/exceptions** (`ERROR: No key layers in MapLike[{}]` is vanilla flat-world config in temp `server.properties`).

## 7. Database Compatibility

- SQLite schema remains **`v3`** with zero DDL changes.
- Skill points serialize cleanly inside `rlc_players.skill_xp` (`PTS_<SKILL>` entries) and `players/<uuid>.yml`, preserving full backward and forward compatibility with existing Phase 1 player records.

## 8. `D14-01` Investigation Result — **`INFO / ACCEPTED`**

- Repository-wide search (`rg -n "PlayerExpChangeEvent" src/main/`) confirmed **zero listeners** for `PlayerExpChangeEvent` inside this plugin (no recursive or duplicate XP processing is possible).
- Furthermore, in Bukkit/Paper API semantics, `Player#giveExp(int)` directly updates `exp`, `level`, and `totalExperience` mathematically without firing `PlayerExpChangeEvent` (which is fired when collecting `ExperienceOrb` entities).
- Final player level and fractional XP bar progress after `setExp(0) / setLevel(0) / setTotalExperience(0) / giveExp(newTotalXp)` are deterministic and exact. No speculative code change was made.

## 9. Remaining Limitations

- **`firstaid.damage-scale=0.65`:** Remains **`UNVERIFIED`** (no equivalent key exists in original `overrides/config/firstaid.cfg`).
- **Minecraft Java `26.3` client testing:** Remains **`BLOCKED`** (headless Linux VM).
- **Two-account multiplayer testing:** Remains **`BLOCKED`** (no real accounts available).
- Full 1:1 RLCraft gameplay parity is **not** claimed from unit tests and server startup alone.

## 10. Final Verdict

**`REPAIR COMPLETE`**
