# PHASE 1.12 — INDEPENDENT REGRESSION AUDIT REPORT

## 1. Executive Summary

Phase 1.12 performed a strictly **AUDIT-ONLY** independent regression audit of Phase 1.11 (`2695a12`) against the recovered official **RLCraft v2.9.3** mod JARs (`Reskillable-1.12.2-1.13.0.jar`, `firstaid-1.6.22.jar`, `RealisticTorches-1.12.2-2.1.2.jar`).

- **Gameplay code / assets / config modified:** **None** (0 files changed except this report).
- **Release tag created:** None.
- **Phase 2 started:** No.
- **Build & JUnit 5:** **`BUILD SUCCESSFUL in 30s`**, **38 / 38 PASSED** (`5` deprecation warnings).
- **Paper 26.3:** **13 / 13 modules `✔`**, `25` custom items, `8` `items.yml` recipes (+ 5 torch/matchbox recipes), reload clean (`279ms`), `0` plugin errors.
- **Resource Pack:** `33,036 bytes`, `SHA-1: b8d902bf366d077506a0f300129b6339a3537a1d`, `testzip=None`, `83` entries, `25` models / `25` textures.
- **New defects discovered:** **`D12-01` (HIGH)**, **`D12-02` (HIGH)**, **`D12-03` (MEDIUM)** — documented below, **NOT fixed**.
- **Client & Multiplayer Verification:** **`BLOCKED`** (headless Linux VM).
- **Final Verdict:** **`AUDIT PARTIAL`**

## 2. Baseline Commit

- **Repository:** `https://github.com/baokhang2021tgdd-blip/RLCraft-Update-26.3`
- **Baseline commit (Phase 1.11):** `2695a12` (`phase-1.11-verified-gameplay-parity`)
- **Audit branch:** `phase-1.12-independent-regression-audit`

## 3. Audit Methodology

- Bytecode disassembly (`javap -c -p`) of `ExperienceHelper.class` (`Reskillable-1.12.2-1.13.0.jar`) and `ItemMatchbox.class` (`RealisticTorches-1.12.2-2.1.2.jar`).
- Line-by-line inspection of `ReskillableMath.java`, `ProgressionModule.java`, `ProgressionService.java`, `RealisticTorchModule.java`, `ItemsModule.java`, `items.yml`, `config.yml`.
- Numerical verification of XP deduction across vanilla levels `0, 1, 2, 5, 10, 20, 30`.
- Full automated Resource Pack / item ID / CMD / recipe-key collision checks.
- Clean Gradle build (`./gradlew clean build --no-daemon`) and isolated Paper 26.3 server test (`/tmp/rlcraft-p112-server`, port `25585`).

## 4. Original Source Evidence

- **`Reskillable-1.12.2-1.13.0.jar`** (SHA-256 `4f753070e7614790141717277dea0548533894fe32ad4b131c7511cb19bd0305`):
  - `ExperienceHelper#getPlayerXP`: `getExperienceForLevel(level) + (int)(experience * xpBarCap())`
  - `ExperienceHelper#getExperienceForLevel`: `0→0`, `1..16→lv²+6lv`, `17..31→(int)(2.5lv²-40.5lv+360)`, `32+→(int)(4.5lv²-162.5lv+2220)`
  - `ExperienceHelper#drainPlayerXP`: `addPlayerXP(player, -amount)`
- **`firstaid-1.6.22.jar`** (SHA-256 `55dfe81a58d20575b6f6aa635d4296370c804fe52b77485b455aa99910da31a4`) + `scripts/Shiv.zs:1168,1170`.
- **`RealisticTorches-1.12.2-2.1.2.jar`** (SHA-256 `1b060fbd1ceefe2647a305d8143fbecec214b66a745183ff0df6c974410a7467`):
  - `torch_lit.json`: accepts `"item": "realistictorches:matchbox", "data": 32767` (any damage).
  - `ItemMatchbox#getContainerItem`: returns a copy with `damage + 1` (reusable in crafting until max damage).

## 5. Reskillable Findings

- **`ReskillableMath.experienceForLevel(int)`** matches `ExperienceHelper.getExperienceForLevel(int)` **100% identically** across all ranges (`cost=2 → drain=16 XP`):
  - Level `0`: `0 XP` → `REJECTED`
  - Level `1`: `7 XP` → `REJECTED`
  - Level `2`: `16 XP` → `0 XP`
  - Level `5`: `55 XP` → `39 XP`
  - Level `10`: `160 XP` → `144 XP`
  - Level `20`: `550 XP` → `534 XP`
  - Level `30`: `1395 XP` → `1379 XP`
- **Level-up cost (1..31):** `2` (verified). **Cap:** `32` (verified). **Skill point interval:** `2` (verified). **Rank:** `(8 * level) / 32` (verified).
- **DEFECT `D12-01` (`HIGH`):** `ProgressionModule#purchaseLevelUp` reads `player.getTotalExperience()` instead of computing `experienceForLevel(player.getLevel()) + Math.round(player.getExp() * player.getExpToLevel())` (in Bukkit/Paper, `getTotalExperience()` can be stale after `/xp` or `setLevel`). In addition, `purchaseLevelUp` has no player command/GUI trigger wired yet, and legacy action-XP listeners remain active alongside it.

## 6. First Aid Findings

- `plaster` ID (`plaster`), CMD (`100024`), shapeless recipe (`[STRING, PAPER]`), original texture SHA-256 (`a955a9f89e79ef9d531f5cf60fd5f62c30450b9fb10b506b258b8c677bd9d4fb`), and HoT queue (`2000ms / 2s / 3 × 1.0 HP`) are **VERIFIED**.
- `bandage` behavior (`3000ms / 4s / 6 × 1.0 HP`, `BLEEDING` cure) and death/quit/disable cleanup remain intact.
- **`damage-scale=0.65`:** Remains **`UNVERIFIED`** (no equivalent key in `firstaid.cfg`).
- **Pre-existing gap `D12-03` (`MEDIUM`):** `items.yml` `bandage` recipe is still `shapeless [PAPER, STRING, WHITE_WOOL] → 1` instead of `Shiv.zs:1170` `shaped ["SWS"] → 2`.

## 7. Realistic Torches Findings

- `matchbox` ID (`matchbox`), CMD (`100025`), `max-stack-size: 1`, `max-uses: 64`, original texture SHA-256 (`71a5e53a96b7e0f601c521507f73ef0e28f4672ef32280916b4b897fb4c936f8`), `onMatchboxFire` (`matchboxCreatesFire`), `onMatchboxAnvil` (`setNoRepair()`), and `matchbox` crafting recipe (`["PPP", "SSS"]`, `PAPER` + `Tag.WOODEN_SLABS`) are **VERIFIED**.
- **DEFECT `D12-02` (`HIGH`):** `RealisticTorchModule#registerMatchboxRecipes` uses `RecipeChoice.ExactChoice(List.of(matchbox))` for `matchbox_repair` and `relight_torch_matchbox`. Because `ItemFactory` stores remaining uses in ItemMeta/PDC/lore, **damaged matchboxes (63/64 uses) will NOT match** either recipe, AND no `CraftItemEvent` handler returns the damaged container matchbox when crafting `relight_torch_matchbox` (it consumes the whole 64-use matchbox on 1 torch). Also `matchboxDurability` in `config.yml` does not override `max-uses: 64` in `items.yml`.

## 8. Cross-Module Findings

- **13/13 modules** registered cleanly with no duplicate listeners or duplicate recipe keys.
- **`items.yml` IDs:** `25` total, `25` unique.
- **CustomModelData:** `25` total, `25` unique (`100001..100025`).
- **Recipe keys:** `8` in `ItemsModule` (`recipe_<id>`) + `5` in `RealisticTorchModule` (`relight_torch_coal`, `relight_torch_charcoal`, `matchbox`, `matchbox_repair`, `relight_torch_matchbox`) — **`0` collisions**.
- **Resource Pack:** `testzip=None`, `83` entries, `25` models, `25` textures, `0` malformed JSON, `0` missing references.

## 9. Build and Test Results

- **Command:** `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew clean build --no-daemon`
- **Result:** `BUILD SUCCESSFUL in 30s`
- **JUnit 5:** **38 / 38 PASSED** (`0` failed)
- **Compiler warnings:** `5` (`setRemoveWhenFarAway` ×1, `RecipeChoice.ExactChoice` ×4)
- **JAR:** `build/libs/RLCraft-1.0.0.jar` (`314,438 bytes`)
- **Resource Pack:** `releases/RLCraft-ResourcePack-1.0.0.zip` (`33,036 bytes`, SHA-1 `b8d902bf366d077506a0f300129b6339a3537a1d`)

## 10. Paper 26.3 Runtime Results

- **Isolated server:** `/tmp/rlcraft-p112-server` (port `25585`, fresh SQLite DB)
- **Paper:** `26.3-278-ver/26.3@3ea487e (Implementing API version 26.3.build.278-stable)`
- **Startup:** `Done (22.756s)!` — `RLCraft 1.0.0 đã bật (1075 ms). Lưu trữ: SQLite (data.db, schema v3).`
- **Migrations:** `v1 → v2 → v3` clean.
- **Loaded:** `25` custom items, `6` custom mobs, `1` dungeon `.nbt`, `8` `items.yml` recipes (+ 5 torch/matchbox recipes).
- **Modules:** `13 / 13 ✔` (boot and after `rlcraft reload` in `279ms`).
- **`rlcraft season`:** `Mùa hiện tại: Đầu Xuân | Ngày 1/21 | Ảnh hưởng nhiệt: -3.0°`.
- **Shutdown:** Clean exit code `0`, `0` plugin errors/exceptions (`ERROR: No key layers in MapLike[{}]` is vanilla flat-world config in temp `server.properties`).

## 11. Client and Multiplayer Limitations

- **Minecraft Java 26.3 client verification:** **`BLOCKED`** (headless Linux VM).
- **Two-account multiplayer verification:** **`BLOCKED`** (no real accounts available).
- Manual verification must cover: damaged matchbox crafting/relighting/repair, shift-click crafting, full-inventory overflow, `purchaseLevelUp` XP bar deduction, plaster & bandage HoT visuals, and 2-player `SLEEPING_BAG` isolation.

## 12. Defect List with Severity

| ID | Severity | File & Method | Evidence / Actual Behavior | Expected Behavior | Status |
|---|---|---|---|---|---|
| **`D12-01`** | **`HIGH`** | `ProgressionModule#purchaseLevelUp` | Uses `player.getTotalExperience()` (can be stale in Paper); no player command/GUI trigger wired; legacy action-XP listeners remain active. | Compute exact total XP via `experienceForLevel(level) + round(exp * expToLevel)` matching `ExperienceHelper#getPlayerXP`; expose player level-up trigger. | **OPEN** |
| **`D12-02`** | **`HIGH`** | `RealisticTorchModule#registerMatchboxRecipes` | `ExactChoice(freshMatchbox)` rejects damaged matchboxes (63/64 uses); missing container-item return consumes whole matchbox on `relight_torch_matchbox`; `matchboxDurability` config not synced to `ItemFactory`. | Accept any-damage matchboxes (`data: 32767`) in `relight_torch_matchbox` & `matchbox_repair`; return `uses - 1` container item on craft. | **OPEN** |
| **`D12-03`** | **`MEDIUM`** | `src/main/resources/items.yml` (`bandage`) | `bandage` recipe is `shapeless [PAPER, STRING, WHITE_WOOL] → 1` (pre-existing). | `scripts/Shiv.zs:1170` overrides to `shaped ["SWS"] → 2 × bandage`. | **OPEN** |

## 13. Final Acceptance Verdict

**`AUDIT PARTIAL`**

*(The build, 38/38 unit tests, Resource Pack 25/25 integrity, and Paper 26.3 13/13 module startup/reload all pass cleanly. However, independent bytecode audit uncovered two `HIGH` defects — `D12-01` and `D12-02` — plus one `MEDIUM` pre-existing recipe gap `D12-03`, while `damage-scale=0.65` remains `UNVERIFIED` and live MC Java 26.3 client / 2-account multiplayer testing remain `BLOCKED`.)*
