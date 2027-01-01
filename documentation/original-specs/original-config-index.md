# Original Config Index — `RLCraft 1.12.2 - Release v2.9.3.zip`

Tất cả file dưới đây được kiểm tra **trực tiếp** trong `overrides/config/` của archive gốc (`SHA-256: 5caa25d31f47f4ac69846e4faa741811baa9239804747769f6d54f7b1bbf1291`).

| Mod / Nhóm | Đường dẫn trong archive | Trạng thái | Số file | Dung lượng | SHA-256 (file đơn) |
|---|---|---|---|---|---|
| First Aid | `overrides/config/firstaid.cfg` | `VERIFIED` | 1 | `23,924 B` | `87f91d24db0cc330…` |
| Reskillable | `overrides/config/reskillable.cfg` | `VERIFIED` | 1 | `72,771 B` | `1ac769d4a3da8238…` |
| CompatSkills | `overrides/config/compatskills.cfg` | `VERIFIED` | 1 | `1,554 B` | `84f78b9fb3651ad8…` |
| Level Up! Reloaded (cfg) | `overrides/config/levelup2.cfg` | `VERIFIED` | 1 | `11,246 B` | `9355d0a1d55091ac…` |
| Level Up! Reloaded (dir) | `overrides/config/levelup2/` | `VERIFIED` | `27` | `27,511 B` | *(thư mục)* |
| SimpleDifficulty (cfg) | `overrides/config/simpledifficulty.cfg` | `VERIFIED` | 1 | `21,485 B` | `d33fc2f77eae0fb7…` |
| SimpleDifficulty (dir) | `overrides/config/simpledifficulty/` | `VERIFIED` | `9` | `11,061 B` | *(thư mục)* |
| Serene Seasons | `overrides/config/sereneseasons/` | `VERIFIED` | `3` | `24,548 B` | *(thư mục)* |
| Armor Underwear | `overrides/config/wabbity_armorunder.cfg` | `VERIFIED` | 1 | `10,511 B` | `265dc531d853495d…` |
| Spartan Weaponry | `overrides/config/spartanweaponry.cfg` | `VERIFIED` | 1 | `33,749 B` | `352567ab01b969e8…` |
| Spartan Fire | `overrides/config/spartanfire.cfg` | `VERIFIED` | 1 | `735 B` | `2c2a16eea790ef57…` |
| Spartan Shields | `overrides/config/spartanshields.cfg` | `VERIFIED` | 1 | `8,681 B` | `a6b46f984e5c5e84…` |
| Quality Tools | `overrides/config/qualitytools/` | `VERIFIED` | `16` | `112,398 B` | *(thư mục)* |
| Set Bonus | `overrides/config/setbonus/` | `VERIFIED` | `1` | `17,360 B` | *(thư mục)* |
| Lycanites Mobs | `overrides/config/lycanitesmobs/` | `VERIFIED` | `506` | `728,942 B` | *(thư mục)* |
| Ice and Fire | `overrides/config/ice_and_fire.cfg` | `VERIFIED` | 1 | `14,826 B` | `4810aef8122d5173…` |
| Champions (cfg) | `overrides/config/champions.cfg` | `VERIFIED` | 1 | `15,898 B` | `308a75eb1dced040…` |
| Champions (dir) | `overrides/config/champions/` | `VERIFIED` | `2` | `2,872 B` | *(thư mục)* |
| Scaling Health | `overrides/config/scalinghealth/` | `VERIFIED` | `1` | `35,580 B` | *(thư mục)* |
| So Many Enchantments | `overrides/config/somanyenchantments.cfg` | `VERIFIED` | 1 | `14,731 B` | `3a4cfde0115269ce…` |
| Potion Core | `overrides/config/potioncore.cfg` | `VERIFIED` | 1 | `12,432 B` | `6b0feaf70e3543f5…` |
| Disenchanter | `overrides/config/disenchanter.cfg` | `VERIFIED` | 1 | `7,174 B` | `ac928184c86a6986…` |
| No Tree Punching | `overrides/config/notreepunching.cfg` | `VERIFIED` | 1 | `5,383 B` | `082460bb282e0924…` |
| Realistic Torches | `overrides/config/realistictorches.cfg` | `VERIFIED` | 1 | `2,538 B` | `edba04b097e0d164…` |
| Comforts | `overrides/config/comforts.cfg` | `VERIFIED` | 1 | `1,114 B` | `c686b18bfe788365…` |

## Các thông số cốt lõi trích xuất trực tiếp (`VERIFIED`)

### First Aid (`overrides/config/firstaid.cfg`)
- `general.hardMode` = `true`
- `general.scaleMaxHealth` = `true`, `general.capMaxHealth` = `false`
- `general.vanillaHealthCalculation` = `AVERAGE_ALL`
- `general.damagesystem.causeDeathHead` = `true`, `causeDeathBody` = `true`
- `general.damagesystem.maxHealth*` (**tất cả 8 vùng**) = **`6`** (`Head=6, Body=6, LeftArm=6, RightArm=6, LeftLeg=6, RightLeg=6, LeftFoot=6, RightFoot=6`)
- `general.externalhealing.allowNaturalRegeneration` = `false`, `allowOtherHealingItems` = `true`, `sleepHealPercentage` = `0.50`
- `general.debuffs.head`: `blindness=true`, `nausea=false`
- `general.debuffs.body`: `nausea=true`, `weakness=true` (`<=0.21` str 1, `<=0.11` str 2)
- `general.debuffs.arms`: `mining_fatigue=true` (`<=0.21` str 1, `<=0.01` str 2)
- `general.debuffs.legsandfeet`: `slowness=true` (`<=0.41` str 1, `<=0.21` str 2, `<=0.01` str 4)
- `general.internalhealing.bandage`: `applyTime=3000`, `secondsPerHeal=4`, `totalHeals=6`
- `general.internalhealing.plaster`: `applyTime=2000`, `secondsPerHeal=2`, `totalHeals=3`

### Realistic Torches (`overrides/config/realistictorches.cfg`)
- `general.torch.burnoutTime` = **`576000` ticks** (= `28,800` giây = **8 giờ**)
- `general.torch.noRelight` = `false`
- `general.matchbox.durability` = `64`, `matchbox.createsFire` = `true`
- `remove_recipes.recipes.removeRecipes` = `minecraft:torch`, `tconstruct:stone_torch`

### No Tree Punching (`overrides/config/notreepunching.cfg`)
- `balance.flintKnappingChance` = **`0.6`**, `flintKnappingSuccessChance` = **`1.0`**
- `balance.tallGrassDropPlantFiberChance` = **`0.5`** *(yêu cầu dùng dao/knife)*
- `balance.leavesStickDropChance` = **`0.3`**
- `balance.logChoppingChance` = **`0.7`**
- `balance.fireStarterFireStartChance` = **`0.5`**
- `balance.canPickUpRocks` = `true`

### Comforts (`overrides/config/comforts.cfg`)
- `general."Sleeping Bag Break Chance"` = **`0.0`**
- `general."Well-Rested"` = **`true`**, `"Sleepy Factor"` = **`2.0`**
- `general.toughasnails."Insulated Sleeping Bags"` = **`true`**

### Serene Seasons & SimpleDifficulty (`sereneseasons/seasons.cfg`, `simpledifficulty.cfg`)
- `seasons.cfg`: `"Day Duration"` = `24000`, `"Sub Season Duration"` = **`7`** (= **21 ngày/mùa**), `"Starting Sub Season"` = `1` (Early Spring)
- `simpledifficulty.cfg`: `SeasonMidSpring=0`, `SeasonMidSummer=5`, `SeasonMidAutumn=0`, `SeasonMidWinter=-14`
- `simpledifficulty.cfg`: `RainCollectorFillChance=2` (1/2), `ResistancePotionDurationLong=9600`

### Armor Underwear (`overrides/config/wabbity_armorunder.cfg`)
- `thickness_limit` = **`3`**, `enrich_loot_tables` = `true`, `include_goopaks` = `true`, `include_special_liners` = `false`
