# PHASE 1.10 — ORIGINAL MOD ARTIFACT RECOVERY REPORT

## 1. Executive Summary

Phase 1.10 recovered and inspected **all three exact official mod JARs** referenced by the official **RLCraft v2.9.3** `manifest.json` (`Minecraft 1.12.2`, `Forge 14.23.5.2860`) directly from the legitimate CurseForge download API (`HTTP 200 OK`), stored exclusively outside Git in `/tmp/rlcraft-artifacts/`.

- **Gameplay code modified:** None.
- **Resource Pack modified:** None.
- **Third-party JARs committed to Git:** None (`0`).
- **Phase 2 started:** No.
- **Release tag created:** None.
- **Final Verdict:** **`SOURCE RECOVERY COMPLETE`** *(for the three target Phase 1 artifacts: `Reskillable`, `First Aid`, `Realistic Torches`)*.

> **Note:** Recovering and documenting original evidence does **not** by itself mark `A14-06`, `A14-08`, or `A14-10` as `FIXED` in code. Code changes require separate authorization.

## 2. Task A — Manifest Recovery & Artifact Provenance

All artifacts downloaded from `https://www.curseforge.com/api/v1/mods/<projectID>/files/<fileID>/download` to `/tmp/rlcraft-artifacts/` and verified with `unzip -t` (`No errors detected`).

| Mod Name | Manifest Index | Project ID | File ID | Exact File Name | Version | Size (bytes) | SHA-256 | Integrity |
|---|---|---|---|---|---|---|---|---|
| **Reskillable** (`lanse505`) | `manifest[101]` | `286382` | `2815686` | `Reskillable-1.12.2-1.13.0.jar` | `1.12.2-1.13.0` | `338,650` | `4f753070e7614790141717277dea0548533894fe32ad4b131c7511cb19bd0305` | `OK` |
| **First Aid** (`ichttt`) | `manifest[172]` | `276837` | `4414252` | `firstaid-1.6.22.jar` | `1.6.22` | `493,904` | `55dfe81a58d20575b6f6aa635d4296370c804fe52b77485b455aa99910da31a4` | `OK` |
| **Realistic Torches** (`Chaosyr`) | `manifest[35]` | `235729` | `3152820` | `RealisticTorches-1.12.2-2.1.2.jar` | `1.12.2-2.1.2` | `75,064` | `1b060fbd1ceefe2647a305d8143fbecec214b66a745183ff0df6c974410a7467` | `OK` |

## 3. Task B — Reskillable (`A14-06`) — **`VERIFIED`**

- **Artifact:** `Reskillable-1.12.2-1.13.0.jar` (`projectID: 286382`, `fileID: 2815686`, SHA-256 `4f753070e7614790141717277dea0548533894fe32ad4b131c7511cb19bd0305`)
- **Evidence locations (`javap -c -p`):**
  - `codersafterdark.reskillable.api.skill.Skill#getLevelUpCost(int)` + `lambda$getLevelUpCost$0`
  - `codersafterdark.reskillable.api.skill.Skill#getRank(int)`
  - `codersafterdark.reskillable.api.skill.SkillConfig` constructor defaults
  - `codersafterdark.reskillable.api.data.PlayerSkillInfo#levelUp()`, `#setLevel(int)`, `#isCapped()`, `#getLevelUpCost()`
  - `codersafterdark.reskillable.network.MessageLevelUp#handleMessage(...)`
- **Verified exact formulas & behavior:**
  1. **XP level cost formula:**
     ```java
     int cost = baseLevelCost + levelStaggering.entrySet().stream()
         .filter(e -> e.getKey() < currentLevel + 1) // key <= currentLevel
         .mapToInt(Map.Entry::getValue)
         .sum();
     return Math.max(0, cost);
     ```
     - Mod constructor defaults: `levelCap=32`, `skillPointInterval=2`, `baseLevelCost=3`.
     - **RLCraft v2.9.3 override (`config/reskillable.cfg`):** `Base Level Cost = 1`, `Level Staggering = [1|1]`.
     - **Resulting cost in RLCraft v2.9.3:** For every level `1..31`, `1 + (1 < level + 1 ? 1 : 0)` = **`2`** (constant).
  2. **Level-up button behavior (`MessageLevelUp.handleMessage`):**
     - Checks `!isCapped()` (`level < levelCap`).
     - Checks `player.experienceLevel >= cost` (or creative mode).
     - Posts `LevelUpEvent.Pre` (cancellable).
     - Drains XP via `ExperienceHelper.drainPlayerXP(player, ExperienceHelper.getExperienceForLevel(cost))` (i.e. XP points equivalent to `cost` levels from 0, **not** subtracting `cost` directly from `player.experienceLevel`).
     - Calls `levelUp()`, saves/syncs, posts `LevelUpEvent.Post`.
  3. **Skill point interval (`PlayerSkillInfo.levelUp`):** `level++`; if `level % skillPointInterval == 0` (`interval = 2`), `skillPoints++`.
  4. **Level cap (`PlayerSkillInfo.isCapped`):** `level >= levelCap` (`32`).
  5. **Rank (`Skill.getRank`):** `(8 * level) / levelCap`.
- **Comparison with current Paper implementation:**
  - **Does NOT match.** Current `ProgressionModule` + `LevelCurve` uses custom action-XP leveling (`baseXp=100`, `exponent=1.35`, `maxLevel=50`) instead of vanilla-XP-level purchasing.
- **Status:** Evidence **`VERIFIED`**; implementation gap `A14-06` remains **unfixed** pending authorized implementation.

## 4. Task C — First Aid (`A14-08`) — **`PARTIAL`**

- **Artifact:** `firstaid-1.6.22.jar` (`projectID: 276837`, `fileID: 4414252`, SHA-256 `55dfe81a58d20575b6f6aa635d4296370c804fe52b77485b455aa99910da31a4`)
- **Evidence locations:**
  - `assets/firstaid/models/item/plaster.json` → `layer0: "firstaid:items/plaster"`
  - `assets/firstaid/textures/items/plaster.png` (`268 bytes`, SHA-256 `a955a9f89e79ef9d531f5cf60fd5f62c30450b9fb10b506b258b8c677bd9d4fb`)
  - `assets/firstaid/textures/items/bandage.png` (`298 bytes`, SHA-256 `823b2c56ea08a6738a0e8c20435e84cc76df9f36aa6907e19f9005f677862ba5`)
  - `assets/firstaid/recipes/plaster.json` (mod default `SS/WW` shaped — **overridden** by RLCraft `scripts/Shiv.zs:263,1168` to shapeless `[ore:string, minecraft:paper]`).
  - `assets/firstaid/recipes/bandage.json` (mod default `S S / WWW / S S` — **overridden** by RLCraft `scripts/Shiv.zs:264,1170` to shaped `["SWS"]` → `2 × firstaid:bandage`).
  - `overrides/config/firstaid.cfg`: `bandage` (`applyTime=3000ms`, `secondsPerHeal=4`, `totalHeals=6`), `plaster` (`applyTime=2000ms`, `secondsPerHeal=2`, `totalHeals=3`).
- **Original `damage-scale` configuration:** No `damage-scale` config key exists in `firstaid.cfg` (`B:scaleMaxHealth=true` scales max health to hearts). The plugin's `firstaid.damage-scale: 0.65` remains a Paper-specific tuning parameter (`UNVERIFIED` against original).
- **Comparison with current Paper implementation:**
  - HoT queue timings match `firstaid.cfg` (`BANDAGE_SPEC`, `PLASTER_SPEC`).
  - `firstaid:plaster` item and texture are **not yet added** to `items.yml` / Resource Pack.
  - `damage-scale: 0.65` has no original equivalent.
- **Status:** Texture & recipe evidence **`VERIFIED`**; `damage-scale` remains **`UNVERIFIED`**; overall `A14-08` remains **`PARTIAL`**.

## 5. Task D — Realistic Torches (`A14-10`) — **`VERIFIED`** *(evidence)*

- **Artifact:** `RealisticTorches-1.12.2-2.1.2.jar` (`projectID: 235729`, `fileID: 3152820`, SHA-256 `1b060fbd1ceefe2647a305d8143fbecec214b66a745183ff0df6c974410a7467`)
- **Evidence locations:**
  - `assets/realistictorches/recipes/matchbox.json`:
    - Type: `forge:ore_shaped`
    - Pattern: `["PPP", "SSS"]` (`P` = `minecraft:paper`, `S` = `ore:slabWood`)
    - Result: `1 × realistictorches:matchbox`
  - `assets/realistictorches/recipes/matchbox_repair.json`:
    - Type: `minecraft:crafting_shapeless`
    - Ingredients: `2 × realistictorches:matchbox`
    - Result: `1 × realistictorches:matchbox`
  - `assets/realistictorches/recipes/torch_lit.json`:
    - Type: `minecraft:crafting_shapeless`
    - Ingredients: `realistictorches:torch_unlit` + `realistictorches:matchbox` (any damage)
    - Result: `1 × realistictorches:torch_lit`
  - `assets/realistictorches/models/item/matchbox.json` → `layer0: "realistictorches:items/matchbox"`
  - `assets/realistictorches/textures/items/matchbox.png` (`3,093 bytes`, SHA-256 `71a5e53a96b7e0f601c521507f73ef0e28f4672ef32280916b4b897fb4c936f8`)
  - `com.chaosthedude.realistictorches.items.ItemMatchbox.class` (`javap -c -p`):
    - Max stack size: `1` (`func_77625_d(1)`)
    - Max damage: `matchboxDurability - 1` (`64 - 1 = 63`, i.e. 64 uses) when `> 0`
    - `setNoRepair()` on anvil; `hasContainerItem()` returns `true` (reusable in crafting)
    - Right-click block (`func_180614_a`): if `matchboxCreatesFire` is `true`, places `Blocks.FIRE` on adjacent air block with flint-and-steel sound and damages item by `1`.
- **Comparison with current Paper implementation:**
  - `generate-lit-torches: false` and `burn-seconds: 28800` match `realistictorches.cfg`.
  - `matchbox` item, `matchbox` / `matchbox_repair` / `torch_lit` (via matchbox) recipes, and texture are **not yet implemented**.
  - 3 Paper 26.3 deprecation warnings remain unchanged.
- **Status:** Recipe, texture, and bytecode behavior **`VERIFIED`**; implementation gap `A14-10` remains **unfixed** pending authorized implementation.

## 6. Repository Safety Check

- Downloaded JARs live solely in `/tmp/rlcraft-artifacts/` (outside `/home/antigravity/RLCraft`).
- Zero gameplay files modified.
- Zero Resource Pack assets modified.
- Zero release tags created.
- Phase 2 NOT started.

## 7. Final Verdict

**`SOURCE RECOVERY COMPLETE`**

*(All three exact official RLCraft v2.9.3 mod JARs — `Reskillable-1.12.2-1.13.0.jar`, `firstaid-1.6.22.jar`, and `RealisticTorches-1.12.2-2.1.2.jar` — have been legitimately recovered, checksummed, integrity-verified, and inspected. The only remaining unverified item is `firstaid.damage-scale=0.65`, which is a Paper-specific tuning parameter with no original config key. Next step: authorize a controlled implementation phase to apply the verified `A14-06`, `A14-08`, and `A14-10` changes.)*
