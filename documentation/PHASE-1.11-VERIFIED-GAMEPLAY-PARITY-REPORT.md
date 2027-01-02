# PHASE 1.11 — VERIFIED GAMEPLAY PARITY IMPLEMENTATION REPORT

## 1. Executive Summary

Phase 1.11 implemented the verified original **RLCraft v2.9.3** mechanics recovered in Phase 1.10 (`c6df176`) for **`A14-06`**, **`A14-08`**, and **`A14-10`** on branch `phase-1.11-verified-gameplay-parity`.

- **`A14-06` (`Reskillable`):** **`VERIFIED IMPLEMENTATION`** *(exact bytecode-verified XP-level purchasing via `ReskillableMath` + thread-safe `ProgressionModule#purchaseLevelUp`)*
- **`A14-08` (`First Aid`):** **`PARTIAL`** *(`firstaid:plaster` `100024`, `Shiv.zs:1168` recipe, exact original `plaster.png` texture, and HoT queue implemented; `damage-scale=0.65` remains `UNVERIFIED`)*
- **`A14-10` (`Realistic Torches`):** **`VERIFIED IMPLEMENTATION`** *(`realistictorches:matchbox` `100025`, all 3 verified recipes, exact original `matchbox.png` texture, 64 uses, anvil no-repair, and `matchboxCreatesFire` placement)*
- **Third-party JARs committed to Git:** `0`
- **Release tag created:** None
- **Phase 2 started:** No
- **Build & JUnit 5:** **`BUILD SUCCESSFUL in 16s`**, **38 / 38 PASSED**
- **Paper 26.3:** **25 items**, **8 `items.yml` recipes** (+ 5 torch/matchbox recipes), **13 / 13 modules `✔`**, `0` plugin errors
- **Resource Pack:** **25 models / 25 textures**, `83` entries, `SHA-1: b8d902bf366d077506a0f300129b6339a3537a1d`, `testzip=None`, `0` JSON/texture errors
- **Final Verdict:** **`IMPLEMENTATION PARTIAL`** *(due to `A14-08` `damage-scale=0.65` remaining `UNVERIFIED` and no live MC Java 26.3 client / 2-account multiplayer test in this VM)*

## 2. Original Artifact Provenance & SHA-256

All JARs remained in `/tmp/rlcraft-artifacts/` (never committed to Git):

| Mod | Project / File ID | File | SHA-256 |
|---|---|---|---|
| **Reskillable** | `286382` / `2815686` | `Reskillable-1.12.2-1.13.0.jar` | `4f753070e7614790141717277dea0548533894fe32ad4b131c7511cb19bd0305` |
| **First Aid** | `276837` / `4414252` | `firstaid-1.6.22.jar` | `55dfe81a58d20575b6f6aa635d4296370c804fe52b77485b455aa99910da31a4` |
| **Realistic Torches** | `235729` / `3152820` | `RealisticTorches-1.12.2-2.1.2.jar` | `1b060fbd1ceefe2647a305d8143fbecec214b66a745183ff0df6c974410a7467` |

## 3. Implementation Details

### Task A — `A14-06` (`Reskillable`)
- Added [`ReskillableMath.java`](file:///home/antigravity/RLCraft/src/main/java/dev/rlcraft/extreme/progression/ReskillableMath.java):
  - `levelUpCost(level, base=1, staggering={1:1})` → `max(0, base + sum(val where key < level + 1))` = **`2`** for every level `1..31`.
  - `experienceForLevel(level)` and `drainXpForPurchase(totalXp, playerLevel, cost)` matching `ExperienceHelper` and `MessageLevelUp#handleMessage`.
  - `isCapped(level, 32)`, `skillPointsGained(old, new, 2)`, `rank(level, 32) = (8 * level) / 32`.
- Updated [`ProgressionService.java`](file:///home/antigravity/RLCraft/src/main/java/dev/rlcraft/extreme/progression/ProgressionService.java) & [`ProgressionModule.java`](file:///home/antigravity/RLCraft/src/main/java/dev/rlcraft/extreme/progression/ProgressionModule.java):
  - Added `purchaseLevelUp(Player, SkillType)`, `getLevelUpCost(Player, SkillType)`, `getSkillRank(Player, SkillType)`.
  - Per-player `purchaseLocks` (`ConcurrentHashMap<UUID, Object>`) prevents concurrent double-spend; cleaned on `onDisable()` and `onQuit()`.
  - Updated [`config.yml`](file:///home/antigravity/RLCraft/src/main/resources/config.yml) with verified `reskillable:` defaults (`base-level-cost: 1`, `level-cap: 32`, `skill-point-interval: 2`, `level-staggering: {"1": 1}`, `curve.max-level: 32`).
  - Existing `skill_xp` SQLite schema `v3` preserved without breaking migration.

### Task B — `A14-08` (`First Aid` `plaster`)
- Added `plaster` (`custom-model-data: 100024`, `PAPER`, shapeless `[STRING, PAPER]` per `Shiv.zs:1168`) to [`items.yml`](file:///home/antigravity/RLCraft/src/main/resources/items.yml).
- Wired `case "PLASTER"` in [`ItemsModule.java`](file:///home/antigravity/RLCraft/src/main/java/dev/rlcraft/extreme/weapon/ItemsModule.java) to `FirstAidService#queuePlasterHeal(player)` (`2000ms / 2s / 3 × 1.0 HP`).
- Integrated exact original `plaster.png` (`268 B`, SHA-256 `a955a9f89e79ef9d531f5cf60fd5f62c30450b9fb10b506b258b8c677bd9d4fb`) into `releases/RLCraft-ResourcePack-1.0.0.zip`.
- **Unchanged / Unverified:** `firstaid.damage-scale: 0.65` (no matching key in `firstaid.cfg`).

### Task C — `A14-10` (`Realistic Torches` `matchbox`)
- Added `matchbox` (`custom-model-data: 100025`, `FLINT_AND_STEEL`, `max-stack-size: 1`, `max-uses: 64`) to [`items.yml`](file:///home/antigravity/RLCraft/src/main/resources/items.yml).
- Updated [`RealisticTorchModule.java`](file:///home/antigravity/RLCraft/src/main/java/dev/rlcraft/extreme/earlygame/RealisticTorchModule.java):
  - Registered all 3 verified recipes: `matchbox` (`["PPP", "SSS"]`, `PAPER` + `Tag.WOODEN_SLABS`), `matchbox_repair` (`2 × matchbox → 1 × matchbox`), and `relight_torch_matchbox` (`unlit_torch + matchbox → TORCH`).
  - Added `onMatchboxFire` (`matchboxCreatesFire` check, places `Material.FIRE`, decrements uses `64→0`) and `onMatchboxAnvil` (`PrepareAnvilEvent` cancels repair, matching `setNoRepair()`).
  - Added `matchbox-creates-fire: true` and `matchbox-durability: 64` to [`config.yml`](file:///home/antigravity/RLCraft/src/main/resources/config.yml).
- Integrated exact original `matchbox.png` (`3,093 B`, SHA-256 `71a5e53a96b7e0f601c521507f73ef0e28f4672ef32280916b4b897fb4c936f8`) into `releases/RLCraft-ResourcePack-1.0.0.zip`.

## 4. Files Changed

- `src/main/java/dev/rlcraft/extreme/progression/ReskillableMath.java` *(new)*
- `src/main/java/dev/rlcraft/extreme/progression/ProgressionService.java`
- `src/main/java/dev/rlcraft/extreme/progression/ProgressionModule.java`
- `src/main/java/dev/rlcraft/extreme/weapon/ItemsModule.java`
- `src/main/java/dev/rlcraft/extreme/earlygame/RealisticTorchModule.java`
- `src/main/resources/items.yml`
- `src/main/resources/config.yml`
- `releases/RLCraft-ResourcePack-1.0.0.zip`
- `src/test/java/dev/rlcraft/extreme/Phase111ParityImplementationTest.java` *(new)*
- `documentation/PHASE-1.11-VERIFIED-GAMEPLAY-PARITY-REPORT.md` *(new)*

## 5. Resource Pack Changes

- **Before:** `28,511 B`, SHA-1 `b53bd04c17fe2e153563cdcc087124f9ea71fa0a`, `78` entries, `23` models, `23` textures.
- **After:** `33,036 B`, SHA-1 `b8d902bf366d077506a0f300129b6339a3537a1d`, `83` entries, **`25` models, `25` textures**, `testzip=None`, `bad_json=0`, `missing_tex=0`.
- All 23 prior models/textures remain untouched.

## 6. Tests and Build Results

Command: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew clean build --no-daemon`

- **Result:** `BUILD SUCCESSFUL in 16s`
- **Compiler warnings:** `5` (pre-existing `setRemoveWhenFarAway` ×1 + `RecipeChoice.ExactChoice` ×4 for PDC-exact custom recipes).
- **JUnit 5:** **38 / 38 PASSED** (`0` failed, `0` skipped) — including 6 new tests in `Phase111ParityImplementationTest`.

## 7. Paper 26.3 Runtime Results

Isolated server: `/tmp/rlcraft-p111-server` (port `25584`, fresh SQLite DB).

- **Paper:** `26.3-278-ver/26.3@3ea487e (Implementing API version 26.3.build.278-stable)`
- **Startup:** `Done (19.518s)!` — `RLCraft 1.0.0 đã bật (930 ms). Lưu trữ: SQLite (data.db, schema v3).`
- **Migrations:** `v1 → v2 → v3` clean.
- **Loaded:** `25` custom items, `6` custom mobs, `1` dungeon `.nbt`, `8` `items.yml` recipes (+ 5 torch/matchbox recipes).
- **Modules:** `13 / 13 ✔` (boot and after `rlcraft reload` in `208ms`).
- **`rlcraft season`:** `Mùa hiện tại: Đầu Xuân | Ngày 1/21 | Ảnh hưởng nhiệt: -3.0°`.
- **Shutdown:** Clean exit code `0`, `0` plugin errors/exceptions.

## 8. Known Limitations & Remaining Unverified Behavior

- `firstaid.damage-scale=0.65` remains **`UNVERIFIED`** (no equivalent key in `firstaid.cfg`).
- Live graphical Minecraft Java `26.3` client testing and 2-account multiplayer testing remain **`BLOCKED`** in this headless VM.
- Note on crafting `relight_torch_matchbox` in Paper: `RecipeChoice.ExactChoice` matches the exact PDC/durability snapshot of a fresh `matchbox`; in-game testing with a damaged `matchbox` and container-item preservation should be verified on a live client.
- **Legacy `addXp()`** remains callable on `ProgressionService` for backward compatibility; existing Phase 1 event-based XP triggers can be switched off once the user confirms pure vanilla-XP-level purchasing UI integration.

## 9. Final Verdict

**`IMPLEMENTATION PARTIAL`**

*(All verified mechanics from `Reskillable-1.12.2-1.13.0.jar`, `firstaid-1.6.22.jar`, and `RealisticTorches-1.12.2-2.1.2.jar` are implemented, tested `38/38`, and running cleanly on Paper 26.3 with `25/25` Resource Pack assets. Status remains `PARTIAL` because `firstaid.damage-scale=0.65` is unverified and live MC Java 26.3 client / 2-account multiplayer verification remain pending.)*
