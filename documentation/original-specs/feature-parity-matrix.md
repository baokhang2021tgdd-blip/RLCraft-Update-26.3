# Feature Parity Matrix — RLCraft 2.9.3 → Paper 26.3

> **Cập nhật lần cuối:** Phase 0 + Phase 1 (`commit af55887`, `tag v1.1.0-phase1`).
> **Quy ước mức độ:** `EXACT` · `CLOSE` · `PARTIAL` · `MISSING`.
> **Nguyên tắc:** Không đánh dấu `CLOSE`/`EXACT` khi thông số gốc còn `UNVERIFIED` hoặc chưa test in-game trên client Minecraft 26.3.

| # | Hệ thống gốc (v2.9.3) | Spec file | Implementation hiện tại | Parity | Dữ liệu gốc | Kiểm thử | Ghi chú cần làm tiếp |
|---|---|---|---|---|---|---|---|
| 1 | First Aid (8 vùng cơ thể) | [07-first-aid-spec.md](07-first-aid-spec.md) | `FirstAidModule`, `FirstAidGui`, `BodyHealthMath` | `PARTIAL` | `UNVERIFIED` (`firstaid.cfg`) | `UNIT` + `SMOKE` | Hiệu chỉnh HP/damage distribution theo `firstaid.cfg`, thêm Plaster/Medkit & Heart Crystal |
| 2 | SimpleDifficulty (Nhiệt độ) | [08-temperature-thirst-seasons.md](08-temperature-thirst-seasons.md) | `TemperatureModule`, `Season`, `ArmorLiner` | `PARTIAL` | `UNVERIFIED` | `SMOKE` | Hiệu chỉnh biome/weather/season/liner theo config gốc |
| 3 | SimpleDifficulty (Khát & Parasites) | [08-temperature-thirst-seasons.md](08-temperature-thirst-seasons.md) | `ThirstModule`, `BodyCondition.PARASITES`, lửa trại lọc nước | `PARTIAL` | `UNVERIFIED` | `SMOKE` | Thêm Rain Collector, Charcoal Filter, Juice/Canteen đầy đủ |
| 4 | No Tree Punching | [05-crafting-recipes.md](05-crafting-recipes.md) | `NoTreePunchingModule`, `flint_shard`, `plant_fiber`, `flint_hatchet`, `flint_knife` | `PARTIAL` | `UNVERIFIED` | `SMOKE` | Kiểm tra drop rate & công thức chính xác, thêm rơi que từ lá |
| 5 | Realistic Torches & Comforts | [05-crafting-recipes.md](05-crafting-recipes.md) | `RealisticTorchModule`, `unlit_torch`, `sleeping_bag` | `PARTIAL` | `UNVERIFIED` | `SMOKE` | Thêm Matchbox, Hammock, lưu bền thời gian đuốc nếu cần |
| 6 | Random Spawn / Waystones / Death Scroll | [01-mods-and-versions.md](01-mods-and-versions.md) | Chưa có | `MISSING` | `UNVERIFIED` | — | **Phase 2** |
| 7 | Reskillable (8 skills + Traits) | [06-reskillable-and-traits.md](06-reskillable-and-traits.md) | SQLite V3 migrate `COMBAT→ATTACK` + bảng `rlc_player_traits`; code vẫn đang dùng 5 skill | `PARTIAL` | `UNVERIFIED` (`reskillable.cfg`) | `UNIT` (migration) | **Phase 2:** mở đủ 8 kỹ năng, requirements & passive traits |
| 8 | Level Up! Reloaded (Menu L) | [06-reskillable-and-traits.md](06-reskillable-and-traits.md) | Bảng `rlc_player_perks` đã sẵn sàng trong V3 | `MISSING` | `UNVERIFIED` (`levelup2/`) | — | **Phase 2** |
| 9 | Spartan Weaponry + Shields + RLCombat | [03-weapons-and-traits.md](03-weapons-and-traits.md) | `ItemsModule` (7 vũ khí/công cụ tùy chỉnh) | `PARTIAL` | `UNVERIFIED` (`spartanweaponry.cfg`) | `SMOKE` | **Phase 3:** 24 archetype, Reach, Two-Handed, Throwing, Shields, Dragonbone |
| 10 | Baubles (7 ô) & Artifacts | [04-armor-and-requirements.md](04-armor-and-requirements.md) | Chưa có | `MISSING` | `UNVERIFIED` | — | **Phase 3** |
| 11 | Quality Tools & Reforging Station | [04-armor-and-requirements.md](04-armor-and-requirements.md) | Chưa có | `MISSING` | `UNVERIFIED` | — | **Phase 3** |
| 12 | Set Bonus | [04-armor-and-requirements.md](04-armor-and-requirements.md) | Chưa có | `MISSING` | `UNVERIFIED` (`setbonus/`) | — | **Phase 3** |
| 13 | Battle Towers / Doomlike / Roguelike / Recurrent Complex | [09-dungeons-and-loot.md](09-dungeons-and-loot.md) | `DungeonModule` (chỉ khung `.nbt` mẫu) | `MISSING` | `UNVERIFIED` | `SMOKE` (list) | **Phase 4** |
| 14 | So Many Enchantments & Disenchanter | [10-enchantments-and-potions.md](10-enchantments-and-potions.md) | Chưa có | `MISSING` | `UNVERIFIED` | — | **Phase 5** |
| 15 | Potion Core & Rustic | [10-enchantments-and-potions.md](10-enchantments-and-potions.md) | Chưa có | `MISSING` | `UNVERIFIED` | — | **Phase 5** |
| 16 | Lycanites Mobs + Tame/Summon + Mob Events | [02-mobs-and-bosses.md](02-mobs-and-bosses.md) | `MobModule` (6 mob cơ bản), `EventModule` (6 event mẫu) | `MISSING` | `UNVERIFIED` | `SMOKE` | **Phase 6:** Model Adapter (BetterModel/ModelEngine + fallback Display Entity) |
| 17 | Champions / Scaling Health / Blight | [02-mobs-and-bosses.md](02-mobs-and-bosses.md) | Chưa có | `MISSING` | `UNVERIFIED` | — | **Phase 6** |
| 18 | Ice & Fire Dragons + Rahovart / Asmodeus / Amalgalich | [02-mobs-and-bosses.md](02-mobs-and-bosses.md) | Chưa có | `MISSING` | `UNVERIFIED` | — | **Phase 7** |
| 19 | Defiled Lands & The Lost Cities (Datapack) | [09-dungeons-and-loot.md](09-dungeons-and-loot.md) | Chưa có | `MISSING` | `UNVERIFIED` | — | **Phase 8** |
| 20 | Visual/Audio/HUD & QoL (ItemPhysic, Carry On, Locks, Quests) | [01-mods-and-versions.md](01-mods-and-versions.md) | `UiModule` + Resource Pack v1 (17 item + 7 HUD icon) | `PARTIAL` | `UNVERIFIED` | `SMOKE` | **Phase 8–9** |
