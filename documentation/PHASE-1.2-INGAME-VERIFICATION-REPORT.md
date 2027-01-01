# Phase 1.2 — In-Game Verification Report (`RLCraft-Update-26.3`)

- **Ngày thực hiện:** `2027-01-01`
- **Commit / Tag:** `19cfaa1` (`v1.1.1-phase1-repair`)
- **Phase 0:** `BLOCKED` (chưa có dữ liệu gốc `RLCraft 1.12.2 - Release v2.9.3.zip`)
- **Phase 2:** `NOT STARTED`
- **Quy tắc trung thực:** Không giả lập kết quả test, không đánh dấu `PASS` cho bất kỳ bài kiểm thử nào đòi hỏi Minecraft client đồ họa chưa thực sự chạy.

---

## A. Environment

| Thành phần | Giá trị thực tế |
|---|---|
| Minecraft client | **Không có trong môi trường VM Linux headless** (không thể mở client đồ hoạ) |
| Paper version | `Paper 26.3-278-ver/26.3@3ea487e` (Minecraft `26.3`, built `2026-12-23T17:38:36Z`) |
| Java version | `OpenJDK 25.0.5.1+2-1-24.04.1-Ubuntu` (64-bit Server VM) |
| Plugin version | `RLCraft 1.0.0` (JAR SHA-1: `ec73d12e5f2828c997fd708d82c37c167d8f68c9`) |
| Resource Pack | `RLCraft-ResourcePack-1.0.0.zip` (format `97.1`, `23` item, `78` entries, SHA-1: `b53bd04c17fe2e153563cdcc087124f9ea71fa0a`) |
| Danh sách plugin đang chạy | Chỉ `RLCraft (1.0.0)` |
| Môi trường test | Server bản sao độc lập `/tmp/rlcraft-verify-server` (port `25576`, `online-mode=false`), không chạm production |

---

## B. Test Matrix

| ID | Test | Status | Evidence |
|---|---|---|---|
| **T01** | Resource Pack loading | **`NOT TESTED`** *(static `PASS`)* | **Static PASS:** `items.yml` có `23` item, `23` CMD duy nhất (`100001..100023`), `23` model JSON, `21` override `assets/minecraft/items/*.json`, `missing_tex=[]`, `missing_models=[]`, `missing_font=[]`, `testzip()=None`, `pack_format=97`, `min_format=[97,0]`, `max_format=[97,1]`. **Client loading/rendering:** `NOT TESTED` (không có MC client). |
| **T02** | Flint progression | **`NOT TESTED`** | Đã xác nhận `Đã tải 23 vật phẩm tuỳ chỉnh` và `Đã đăng ký 7 công thức chế tạo tuỳ chỉnh` trên Paper 26.3. Thao tác đập đá lửa, rơi fiber, craft `flint_hatchet`/`flint_knife` và kiểm tra vanilla `FLINT` không kích hoạt recipe custom chưa test in-game. |
| **T03** | Torch recipes | **`NOT TESTED`** | Đã xác nhận console `relightRecipes=2` (`relight_torch_coal`, `relight_torch_charcoal`). Chưa test craft thực tế trong bàn chế tạo bằng client. |
| **T04** | Torch persistence | **`PASS`** *(server persistence)* / **`NOT TESTED`** *(block burn-out in-game)* | **Server restart PASS:** Seed 3 đuốc ở 2 world UUID khác nhau trong `torches.yml` → Boot A1 nạp `3` đuốc (`trackedTorches=3`) → shutdown sạch → Boot A2 nạp lại đúng `3` đuốc nguyên vẹn. Thực tế đặt đuốc, cháy hết, rơi `unlit_torch` trong game: `NOT TESTED`. |
| **T05** | First Aid | **`NOT TESTED`** *(unit `PASS`)* | `BodyHealthMathTest` (`4/4 PASSED`) và module `firstaid✔` bật sạch. Kiểm thử trúng đòn đa nguồn, ActionBar/HUD, `syncVanillaHealth`, chữa bằng GUI `/rlc body`, chết/hồi sinh, reconnect trong game: `NOT TESTED`. |
| **T06** | Temperature | **`NOT TESTED`** | Module `temperature✔` bật sạch. Chưa test 5 biome (Plains, Desert, Snow, Taiga, Underground), status effects, armor liner, reconnect in-game. |
| **T07** | Thirst | **`NOT TESTED`** | Module `thirst✔` bật sạch. Chưa test uống nước thô, Parasites, lọc nước lửa trại trong game. |
| **T08** | Seasons | **`PASS`** *(command + unit)* / **`NOT TESTED`** *(in-game cycle)* | Chạy `/rlcraft season` trực tiếp trên Paper 26.3 (Boot A1 & A2): `Mùa hiện tại: Xuân \| Ngày 1/24 \| Ảnh hưởng nhiệt: +0.0°` (đã hết lỗi `</color>`). `YamlStorageAndPhase1Test#seasonCyclesDeterministically` PASSED. |
| **T09** | Sleeping Bag | **`NOT TESTED`** | Không thể test 6 kịch bản (solo, quái gần, player khác thức, nhiều player dùng cùng lúc, mất item, logout) khi không có MC client. |
| **T10** | 8 Skills | **`NOT TESTED`** *(unit + migration `PASS`)* | `SkillType` 8 kỹ năng + alias `COMBAT→ATTACK` PASSED unit test; SQLite migration `V1→V3` (`COMBAT:150.0` & `COMBAT:0.0`) PASSED. Chưa test kiếm XP, lên cấp, khóa đồ và GUI trong game. |
| **T11** | SQLite persistence | **`PASS`** *(schema + unit)* / **`NOT TESTED`** *(player reconnect)* | Boot A1 tạo `data.db` `schema v3` đủ 6 bảng: `rlc_dungeons`, `rlc_event_state`, `rlc_player_perks`, `rlc_player_traits`, `rlc_players`, `rlc_schema_version`. JUnit `SqliteStorageTest` (`3/3 PASSED`, gồm round-trip 8 `bodyParts` và migration `V1→V3`). |
| **T12** | YAML fallback | **`PASS`** *(server boot)* | Run B với `storage.type: yaml`: `RLCraft 1.0.0 đã bật (692 ms). Lưu trữ: YAML. Module: 13/13 ✔`, 0 error. Round-trip 8 `bodyParts` YAML PASSED unit test. |
| **T13** | Multiplayer isolation | **`BLOCKED`** | Không có ≥2 tài khoản Minecraft client để kết nối đồng thời. |
| **T14** | Restart stability | **`PASS`** | **Run A1** (`970 ms`, reload `571 ms`), **Run A2** (`1056 ms`, 3/3 đuốc giữ nguyên), **Run B** (`692 ms`), **Run C** (config YAML lỗi → plugin báo lỗi rõ và tự tắt sạch, Paper không crash). Không có stack trace hay lỗi bất thường nào. |

### Tóm tắt trạng thái 14 bài test
- `PASS` (phạm vi server/unit thực thi được): **4** (`T04` server persistence, `T08` command/unit, `T11` SQLite schema/unit, `T12` YAML fallback, `T14` restart stability → chính xác là **5 mục đạt phần server**, trong đó chỉ **`T12` & `T14`** đạt trọn vẹn ở mức server; `T04`, `T08`, `T11` còn phần in-game `NOT TESTED`).
- `NOT TESTED` (cần MC client): **11** (phần client của `T01–T11`).
- `BLOCKED` (cần ≥2 MC client): **1** (`T13`).
- `FAIL`: **0** (không tái hiện được lỗi chạy trên server; có 2 rủi ro/ghi chú từ code review bên dưới).

---

## C. Defect List (Phát hiện trong lúc kiểm tra Phase 1.2 — chưa sửa code)

| ID | Severity | Environment | Steps to reproduce / Source | Expected | Actual | Suggested fix |
|---|---|---|---|---|---|---|
| **V12-01** | **Medium** | Paper 26.3 (`compileJava`) | `RealisticTorchModule.java:116`, `ItemsModule.java:159` | Không dùng API bị đánh dấu removal | `RecipeChoice.ExactChoice` bị đánh dấu `deprecated and marked for removal` trong Paper 26.3.build.278-stable | Theo dõi API thay thế chính thức của Paper ở các bản 26.x tiếp theo (hiện tại vẫn chạy ổn ở build 278) |
| **V12-02** | **Low** | Paper 26.3 (`compileJava`) | `MobModule.java:228` | Không dùng API deprecated | `LivingEntity#setRemoveWhenFarAway(boolean)` deprecated; `setPersistenceRequired` chưa có trên `LivingEntity` ở build 278 | Giữ nguyên cho đến khi cập nhật Paper API build mới hơn |
| **V12-03** | **Low** | Client (cần kiểm chứng in-game) | `ItemsModule.java:286` (Sleeping Bag multiplayer) | Nhóm người chơi biết ai đang dùng túi ngủ | Khi có người khác đang thức, server chỉ gửi tin nhắn riêng cho người bấm `sleeping_bag` và chưa có cơ chế gom đếm số người đang dùng túi ngủ cùng lúc | Bổ sung `Set<UUID> restingInBag` + thông báo nhẹ khi test multiplayer thực tế (chờ sau khi có test 2 client) |

*(Không ghi nhận stack trace, memory leak, hoặc task treo nào trong cả 4 lượt chạy Paper 26.3 Run A1/A2/B/C.)*

---

## D. Final Verdict: **`BLOCKED`**

> [!CAUTION]
> **Kết luận: `BLOCKED`** vì môi trường hiện tại là Linux VM headless, **không có Minecraft Java 26.3 client** (và không có ≥2 tài khoản để chạy multiplayer test `T13`). Theo quy tắc bắt buộc của Phase 1.2, không thể đánh dấu `PASS` hoặc `PASS WITH LIMITATIONS` khi chưa kiểm thử hiển thị Resource Pack, thao tác craft, First Aid, biome/mùa/khát, Sleeping Bag và cô lập multiplayer **trực tiếp trong game**.
>
> - **Phase 0:** vẫn **`BLOCKED`** (chưa có dữ liệu gốc `RLCraft v2.9.3`).
> - **Phase 2:** **`NOT STARTED`** (không tự ý chuyển phase).

### Hướng dẫn để bạn hoàn tất phần In-Game còn lại trên máy thật
1. Cài `RLCraft-1.0.0.jar` (`SHA-1: ec73d12e5f2828c997fd708d82c37c167d8f68c9`) lên Paper `26.3` (Java `25`).
2. Nạp `RLCraft-ResourcePack-1.0.0.zip` (`SHA-1: b53bd04c17fe2e153563cdcc087124f9ea71fa0a`) trên client MC `26.3`.
3. Chạy checklist `T01`, `T02`, `T03`, `T05–T07`, `T09`, `T10`, `T13` (với 2 tài khoản nếu có) và gửi lại ảnh/log bất kỳ lỗi nào gặp phải để cập nhật thành `PASS` / `FAIL`.
