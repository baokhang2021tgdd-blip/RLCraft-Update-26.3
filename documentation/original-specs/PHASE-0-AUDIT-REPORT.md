# Phase 0 Acceptance Audit Report — `RLCraft-Update-26.3`

- **Ngày audit:** `2027-01-01`
- **Commit được kiểm tra:** `8e24c35` (code Phase 1 từ `af55887`, tag `v1.1.0-phase1`)
- **Baseline chuẩn:** `RLCraft 1.12.2 - Release v2.9.3.zip` (CurseForge file `4612979`, Forge `14.23.5.2860`)
- **Phạm vi audit:** Đọc toàn bộ 12 tài liệu trong `documentation/original-specs/`, đối chiếu với toàn bộ cấu hình & mã nguồn Phase 1, kiểm tra SQLite migration & tương thích dữ liệu cũ. **Không sửa code gameplay hoặc cấu hình.**

---

## KẾT LUẬN CUỐI CÙNG: **`BLOCKED`**

> [!CAUTION]
> **Không đủ điều kiện chuyển sang Phase 2** theo đúng tiêu chí của dự án ("Không đánh dấu Phase 0 hoàn thành nếu vẫn còn dữ liệu bắt buộc chưa được xác minh").
> Có 2 lý do chặn cứng:
> 1. **Thiếu dữ liệu gốc bắt buộc:** Chưa có gói `RLCraft 1.12.2 - Release v2.9.3.zip` (`manifest.json`, `config/`, `scripts/`), nên **10/10 file spec** vẫn chứa số liệu **`UNVERIFIED`**.
> 2. **Phase 1 có sai lệch cụ thể đã xác minh trực tiếp trong repo** (công thức đứt gãy cho item mới, khoá config thiếu khai báo, Resource Pack thiếu 6 item, `SkillType` lệch với schema V3, thiếu assert `body_parts` round-trip).

---

## 1. Những mục đã xác minh (`VERIFIED`)

| Mục | Nội dung đã xác minh | Bằng chứng / Nguồn |
|---|---|---|
| Baseline modpack | `RLCraft v2.9.3`, MC `1.12.2`, Forge `14.23.5.2860`, server flags bắt buộc (`allow-flight=true`, `difficulty=3`, `max-tick-time=-1`, `enable-command-block=true`) | CurseForge `4612979`, MCMod `modpack/16.html` |
| Danh mục mod cốt lõi | Tên & vai trò của **51 mod cốt lõi**, trong đó **34 mod** có version đã xác minh từ MCMod (`First Aid 1.6.22`, `Serene Seasons 1.2.18`, `Realistic Torches 2.1.2`, `Comforts 1.4.1.3`, `Ice and Fire 1.7.1`, `Baubles 1.5.2`, `Bountiful Baubles 0.1.8`, `Quality Tools 1.0.7`, `So Many Enchantments 0.5.5`, `The Disenchanter 1.8`, `Potion Core 1.9`, `Champions 1.0.11.10`, `Bloodmoon 1.5.3`, v.v.) | `01-mods-and-versions.md` |
| Kiến trúc cốt lõi đã xác minh | 8 vùng First Aid (`HEAD, BODY, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG, LEFT_FOOT, RIGHT_FOOT`), HEAD/BODY = 0 tử vong; 8 kỹ năng Reskillable (`Attack, Defense, Mining, Gathering, Farming, Building, Agility, Magic`); 3 boss cuối Lycanites (`Rahovart` Nether, `Asmodeus` End, `Amalgalich` Lost Cities) có damage cap; SimpleDifficulty thay Tough As Nails ở 2.9.x | `02`, `04`, `06`, `07`, `08` |
| Cú pháp YAML hiện tại | `6/6` file YAML trong `src/main/resources/` (`config.yml`, `items.yml`, `messages.yml`, `mobs.yml`, `plugin.yml`, `structures.yml`) hợp lệ theo SnakeYAML đi kèm Paper 26.3 | Log `jshell` + SnakeYAML (commit `af55887`) |
| Build & Unit test Phase 1 | `BUILD SUCCESSFUL`, **8/8 tests PASSED** (`SqliteStorageTest` ×3, `LevelCurveTest` ×1, `BodyHealthMathTest` ×4) | Gradle task `task-518` |
| Paper 26.3 Boot & Migration thực tế | Plugin bật trong `926 ms`, tự backup `data.db.bak-v2`, chạy migration lên `schema v3`, cả **13 module** đều `✔` | `/tmp/rlcraft-test-server/phase1.log` |

---

## 2. Những mục còn thiếu dữ liệu (`UNVERIFIED`)

| Tài liệu | Dữ liệu bắt buộc còn thiếu | File gốc cần cung cấp từ `v2.9.3.zip` |
|---|---|---|
| `01-mods-and-versions.md` | Version chính xác của **17/51 mod** (`SimpleDifficulty`, `Armor Underwear`, `No Tree Punching`, `Reskillable`, `Level Up! Reloaded`, `Spartan Weaponry`, `RLCombat`, `Rustic`, `Lycanites Mobs`, `Scaling Health`, `Battle Towers`, `Roguelike Dungeons`, `The Lost Cities`, `Waystones`, `RLMixins`...) | `manifest.json` |
| `02-mobs-and-bosses.md` | HP, damage, speed, spawn conditions, drop tables, damage cap, mob events | `config/lycanitesmobs/`, `config/iceandfire.cfg`, `config/champions.cfg`, `config/scalinghealth/`, `config/incontrol/` |
| `03-weapons-and-traits.md` | Danh sách đủ 24 loại vũ khí Spartan, damage/speed/reach/traits từng tier, shields, dragonbone | `config/spartanweaponry.cfg`, `config/spartanfire.cfg` |
| `04-armor-and-requirements.md` | Chỉ số giáp, Set Bonus, bảng Baubles/Artifacts, Quality Tools modifiers & xác suất roll | `config/setbonus/`, `config/qualitytools/`, `config/bountifulbaubles.cfg`, `config/trinketsandbaubles.cfg` |
| `05-crafting-recipes.md` | Toàn bộ công thức tùy chỉnh của RLCraft | `scripts/` (CraftTweaker) |
| `06-reskillable-and-traits.md` | Chi phí XP từng level, toàn bộ skill requirements, passive traits, Level Up! Reloaded perks | `config/reskillable.cfg`, `config/levelup2/` |
| `07-first-aid-spec.md` | HP mặc định từng vùng, cap Heart Crystal, phân bổ damage theo source, healing speed/item | `config/firstaid.cfg` |
| `08-temperature-thirst-seasons.md` | Độ dài mùa, bảng nhiệt độ biome, insulation/cooling từng giáp & liner, tụt khát & xác suất Parasites | `config/simpledifficulty/`, `config/sereneseasons/`, `config/armorunder/` |
| `09-dungeons-and-loot.md` | Cấu trúc `.rcst`/`.tml`, mật độ sinh, loot tables các dungeon | `config/battletowers.cfg`, `config/roguelike_dungeons/`, `config/dldungeonsjbg/`, `structures/` |
| `10-enchantments-and-potions.md` | Enchant bật/tắt, max level, conflict rules, công thức; danh sách potion Core & Disenchanter | `config/somanyenchantments/`, `config/potioncore.cfg`, `config/disenchanter.cfg` |

**Kiểm tra Feature Parity Matrix (`feature-parity-matrix.md`):**
- `EXACT`: **0 / 20** (0%)
- `CLOSE`: **0 / 20** (0%)
- `PARTIAL`: **7 / 20** (35%) — #1 First Aid, #2 Nhiệt độ, #3 Khát & Parasites, #4 No Tree Punching, #5 Realistic Torches/Comforts, #7 Reskillable (chỉ DB prep), #9 Spartan Weapons (7 item), #20 UI/Pack *(tính chuẩn là **8/20** nếu đếm cả #20; bảng hiện tại đang có 8 dòng `PARTIAL` và 12 dòng `MISSING`)*
- `MISSING`: **12 / 20** (60%)
- **Không có dòng nào** có `Dữ liệu gốc` đã xác minh (`20/20` đều `UNVERIFIED`).

> **Lỗi nhỏ phát hiện trong báo cáo audit trước:** Tổng số dòng `PARTIAL` thực tế trong `feature-parity-matrix.md` là **8** (#1, #2, #3, #4, #5, #7, #9, #20) và `MISSING` là **12** (không phải 5/15 như báo cáo trước khi thêm Phase 1). Đã ghi nhận chính xác tại đây.

---

## 3. Những sai lệch & mâu thuẫn đã phát hiện trong Phase 1

| Mã | Mức độ | Mô tả sai lệch | Bằng chứng trong repo |
|---|---|---|---|
| **D1** | **Cao** | **Resource Pack lệch với `items.yml`:** `items.yml` có **23** item (`custom-model-data: 100001–100023`), nhưng `releases/RLCraft-ResourcePack-1.0.0.zip` chỉ có **17** model/texture (`100001–100017`). 6 item Phase 1 (`flint_shard`, `plant_fiber`, `flint_hatchet`, `flint_knife`, `unlit_torch`, `sleeping_bag`) chưa có model/texture. | `grep -c custom-model-data: items.yml` = `23`; `unzip -l ... \| grep models/item/` = `17` |
| **D2** | **Trung bình** | **Khoá cấu hình đọc trong code nhưng chưa khai báo trong `config.yml`:** `temperature.season.enabled`, `temperature.season.days-per-season`, `thirst.raw-water.parasites-chance`, `conditions.parasites.damage` đang fallback giá trị cứng trong Java. | `TemperatureModule.java`, `RLCraftCommand.java`, `ThirstModule.java`, `ConditionModule.java` vs `config.yml` lines 60–110 |
| **D3** | **Cao** | **Công thức No Tree Punching bị đứt gãy:** `NoTreePunchingModule` rơi ra `flint_shard` và `plant_fiber`, nhưng công thức `flint_hatchet` và `flint_knife` trong `items.yml` vẫn dùng `FLINT` và `STRING` vanilla. Hai item mới hiện không dùng để chế được gì. | `src/main/resources/items.yml` (`flint_hatchet`, `flint_knife`) |
| **D4** | **Cao** | **`unlit_torch` không có công thức thắp lại:** Lore ghi *"Ghép cùng Than để thắp lại"*, nhưng chưa có `recipe:` trong `items.yml` hoặc code đăng ký recipe. | `src/main/resources/items.yml` (`unlit_torch`) |
| **D5** | **Cao** | **Sai lệch First Aid vs thiết kế gốc:** (a) `onDamage` không gọi `syncVanillaHealth`, nên thanh tim vanilla có thể lệch với HP 8 vùng sau đòn đánh không chí mạng; (b) `FirstAidGui` chỉ nhận `BANDAGE`/`GOLDEN_APPLE`, thiếu `Plaster` và `Medkit`; (c) `damage-scale: 0.65` là giá trị tạm chưa kiểm chứng từ `firstaid.cfg`; (d) `partForHitHeight` dồn cả vùng tay vào `BODY` và chỉ roll 35% ngẫu nhiên sang tay. | `FirstAidModule.java`, `BodyHealthMath.java` |
| **D6** | **Cao** | **Lệch pha `SkillType` vs SQLite V3:** Migration V3 đã đổi `COMBAT` → `ATTACK` trong DB, nhưng `SkillType.java` vẫn chỉ có 5 giá trị cũ (`COMBAT, MINING, GATHERING, DEFENSE, MAGIC`); `MobModule`, `EventModule`, `ProgressionModule` vẫn gọi `SkillType.COMBAT`; `ItemFactory.skillLabel()` chưa có nhãn `ATTACK`, `FARMING`, `BUILDING`, `AGILITY`. Hiện tại chỉ sống sót nhờ alias trong `PlayerProfile.java`. | `SkillType.java`, `MobModule.java:446`, `EventModule.java:281`, `ProgressionModule.java:143`, `ItemFactory.java:125` |
| **D7** | **Thấp** | **Edge case trong Migration V3:** `if (combatXp != null && combatXp > 0)` bỏ qua bản ghi `COMBAT:0.0`, khiến chuỗi `COMBAT:0.0` vẫn còn sót trong cột `skill_xp` cũ. | `Migrations.java:133-134` |
| **D8** | **Trung bình** | **`RealisticTorchModule` không lưu bền:** Danh sách đuốc cháy lưu trong `ConcurrentHashMap` RAM; restart server sẽ xoá toàn bộ bộ đếm thời gian đuốc. | `RealisticTorchModule.java` |
| **D9** | **Trung bình** | **`sleeping_bag` bỏ qua kiểm tra multiplayer:** Nhấp phải lập tức đặt `setTime(1000L)` cho cả thế giới mà không kiểm tra người chơi khác hoặc quái xung quanh. | `ItemsModule.java:255-274` |
| **D10** | **Thấp** | **Thiếu unit test cho `body_parts` round-trip & module mới:** `SqliteStorageTest.createsSchemaAndPersistsRoundTrip` vẫn dùng constructor cũ (không truyền `bodyParts`). Chưa có unit test cho `Season`, `ArmorLiner`, `NoTreePunchingModule`. | `SqliteStorageTest.java:35-41` |
| **D11** | **Thấp** | **2 cảnh báo deprecated khi compile:** `MobModule.java:228` (`setRemoveWhenFarAway`) và `ItemsModule.java:114` (`ShapelessRecipe#getIngredientList`). | Gradle `:compileJava` log |

---

## 4. Audit Database Migration & Tương thích dữ liệu cũ

- **Đường dẫn nâng cấp `V1 → V2 → V3`:** Đã kiểm chứng thực tế trên Paper 26.3 (`data.db.bak-v2` được tạo tự động trước khi chạy V3) và bằng unit test `SqliteStorageTest#migratesV1ToV3WithBackupAndPreservesSkillXp`.
- **Bảo toàn dữ liệu người chơi cũ:**
  - `COMBAT:150.0;MINING:40.0` được migrate an toàn thành `ATTACK:150.0;MINING:40.0` (không mất XP).
  - Cột `body_parts` thêm bằng `ALTER TABLE ... DEFAULT ''`, an toàn cho bảng có sẵn dữ liệu.
  - Bảng `rlc_player_traits` và `rlc_player_perks` dùng `CREATE TABLE IF NOT EXISTS`, sẵn sàng cho Phase 2.
  - `YamlDataStore` đã đọc/ghi `body-parts` đồng bộ với SQLite.
  - `ProfileSnapshot` giữ constructor tương thích ngược 12 tham số.
- **Rủi ro cần xử lý ở lần chỉnh tiếp theo:**
  1. Dọn edge case `COMBAT:0.0` (D7).
  2. Bổ sung unit test xác minh round-trip `bodyParts` cho cả SQLite và YAML (D10).
  3. Đồng bộ `SkillType` lên đủ 8 kỹ năng trước khi có code nào khác gọi `SkillType.parse("ATTACK")` (D6).

---

## 5. Những thay đổi bắt buộc trước khi bắt đầu Phase 2

1. **Bổ sung dữ liệu gốc `RLCraft v2.9.3`** (`manifest.json`, `config/`, `scripts/`) để thay thế toàn bộ mục `UNVERIFIED` trong `documentation/original-specs/`.
2. **Sửa lỗi chức năng Phase 1 đã xác minh:**
   - **D2:** Khai báo đầy đủ `temperature.season.*`, `thirst.raw-water.parasites-chance`, `conditions.parasites.damage` vào `config.yml`.
   - **D3 & D4:** Nối lại công thức `flint_shard` / `plant_fiber` (và lưu ý công thức `unlit_torch` + than) trong `items.yml`.
   - **D5:** Đồng bộ thanh tim vanilla an toàn sau sát thương First Aid, bổ sung `Plaster`/`Medkit` nếu khớp `firstaid.cfg`.
   - **D6:** Loại bỏ lệch pha `COMBAT` vs `ATTACK` khi triển khai đủ 8 kỹ năng Reskillable.
   - **D1:** Cập nhật Resource Pack bổ sung 6 texture/model (`100018–100023`).
   - **D10:** Bổ sung unit test `bodyParts` round-trip (SQLite + YAML), `Season`, và `ArmorLiner`.
3. **Không tự động chuyển Phase 2** cho đến khi người dùng xác nhận các mục trên (hoặc chấp nhận rõ phạm vi giới hạn nếu muốn tạm bỏ qua trích xuất config gốc).

---

## 6. Kết quả kiểm thử & bằng chứng hiện có

| Loại kiểm thử | Kết quả | Chi tiết |
|---|---|---|
| YAML validation (SnakeYAML) | **PASS (6/6)** | `config.yml`, `items.yml`, `messages.yml`, `mobs.yml`, `plugin.yml`, `structures.yml` |
| Compile (`./gradlew build`, Java 25) | **PASS (2 warnings)** | Cảnh báo deprecated tại `MobModule.java:228` & `ItemsModule.java:114` |
| Unit tests (JUnit 5) | **PASS (8/8)** | `SqliteStorageTest` ×3, `LevelCurveTest` ×1, `BodyHealthMathTest` ×4 *(chưa test `bodyParts` round-trip)* |
| Headless Smoke Test (Paper 26.3 build 278) | **PASS startup / PARTIAL commands** | Bật sạch 13 module trong `926 ms`, backup `data.db.bak-v2`, migrate `schema v3`. *Lệnh console trong lượt test trước gửi quá sớm (trước khi level load xong nên Paper trả NPE `getLevel()` is null).* |
| In-game Client Test (MC 26.3) | **NOT RUN** | Môi trường không có Minecraft client đồ họa |
| Resource Pack parity check | **FAIL (17/23)** | Thiếu 6 item mới của Phase 1 (`100018–100023`) |
