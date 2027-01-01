# Original Recipe & Script Index — `overrides/scripts/` (`RLCraft v2.9.3`)

Tất cả file script CraftTweaker được đọc trực tiếp từ archive gốc `RLCraft 1.12.2 - Release v2.9.3.zip`.

| File script | Số dòng | `addShaped` | `addShapeless` | `remove` | `removeByRecipeName` | `replace` | Ghi chú |
|---|---|---|---|---|---|---|---|
| `overrides/scripts/IronArmorTest.zs test` | 26 | 4 | 0 | 0 | 0 | 0 | Backup / inactive filename |
| `overrides/scripts/LootTweaker_Champions.zs` | 20 | 0 | 0 | 0 | 0 | 0 | Active `.zs` |
| `overrides/scripts/LootTweaker_FMB.zs` | 62 | 0 | 0 | 0 | 0 | 0 | Active `.zs` |
| `overrides/scripts/LootTweaker_LostCities.zs` | 154 | 0 | 0 | 0 | 0 | 0 | Active `.zs` |
| `overrides/scripts/LootTweaker_SAmulet.zs` | 12 | 0 | 0 | 0 | 0 | 0 | Active `.zs` |
| `overrides/scripts/Shiv.zs` | 2108 | 180 | 51 | 299 | 75 | 0 | Active `.zs` |
| `overrides/scripts/Shiv2.zs` | 837 | 88 | 31 | 59 | 0 | 0 | Active `.zs` |
| `overrides/scripts/whatever.zs asdadasd` | 18 | 0 | 0 | 0 | 0 | 0 | Backup / inactive filename |
| `overrides/scripts/why.zs` | 58 | 0 | 0 | 0 | 0 | 0 | Active `.zs` |

## Trích đoạn recipe/rule liên quan early-game & survival (đọc trực tiếp từ `.zs`)
- `Shiv.zs:263` — `recipes.remove(<firstaid:plaster>);`
- `Shiv.zs:264` — `recipes.remove(<firstaid:bandage>);`
- `Shiv.zs:266` — `recipes.remove(<roughtweaks:plaster>);`
- `Shiv.zs:267` — `recipes.remove(<roughtweaks:bandage>);`
- `Shiv.zs:405` — `recipes.remove(<firstaid:bandage>);`
- `Shiv.zs:512` — `recipes.remove(<srparasites:biomepurifier>);`
- `Shiv.zs:1149` — `recipes.addShapeless("lolarecipe5",<roughtweaks:plaster>,[<roughtweaks:salve>|<rustic:aloe_vera>,<ore:string>,<minecraft:paper>]);`
- `Shiv.zs:1151` — `recipes.addShaped("lolarecipe6",<roughtweaks:bandage>,`
- `Shiv.zs:1168` — `recipes.addShapeless("lolarecipe10",<firstaid:plaster>,[<ore:string>,<minecraft:paper>]);`
- `Shiv.zs:1170` — `recipes.addShaped("lolarecipe11",<firstaid:bandage>*2,`
- `Shiv.zs:1263` — `// [[null,<realistictorches:matchbox>.anyDamage().transformDamage(),null],`
- `Shiv.zs:1349` — `recipes.addShapeless("lolarecipe39",<realistictorches:torch_lit>,[<realistictorches:torch_unlit>,<minecraft:flint_and_steel>.anyDamage().tra`
- `Shiv.zs:1550` — `recipes.addShaped("lolarecipe76",<simpledifficulty:dragon_canteen>,`
- `Shiv.zs:1552` — `[<simpledifficulty:iron_canteen:*>],`
- `Shiv.zs:1667` — `[<minecraft:glass_pane>,<minecraft:torch>,<minecraft:glass_pane>],`
- `Shiv.zs:1697` — `[<minecraft:iron_nugget>,<minecraft:torch>,<minecraft:iron_nugget>],`
- `Shiv.zs:1702` — `[<minecraft:gold_nugget>,<minecraft:torch>,<minecraft:gold_nugget>],`
- `Shiv.zs:1707` — `[<iceandfire:silver_nugget>,<minecraft:torch>,<iceandfire:silver_nugget>],`
- `Shiv.zs:1950` — `recipes.addShapeless("lolarecipe132",<iceandfire:sea_serpent_fang>,[<ore:toolKnife>.transformDamage(1),<iceandfire:fishing_spear:*>]);`
- `Shiv.zs:1952` — `recipes.addShapeless("lolarecipe132a",<minecraft:slime_ball>,[<ore:toolKnife>.transformDamage(1),<familiarfauna:snail_shell:*>]);`
- `Shiv2.zs:52` — `<spartanweaponry:throwing_knife_steel:*>.addTooltip(format.gold("+2 damage against Nether mobs and Fire elementals"));`
- `Shiv2.zs:108` — `<ore:spartanThrowingKnife>.add(<spartanweaponry:throwing_knife_steel:*>, <spartanweaponry:throwing_knife_wood:*>, <spartanweaponry:throwing_`
- `Shiv2.zs:805` — `//Default Canteen`
- `Shiv2.zs:806` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:canteen>.withTag({Doses: 1, CanteenType: 3}), <simpledifficulty:canteen>.withT`
- `Shiv2.zs:807` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:canteen>.withTag({Doses: 1, CanteenType: 3}), <simpledifficulty:canteen>.withT`
- `Shiv2.zs:808` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:canteen>.withTag({Doses: 2, CanteenType: 3}), <simpledifficulty:canteen>.withT`
- `Shiv2.zs:809` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:canteen>.withTag({Doses: 3, CanteenType: 3}), <simpledifficulty:canteen>.withT`
- `Shiv2.zs:810` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:canteen>.withTag({Doses: 3, CanteenType: 3}), <simpledifficulty:canteen>.withT`
- `Shiv2.zs:812` — `//Iron Canteen Purified`
- `Shiv2.zs:813` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:iron_canteen>.withTag({Doses: 1, CanteenType: 3}), <simpledifficulty:iron_cant`
- `Shiv2.zs:814` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:iron_canteen>.withTag({Doses: 1, CanteenType: 3}), <simpledifficulty:iron_cant`
- `Shiv2.zs:815` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:iron_canteen>.withTag({Doses: 2, CanteenType: 3}), <simpledifficulty:iron_cant`
- `Shiv2.zs:816` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:iron_canteen>.withTag({Doses: 3, CanteenType: 3}), <simpledifficulty:iron_cant`
- `Shiv2.zs:817` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:iron_canteen>.withTag({Doses: 4, CanteenType: 3}), <simpledifficulty:iron_cant`
- `Shiv2.zs:818` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:iron_canteen>.withTag({Doses: 5, CanteenType: 3}), <simpledifficulty:iron_cant`
- `Shiv2.zs:819` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:iron_canteen>.withTag({Doses: 6, CanteenType: 3}), <simpledifficulty:iron_cant`
- `Shiv2.zs:820` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:iron_canteen>.withTag({Doses: 6, CanteenType: 3}), <simpledifficulty:iron_cant`
- `Shiv2.zs:822` — `//Iron Canteen Dirty`
- `Shiv2.zs:823` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:iron_canteen>.withTag({Doses: 6, CanteenType: 0}), <simpledifficulty:iron_cant`
- `Shiv2.zs:824` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:iron_canteen>.withTag({Doses: 6, CanteenType: 0}), <simpledifficulty:iron_cant`
- `Shiv2.zs:825` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:iron_canteen>.withTag({Doses: 6, CanteenType: 0}), <simpledifficulty:iron_cant`
- `Shiv2.zs:826` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:iron_canteen>.withTag({Doses: 6, CanteenType: 0}), <simpledifficulty:iron_cant`
- `Shiv2.zs:827` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:iron_canteen>.withTag({Doses: 6, CanteenType: 0}), <simpledifficulty:iron_cant`
- `Shiv2.zs:828` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:iron_canteen>.withTag({Doses: 6, CanteenType: 0}), <simpledifficulty:iron_cant`
- `Shiv2.zs:830` — `//Dragon Canteen`
- `Shiv2.zs:831` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:dragon_canteen>.withTag({Doses: 8, CanteenType: 3}), <simpledifficulty:dragon_`
- `Shiv2.zs:832` — `//mods.inspirations.Cauldron.addFluidRecipe(<simpledifficulty:dragon_canteen>.withTag({Doses: 8, CanteenType: 3}), <simpledifficulty:dragon_`
