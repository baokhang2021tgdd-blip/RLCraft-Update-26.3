# Phase 1 Internal Defect Repair Report — `RLCraft-Update-26.3`

- **Ngày thực hiện:** `2027-01-01`
- **Phạm vi:** Chỉ sửa lỗi nội tại `D1–D11` từ [PHASE-0-AUDIT-REPORT.md](original-specs/PHASE-0-AUDIT-REPORT.md). **Không triển khai Phase 2, không tự suy diễn thông số RLCraft gốc, không đánh dấu Phase 0 `PASS`.**

---

## 1. Bảng trạng thái sửa lỗi `D1–D11`

| Mã | Trạng thái | File đã thay đổi | Nguyên nhân & Cách sửa |
|---|---|---|---|
| **D1** | **`FIXED`** | `releases/RLCraft-ResourcePack-1.0.0.zip`, `README.md` | Pack cũ chỉ có `17/23` item. Đã tạo thêm 6 texture 16×16 RGBA, 6 model và override `range_dispatch` cho `flint_shard` (`100018`), `plant_fiber` (`100019`), `flint_hatchet` (`100020`), `flint_knife` (`100021`), `unlit_torch` (`100022`), `sleeping_bag` (`100023`). **Xác minh:** `23/23` item khớp chéo, `testzip()=None`, SHA-1 mới: `b53bd04c17fe2e153563cdcc087124f9ea71fa0a`. |
| **D2** | **`FIXED`** | `src/main/resources/config.yml` | Code đọc `temperature.season.*`, `thirst.raw-water.parasites-chance`, `conditions.parasites.damage` nhưng chưa khai báo trong `config.yml`. Đã bổ sung đầy đủ với chú thích rõ **`[UNVERIFIED]`** (tạm chờ config gốc v2.9.3). |
| **D3** | **`FIXED`** | `src/main/java/dev/rlcraft/extreme/weapon/ItemsModule.java`, `src/main/resources/items.yml` | `ItemsModule.registerRecipes()` trước đó chỉ nhận `Material` vanilla. Đã thêm `resolveIngredientChoice()` hỗ trợ `RecipeChoice.ExactChoice` cho item tuỳ chỉnh và nối lại công thức `flint_hatchet` (`flint_shard` + `plant_fiber` + `STICK`) và `flint_knife` (`flint_shard` + `STICK`). |
| **D4** | **`FIXED`** | `src/main/java/dev/rlcraft/extreme/earlygame/RealisticTorchModule.java` | `unlit_torch` trước đó không có công thức thắp lại. Đã đăng ký 2 recipe shapeless (`relight_torch_coal`, `relight_torch_charcoal`: `unlit_torch` + `COAL`/`CHARCOAL` → `TORCH`) và gỡ sạch khi reload/disable. |
| **D5** | **`PARTIAL`** | `src/main/java/dev/rlcraft/extreme/survival/firstaid/FirstAidModule.java` | Đã sửa lỗi lệch thanh tim vanilla bằng cách schedule `syncVanillaHealth(player, p)` sau 1 tick trên đòn đánh không chí mạng. **Còn giữ nguyên / `PARTIAL`:** `damage-scale: 0.65`, `max-hp` 8 vùng, hitbox tay/thân, và các item `Plaster`/`Medkit` chưa có thông số gốc `firstaid.cfg` nên không tự suy diễn. |
| **D6** | **`FIXED`** | `SkillType.java`, `MobModule.java`, `EventModule.java`, `ProgressionModule.java`, `ItemFactory.java`, `config.yml`, `items.yml` | Mở rộng `SkillType` lên đủ **8 kỹ năng chuẩn Reskillable** (`ATTACK, DEFENSE, MINING, GATHERING, FARMING, BUILDING, AGILITY, MAGIC`); cập nhật toàn bộ code gọi `SkillType.ATTACK` và config `combat:` → `attack:`; cập nhật `ItemFactory.skillLabel()`. Chỉ giữ parse fallback `COMBAT → ATTACK` cho config/DB cũ. |
| **D7** | **`FIXED`** | `src/main/java/dev/rlcraft/extreme/data/migration/Migrations.java` | Sửa điều kiện `if (combatXp != null && combatXp > 0)` thành `if (combatXp != null)` để bản ghi `COMBAT:0.0` cũng được migrate sạch thành `ATTACK:0.0` (không ghi đè nếu đã có `ATTACK`). |
| **D8** | **`FIXED`** | `src/main/java/dev/rlcraft/extreme/earlygame/RealisticTorchModule.java` | Trước đó đuốc cháy chỉ lưu trong RAM. Đã lưu bền vào `plugins/RLCraft/torches.yml` (nạp lúc `onEnable`, flush mỗi 60s nếu `dirty`, lưu lại lúc `onDisable`). Đã xác minh qua **double-boot Paper 26.3**. |
| **D9** | **`FIXED`** | `src/main/java/dev/rlcraft/extreme/weapon/ItemsModule.java` | Bổ sung kiểm tra quái vật trong phạm vi `8×5×8` và kiểm tra đồng thuận người chơi khác đang thức (`SURVIVAL`/`ADVENTURE`) trước khi `sleeping_bag` bỏ qua ban đêm. |
| **D10** | **`FIXED`** | `SqliteStorageTest.java`, `YamlStorageAndPhase1Test.java` | Bổ sung kiểm tra round-trip đủ **8 `bodyParts`** cho cả **SQLite** lẫn **YAML**, kiểm tra edge case **`COMBAT:0.0 → ATTACK:0.0`**, kiểm tra 8 `SkillType` + alias cũ, và kiểm tra chu kỳ 4 mùa `Season`. |
| **D11** | **`PARTIAL`** | `ItemsModule.java`, `MobModule.java` | Đã thay `ShapelessRecipe#getIngredientList()` bằng `getChoiceList()`. Còn **3 cảnh báo compiler trên Paper `26.3.build.278-stable`**: `Entity#setPersistenceRequired` không tồn tại trên `LivingEntity` ở bản API này (nên giữ `setRemoveWhenFarAway(false)`), và `RecipeChoice.ExactChoice` bị đánh dấu deprecated-for-removal (chưa có thay thế tương đương cho custom item PDC trong `ShapedRecipe`/`ShapelessRecipe` thuần API). |
| *(Phát hiện phụ)* | **`FIXED`** | `src/main/java/dev/rlcraft/extreme/command/RLCraftCommand.java` | Smoke test `/rlcraft season` phát hiện thẻ đóng literal `</color>` (`Xuân</color>`). Đã đổi sang `<reset>` ở cả `handleSeason` và `handleLiner`. |

---

## 2. Kết quả kiểm thử & bằng chứng

| Kiểm thử | Kết quả | Bằng chứng |
|---|---|---|
| Resource Pack parity (`items.yml` ↔ zip) | **PASS (`23/23`)** | `23` model, `23` PNG RGBA 16×16, `testzip()=None`, SHA-1 `b53bd04c17fe2e153563cdcc087124f9ea71fa0a` |
| SnakeYAML validation | **PASS (`6/6`)** | `config.yml`, `items.yml`, `messages.yml`, `mobs.yml`, `plugin.yml`, `structures.yml` |
| `./gradlew clean build --no-daemon` | **PASS** (3 cảnh báo API Paper) | `BUILD SUCCESSFUL`, 0 error |
| JUnit 5 tests | **PASS (`11/11`)** | `SqliteStorageTest` ×3 (gồm `V1→V3`, `COMBAT:150.0` & `COMBAT:0.0`, 8 `bodyParts`), `YamlStorageAndPhase1Test` ×3 (8 `bodyParts`, 8 `SkillType`, `Season`), `BodyHealthMathTest` ×4, `LevelCurveTest` ×1 |
| Paper 26.3 Boot 1 (server sạch, port `25575`) | **PASS** | Chạy migration `v1 → v2 → v3`, tải `23` item, đăng ký `7` recipe, nạp `1` đuốc từ `torches.yml`, bật đủ `13/13` module (`784 ms`), 0 error |
| Paper 26.3 Boot 2 (sau restart) | **PASS** | Nạp lại đúng `1` đuốc từ `torches.yml` (`00000000-0000-0000-0000-000000000001,12,64,-34=1798849989516`), bật đủ `13/13` module (`1329 ms`), 0 error |
| In-game Client Test (MC 26.3) | **NOT RUN** | Môi trường không có client Minecraft đồ hoạ để kiểm thử thực tế |

---

## 3. Lỗi/Giới hạn còn tồn tại & Thông số vẫn cần dữ liệu gốc

1. **Chưa bắt đầu Phase 2** và **Phase 0 vẫn giữ trạng thái `BLOCKED`** cho đến khi có gói dữ liệu gốc `RLCraft 1.12.2 - Release v2.9.3.zip` (`manifest.json`, `config/`, `scripts/`).
2. **Các thông số vẫn cần đối chiếu file gốc:** `firstaid.cfg` (`max-hp`, `damage-scale`, damage distribution, Plaster/Medkit), `simpledifficulty/` (nhiệt độ biome, tụt khát, xác suất `PARASITES`), `sereneseasons/` (độ dài mùa), `reskillable.cfg` (chi phí XP, skill requirements, passive traits), và các script CraftTweaker.
3. **3 cảnh báo deprecated API (D11):** theo dõi khi Paper 26.x ra bản API mới hơn (đặc biệt `RecipeChoice.ExactChoice`).
4. **Hợp đồng kiểm thử còn thiếu:** chưa kiểm thử trực tiếp trên client Minecraft 26.3 (cảm giác cầm đồ/texture 6 item mới, thao tác craft `flint_hatchet` / `unlit_torch` + than, đồng bộ tim sau khi trúng đòn First Aid).
