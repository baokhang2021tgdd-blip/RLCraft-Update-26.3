# PHASE 1.16 — INDEPENDENT REGRESSION AUDIT REPORT

## 1. Executive Summary

Phase 1.16 performed a strictly **AUDIT-ONLY** independent regression and bytecode audit of Phase 1.15 (`8ab12b1`) on **Paper 26.3** (`Java 25`) against **RLCraft v2.9.3**.

- **Gameplay code / config / assets / DB / tests modified:** **None** (0 files changed except this report).
- **Release tag created:** None.
- **Phase 2 started:** No.
- **Third-party JARs committed:** `0`.
- **Build & JUnit 5:** **`BUILD SUCCESSFUL in 24s`**, **49 / 49 PASSED** (`4` pre-existing deprecation warnings).
- **Paper 26.3 Runtime (`/tmp/rlcraft-p116-server`, port `25589`):** **13 / 13 modules `✔`**, `25` items, `8` `items.yml` recipes (+5 torch/matchbox), reload clean (`234ms`), `0` startup/reload plugin errors.
- **Resource Pack:** Unchanged (`SHA-1: b8d902bf366d077506a0f300129b6339a3537a1d`, `25` models / `25` textures).
- **New defects discovered:** **`D16-01` (`HIGH`)**, **`D16-02` (`MEDIUM`)**, **`D16-03` (`LOW`)**.
- **Client & Multiplayer Verification:** **`BLOCKED`** (headless Linux VM).
- **Final Verdict:** **`AUDIT PARTIAL`**

## 2. Audited Commit and Branch

- **Repository:** `https://github.com/baokhang2021tgdd-blip/RLCraft-Update-26.3`
- **Audited baseline (Phase 1.15):** `8ab12b1` (`phase-1.15-audit-defect-repair`)
- **Audit branch:** `phase-1.16-independent-regression-audit`

## 3. Audit Methodology

- Direct source audit of `PlayerProfile.java`, `ProfileSnapshot.java`, `PlayerDataManager.java`, `SqliteDataStore.java`, `YamlDataStore.java`, `ProgressionModule.java`, `ProgressionService.java`, `RLCraftCommand.java`, `ProfileGui.java`, `RealisticTorchModule.java`, `ItemsModule.java`, and `items.yml`.
- Direct bytecode & data-pack disassembly (`javap -c -p` / ZIP inspection) of Paper 26.3 (`paper-26.3.jar` and `paper-api-26.3.build.278-stable.jar`) for `CraftPlayer#giveExp`, `ServerPlayer#giveExperiencePoints`, `net.minecraft.world.entity.player.Player#giveExperiencePoints`, `InventoryInteractEvent#isCancelled`, and `data/minecraft/tags/item/wool.json`.
- Clean Gradle build (`./gradlew clean build --no-daemon`) and isolated Paper 26.3 startup/reload test (`/tmp/rlcraft-p116-server`, port `25589`).

## 4. Skill Point Persistence Findings (`D14-02`)

- **Verified GOOD:**
  - All 8 canonical skills (`ATTACK`, `DEFENSE`, `MINING`, `GATHERING`, `FARMING`, `BUILDING`, `AGILITY`, `MAGIC`) maintain independent `PTS_<SKILL>` entries inside `PlayerProfile#skillXp` (`COMBAT` normalizes to `PTS_ATTACK`).
  - Points are awarded at `skillPointInterval = 2` inside `synchronized (lock)` in `ProgressionModule#purchaseLevelUp` **only after** `evaluatePurchase == SUCCESS` and `drainXpForPurchase >= 0` (failed purchases award `0` points; concurrent double-award is impossible).
  - `ProfileSnapshot#encodeSkills` / `decodeSkills` persists `PTS_<SKILL>:<double>` identically across both `SqliteDataStore` (`rlc_players.skill_xp`, schema `v3`) and `YamlDataStore` (`players/<uuid>.yml` `skill-xp`).
  - Displayed balance in `/rlcraft levelup <skill>` reads `prog.getSkillPoints(player, skill)` directly from `PlayerProfile`.
- **Atomicity & Cross-Module Findings:**
  - **Within RLCraft storage:** Skill XP (`ATTACK:...`) and skill points (`PTS_ATTACK:...`) are serialized in the **same** `skill_xp` column/field and written in a **single** SQLite `UPSERT_PLAYER` statement (or single YAML file write), so skill level and skill points are **100% atomic with each other**.
  - **`D16-03` (`LOW` — Cross-system crash window):** `purchaseLevelUp` mutates vanilla player XP immediately on the `Player` entity (saved by Paper in `world/playerdata/<uuid>.dat`) while marking `PlayerProfile` dirty for `PlayerDataManager`'s 5-minute periodic autosave (or quit/shutdown flush). An abrupt `SIGKILL` / power loss before autosave could desync vanilla XP from `RLCraft` `data.db`.
  - **`D16-01` (`HIGH` — Cross-module UI regression in `/rlcraft profile`):** `ProfileGui.java:95-112` iterates `SkillType[] skills = SkillType.values()` (**8** skills), while `int[] slots = {11, 12, 13, 14, 15}` and `Material[] icons` still have length **5**! Executing `/rlcraft profile` in-game will throw `ArrayIndexOutOfBoundsException: Index 5 out of bounds for length 5` at `ProfileGui.java:111` (and `ProfileGui` does not yet display `skillPoints`).

## 5. Matchbox Transaction Findings (`D14-03`)

- **Verified GOOD:**
  - `InventoryInteractEvent#isCancelled()` bytecode in `paper-api-26.3.build.278-stable.jar` returns `getResult() == Event.Result.DENY`, so any plugin cancelling at `HIGHEST` via either `setCancelled(true)` or `setResult(Result.DENY)` prevents `onMatchboxCraft` (`@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)`) from running.
  - `onMatchboxCraft` at `MONITOR` never mutates `CraftItemEvent`; shift-click is blocked cleanly at `EventPriority.HIGH` (`onMatchboxShiftClickGuard`).
  - PDC validation in `onPrepareMatchboxCraft` accepts fresh and damaged matchboxes while rejecting vanilla `FLINT_AND_STEEL` and display-name spoofs.
- **Subtle Edge Case Discovered:**
  - **`D16-02` (`MEDIUM` — Hotbar-key + same-tick close duplication race):** `isSafeCraftTakeAction` permits `"HOTBAR_SWAP"` and `"HOTBAR_MOVE_AND_READD"`, while `isCursorCompatibleForCraft` checks only `event.getCursor()` (empty on number-key clicks) and does **not** check whether target hotbar slot `event.getHotbarButton()` can accept the crafted torch. If the target hotbar slot is occupied, Minecraft does not consume the crafting matrix. When the crafting view stays open (`sameTop == true`), `torchAfter >= expectedTorchBefore` (`RealisticTorchModule.java:613`) catches this and aborts safely. **However**, if a client/macro sends a number-key click onto an occupied hotbar slot followed in the **same tick** by a close-window packet, closing the workbench returns the unconsumed `matchbox` to the player AND sets `sameTop = false` at tick `+1`, bypassing the `if (sameTop)` consumption check and running `crafter.getInventory().addItem(returned)` (`line 625`) — duplicating the matchbox.

## 6. Inventory Lifecycle Findings (`D14-04`)

- **Verified GOOD:**
  - Deferred callback (`RealisticTorchModule.java:599-627`) checks `Player#isOnline()`, `crafter.isValid()`, and exact reference identity `crafter.getOpenInventory().getTopInventory() == inv`.
  - Unrelated inventories opened after closing the crafting table are **never** modified.
  - When inventory is full on fallback, `addItem(returned)` overflow drops naturally via `dropItemNaturally` at the player's location without deleting items.
- **Limitation:** See `D16-02` above when `sameTop == false` coincides with an unconsumed failed `HOTBAR_SWAP` craft.

## 7. Wool Tag Findings (`D14-05`)

- **Verified GOOD (`100%` match with `scripts/Shiv.zs:1170`):**
  - Inspected `data/minecraft/tags/item/wool.json` inside `paper-26.3.jar`: contains all **16** standard wool items (`white_wool`, `orange_wool`, `magenta_wool`, `light_blue_wool`, `yellow_wool`, `lime_wool`, `pink_wool`, `gray_wool`, `light_gray_wool`, `cyan_wool`, `purple_wool`, `blue_wool`, `brown_wool`, `green_wool`, `red_wool`, `black_wool`) and excludes carpets, slabs, stairs, and non-wool items.
  - `ItemsModule#resolveIngredientChoice("WOOL")` binds `new RecipeChoice.MaterialChoice(Tag.WOOL)`, `items.yml` specifies `shaped ["SWS"]`, `S: STRING`, `W: WOOL`, `amount: 2`, and reload re-registers cleanly with zero key collisions.

## 8. XP Event Findings (`D14-01` — **`INFO / ACCEPTED`**)

- **Independently Bytecode-Verified on Paper 26.3 (`paper-26.3.jar`):**
  - `CraftPlayer#giveExp(int)` → `giveExp(amount, false)` → `ServerPlayer#giveExperiencePoints(int)` → `net.minecraft.world.entity.player.Player#giveExperiencePoints(int)`.
  - None of those methods instantiate or call `PlayerExpChangeEvent`. Furthermore, `RLCraft` contains **0** `PlayerExpChangeEvent` listeners (`rg` verified). No recursive or duplicate XP modification can occur.
  - Minor cosmetic note: `Player#giveExperiencePoints(int)` invokes `increaseScore(amount)` (vanilla death-screen score counter), which has zero gameplay effect on XP level or bar progress.

## 9. Regression Results

- **Command:** `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew clean build --no-daemon`
- **Result:** `BUILD SUCCESSFUL in 24s`
- **JUnit 5:** **49 / 49 PASSED** (`0` failed, `0` skipped; zero tests weakened or removed)
- **Compiler warnings:** `4` pre-existing Paper 26.3 deprecation warnings (`ExactChoice` ×3, `setRemoveWhenFarAway` ×1)
- **Git diff vs `8ab12b1`:** Clean (`0` code/config/pack/DB edits)
- **Resource Pack SHA-1:** `b8d902bf366d077506a0f300129b6339a3537a1d` (unchanged)

## 10. Paper 26.3 Runtime Evidence

- **Isolated server:** `/tmp/rlcraft-p116-server` (port `25589`, fresh SQLite DB)
- **Paper:** `26.3-278-ver/26.3@3ea487e (Implementing API version 26.3.build.278-stable)`
- **Startup:** `Done (21.417s)!` — `RLCraft 1.0.0 đã bật (993 ms). Lưu trữ: SQLite (data.db, schema v3).`
- **Migrations:** `v1 → v2 → v3` clean.
- **Loaded:** `25` custom items, `6` custom mobs, `1` dungeon `.nbt`, `8` `items.yml` recipes (+5 torch/matchbox recipes).
- **Modules:** `13 / 13 ✔` (boot and after `rlcraft reload` in `234ms`).
- **`rlcraft levelup attack` (console):** `Chỉ người chơi mới dùng được lệnh này.`
- **`rlcraft season`:** `Mùa hiện tại: Đầu Xuân | Ngày 1/21 | Ảnh hưởng nhiệt: -3.0°`.
- **Shutdown:** Clean exit code `0`, `0` startup/reload plugin exceptions.

## 11. New Defect Register

| ID | Severity | File & Location | Reproduction & Actual Behavior | Expected Behavior & Recommended Fix | Status |
|---|---|---|---|---|---|
| **`D16-01`** | **`HIGH`** | `ProfileGui.java:95-112` | `SkillType.values()` has `8` skills, but `slots` (`{11..15}`) and `icons` have length `5`. Running `/rlcraft profile` in-game throws `ArrayIndexOutOfBoundsException: Index 5 out of bounds for length 5`. | Expand `ProfileGui` layout/slots and `icons` array to all `8` `SkillType` values (and display persisted `skillPoints` / `rank`). | **OPEN** |
| **`D16-02`** | **`MEDIUM`** | `RealisticTorchModule.java:483-500, 606-626` | Pressing a hotbar number key (`HOTBAR_SWAP` / `HOTBAR_MOVE_AND_READD`) onto an occupied hotbar slot on `relight_torch_matchbox` and closing the crafting window in the same tick bypasses `if (sameTop)` torch-consumption check and calls `addItem(returned)`, duplicating the matchbox. | Reject `HOTBAR_SWAP` / `HOTBAR_MOVE_AND_READD` (or validate `event.getHotbarButton()` target slot compatibility before scheduling) so unconsumed hotbar clicks never schedule `later(1L)`. | **OPEN** |
| **`D16-03`** | **`LOW`** | `ProgressionModule.java:387-400` | `purchaseLevelUp` updates vanilla player XP immediately but waits for periodic autosave / quit to flush `PlayerProfile` to SQLite/YAML. | Optionally trigger an async single-profile save after successful `purchaseLevelUp` to narrow crash-desync window. | **OPEN** |

## 12. Remaining Limitations

- **A. `firstaid.damage-scale=0.65`:** Remains **`UNVERIFIED`** (no equivalent key in original `firstaid.cfg`).
- **B. Minecraft Java `26.3` client testing:** Remains **`BLOCKED`** (headless Linux VM).
- **C. Two-account multiplayer testing:** Remains **`BLOCKED`** (no real accounts available).
- Complete RLCraft 1:1 parity is **not** claimed from unit tests or server startup alone.

## 13. Final Verdict

**`AUDIT PARTIAL`**

*(`D14-01` and `D14-05` are 100% bytecode/datapack-verified, 49/49 JUnit tests and Paper 26.3 startup/reload pass cleanly, and `D14-02`/`D14-03`/`D14-04` core paths work as designed. Verdict is `AUDIT PARTIAL` because independent cross-module inspection uncovered an unresolved **`HIGH`** UI crash in `/rlcraft profile` (`D16-01`) and a **`MEDIUM`** hotbar-swap + same-tick-close duplication race (`D16-02`).)*
