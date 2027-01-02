# PHASE 1.14 — INDEPENDENT REGRESSION AUDIT REPORT

## 1. Executive Summary

Phase 1.14 performed a strictly **AUDIT-ONLY** independent regression audit of Phase 1.13 (`5cfe6da`) against the recovered official **RLCraft v2.9.3** references (`Reskillable-1.12.2-1.13.0.jar`, `firstaid-1.6.22.jar`, `RealisticTorches-1.12.2-2.1.2.jar`, `scripts/Shiv.zs`).

- **Gameplay code / assets / config / DB modified:** **None** (0 files changed except this report).
- **Release tag created:** None.
- **Phase 2 started:** No.
- **Third-party JARs committed:** `0`.
- **Build & JUnit 5:** **`BUILD SUCCESSFUL in 20s`**, **44 / 44 PASSED** (`4` compiler warnings).
- **Paper 26.3:** **13 / 13 modules `✔`**, reload clean (`317ms`), `0` plugin errors.
- **Resource Pack:** Unchanged (`SHA-1: b8d902bf366d077506a0f300129b6339a3537a1d`, `25` models / `25` textures).
- **New defects found:** **`D14-03` (`HIGH`)**, **`D14-02` (`MEDIUM`)**, **`D14-04` (`MEDIUM`)**, **`D14-05` (`LOW`)**, **`D14-01` (`LOW`/info)**.
- **Client & Multiplayer Verification:** **`BLOCKED`** (headless Linux VM).
- **Final Verdict:** **`AUDIT PARTIAL`**

## 2. Audited Commit and Branch

- **Repository:** `https://github.com/baokhang2021tgdd-blip/RLCraft-Update-26.3`
- **Audited baseline (Phase 1.13):** `5cfe6da` (`phase-1.13-regression-defect-repair`)
- **Audit branch:** `phase-1.14-independent-regression-audit`

## 3. Audit Methodology

- Line-by-line inspection of `ReskillableMath.java`, `ProgressionModule.java`, `RLCraftCommand.java`, `RealisticTorchModule.java`, `ItemsModule.java`, `items.yml`, and `config.yml`.
- Cross-check against bytecode from `Reskillable-1.12.2-1.13.0.jar` and `RealisticTorches-1.12.2-2.1.2.jar`, `overrides/config/firstaid.cfg`, and `overrides/scripts/Shiv.zs:1170`.
- Full Gradle clean build (`./gradlew clean build --no-daemon`) and isolated Paper 26.3 server test (`/tmp/rlcraft-p114-server`, port `25587`).

## 4. `D12-01` Findings — Reskillable Progression

- **Verified GOOD:**
  - `ReskillableMath#currentPlayerXp(level, exp, expToLevel)` matches `ExperienceHelper#getPlayerXP` (`getExperienceForLevel(level) + (int)(exp * expToLevel)`), avoiding stale `player.getTotalExperience()`.
  - `experienceForLevel(int)`, `levelUpCost(int)` (`2` for levels `1..31`), `isCapped(level, 32)`, `skillPointsGained`, `rank(level, 32)` match bytecode verbatim.
  - Per-player `purchaseLocks` prevents concurrent double-spending; cleaned on `onDisable()` and `onQuit()`.
  - `/rlcraft levelup <skill>` enforces `rlcraft.player`, rejects non-player senders (verified on Paper console), rejects invalid names & legacy `"COMBAT"` alias, and tab-completes all 8 skills.
  - All 5 legacy action-XP listeners are gated behind `action-xp-enabled: false` without disabling equipment requirement gates.
  - SQLite schema `v3` remains fully compatible.
- **Findings:**
  - **`D14-01` (`LOW`, info):** `ProgressionModule#purchaseLevelUp` resets XP via `setExp(0)/setLevel(0)/setTotalExperience(0)` then `giveExp(newTotalXp)`, which fires `PlayerExpChangeEvent` (could be observed/modified by external plugins).
  - **`D14-02` (`MEDIUM`):** `skillPointInterval` is loaded and tested in `ReskillableMath`, but `ProgressionModule#purchaseLevelUp` does **not** yet persist/award skill points inside `PlayerProfile` (nor display them in `/rlcraft levelup`).

## 5. `D12-02` Findings — Realistic Torches / Matchbox

- **Verified GOOD:**
  - Fresh and damaged matchboxes match via `Material.FLINT_AND_STEEL` + PDC identity validation in `PrepareItemCraftEvent` (vanilla flint-and-steel and display-name-spoofed items are rejected).
  - `matchbox_repair` clamps repaired uses to `Math.min(matchboxDurability, defA.maxUses())`.
  - Shift-click crafting is blocked on `relight_torch_matchbox`.
  - Anvil repair is blocked (`PrepareAnvilEvent`).
- **Findings:**
  - **`D14-03` (`HIGH`):** `RealisticTorchModule#onMatchboxCraft` runs at `EventPriority.HIGH` (not `MONITOR`) and does **not** verify `event.getAction()` / cursor compatibility before scheduling `later(1L, ...)`. If another plugin cancels the craft at `HIGHEST`, OR if the player clicks the result while holding an incompatible item on the cursor (so Bukkit aborts the craft and leaves the matrix unconsumed), tick +1 finds `current[targetMatrixSlot]` occupied and executes `crafter.getInventory().addItem(returned)` → **matchbox duplication**.
  - **`D14-04` (`MEDIUM`):** `onMatchboxCraft` writes back to `inv.setMatrix(current)` 1 tick later without verifying `crafter.getOpenInventory().getTopInventory() == inv`. If the player closes the crafting table on the same tick, the returned matchbox can be placed into a closed transient inventory instead of the player's inventory/ground.

## 6. `D12-03` Findings — Bandage Recipe

- **Verified GOOD:**
  - `items.yml` defines `type: shaped`, `amount: 2`, `shape: ["SWS"]`, `S: STRING`, `W: WHITE_WOOL`.
  - `ItemsModule#registerRecipes` parses `recipe.amount` (clamped `1..64`) and registers `recipe_bandage` without colliding with any other recipe key.
  - Bandage item identity (`100003`) and HoT healing behavior (`3000ms / 4s / 6 × 1.0 HP`) remain unchanged.
- **Finding:**
  - **`D14-05` (`LOW`):** `scripts/Shiv.zs:1170` uses `<minecraft:wool:*>` (any wool color), whereas `items.yml` currently accepts only `WHITE_WOOL`.

## 7. Regression Test Results

- **Command:** `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew clean build --no-daemon`
- **Result:** `BUILD SUCCESSFUL in 20s`
- **JUnit 5:** **44 / 44 PASSED** (`0` failed, `0` skipped)
- **Compiler warnings:** `4` (`setRemoveWhenFarAway` ×1, `RecipeChoice.ExactChoice` ×3 — no new critical/high warnings)
- **Resource Pack SHA-1:** `b8d902bf366d077506a0f300129b6339a3537a1d` (unchanged)
- **Git diff vs `5cfe6da`:** Clean (zero unintended code/config/asset edits; zero third-party JARs).

## 8. Paper 26.3 Runtime Evidence

- **Isolated server:** `/tmp/rlcraft-p114-server` (port `25587`, fresh SQLite DB)
- **Paper:** `26.3-278-ver/26.3@3ea487e (Implementing API version 26.3.build.278-stable)`
- **Startup:** `Done (22.028s)!` — `RLCraft 1.0.0 đã bật (1066 ms). Lưu trữ: SQLite (data.db, schema v3).`
- **Loaded:** `25` custom items, `6` custom mobs, `1` dungeon `.nbt`, `8` `items.yml` recipes (+ 5 torch/matchbox recipes).
- **Modules:** `13 / 13 ✔` (boot and after `rlcraft reload` in `317ms`).
- **`rlcraft levelup attack` (console):** `Chỉ người chơi mới dùng được lệnh này.`
- **`rlcraft season`:** `Mùa hiện tại: Đầu Xuân | Ngày 1/21 | Ảnh hưởng nhiệt: -3.0°`.
- **Shutdown:** Clean exit code `0`, `0` plugin errors/exceptions (`ERROR: No key layers in MapLike[{}]` is vanilla flat-world config in temp `server.properties`).

## 9. Remaining Limitations

- **A. `firstaid.damage-scale=0.65`:** Confirmed **absent** from original `overrides/config/firstaid.cfg` (`rg` returned zero matches) → remains **`UNVERIFIED`**.
- **B. Minecraft Java `26.3` client testing:** **`BLOCKED`** (headless Linux VM).
- **C. Two-account multiplayer testing:** **`BLOCKED`** (no real accounts available).

## 10. Defect Register

| ID | Severity | File & Method | Summary | Recommended Repair | Status |
|---|---|---|---|---|---|
| **`D14-03`** | **`HIGH`** | `RealisticTorchModule#onMatchboxCraft` | Runs at `HIGH` priority without validating cursor/pickup action or `HIGHEST` cancellation; failed craft leaves matrix intact and triggers `addItem(returned)` duplication. | Run at `EventPriority.MONITOR` (`ignoreCancelled = true`), reject non-taking clicks/incompatible cursors, and only return matchbox if `unlit_torch` was actually consumed. | **OPEN** |
| **`D14-02`** | **`MEDIUM`** | `ProgressionModule#purchaseLevelUp` | `skillPointInterval` is not persisted/awarded into `PlayerProfile`. | Add skill-point persistence or explicitly mark skill points out of scope until Phase 2 traits. | **OPEN** |
| **`D14-04`** | **`MEDIUM`** | `RealisticTorchModule#onMatchboxCraft` | `later(1L, ...)` writes to `inv.setMatrix` without checking whether the crafting view is still open. | Check `crafter.getOpenInventory().getTopInventory() == inv` before writing back; otherwise `addItem` / drop naturally. | **OPEN** |
| **`D14-05`** | **`LOW`** | `src/main/resources/items.yml` (`bandage`) | Uses `WHITE_WOOL` only instead of `Tag.WOOL` (`<minecraft:wool:*>` in `Shiv.zs:1170`). | Support wool tag (`WOOL`) if full wool-color parity is desired. | **OPEN** |
| **`D14-01`** | **`LOW`** | `ProgressionModule#purchaseLevelUp` | `giveExp(newTotalXp)` fires `PlayerExpChangeEvent`. | Document or compute level/bar progress directly if external plugin interference is observed. | **INFO** |

## 11. Final Verdict

**`AUDIT PARTIAL`**

*(Build, 44/44 unit tests, Resource Pack 25/25, SQLite `v3`, and Paper 26.3 13/13 module startup/reload all pass cleanly. However, independent transaction review discovered one **`HIGH`** duplication edge case (`D14-03`) and two **`MEDIUM`** gaps (`D14-02`, `D14-04`), while `firstaid.damage-scale=0.65` remains `UNVERIFIED` and live MC Java 26.3 client / 2-account multiplayer testing remain `BLOCKED`.)*
