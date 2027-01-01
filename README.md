# RLCraft – Extreme Survival (Paper 26.3)

Plugin sinh tồn khắc nghiệt & RPG độc lập cho **Paper 26.3** (không cần Forge/Fabric, không dùng NMS, không shade thư viện ngoài vào JAR).

## Yêu cầu hệ thống

- **Server:** Paper 26.3 (đã kiểm thử với build 278 STABLE)
- **Java:** **Java 25 trở lên** (bắt buộc với Minecraft/Paper 26.x)
- **Database:** SQLite (`plugins/RLCraft/data.db`) — driver `sqlite-jdbc 3.49.1.0` có sẵn trong Paper 26.3. Nếu SQLite gặp lỗi, plugin tự động chuyển sang YAML dự phòng (`storage.fallback-to-yaml: true`) mà không làm crash server.

## Cài đặt

1. Copy file `build/libs/RLCraft-1.0.0.jar` vào thư mục `plugins/` của server Paper 26.3.
2. Khởi động server lần đầu để plugin tự tạo:
   - `config.yml`
   - `messages.yml` (tiếng Việt Unicode, MiniMessage)
   - `mobs.yml`
   - `items.yml`
   - `structures.yml`
   - `data.db` (tự tạo schema v2)
   - thư mục `structures/` (để admin đặt file `.nbt` dungeon)
3. **Reload an toàn:** Dùng `/rlcraft reload`. Plugin không bao giờ ghi đè file cấu hình của admin; nếu có lỗi cú pháp YAML, reload sẽ bị huỷ và giữ nguyên cấu hình cũ.

## Bật/tắt từng module

Trong `config.yml`:

```yaml
modules:
  temperature: true
  thirst: true
  conditions: true
  sleep: true
  progression: true
  mobs: true
  events: true
  dungeons: true
  items: true
  ui: true
```

Mỗi module hoạt động độc lập. Khi tắt một module, các module khác tự động bỏ qua dịch vụ của nó thông qua `ServiceRegistry`.

## Dungeon (`.nbt`)

Plugin **không** tự ý phá địa hình hay xây block ngẫu nhiên. Chỉ sử dụng các file structure `.nbt` vanilla do admin đặt vào `plugins/RLCraft/structures/` và khai báo trong `structures.yml` (hỗ trợ giới hạn `max-total`, `max-per-world`, `min-distance-from-spawn`, `min-distance-between`, biome, độ sâu `min-y`/`max-y`, loot chest, bẫy dẫm, mini-boss và final-boss).

## Lệnh & Quyền

| Lệnh | Mô tả | Quyền |
|---|---|---|
| `/rlcraft` | Xem danh sách lệnh | `rlcraft.player` |
| `/rlcraft profile [người chơi]` | Mở GUI hồ sơ & 5 kỹ năng RPG | `rlcraft.player` |
| `/rlcraft stats [người chơi]` | Xem nhanh nhiệt độ, khát nước, mệt mỏi | `rlcraft.player` |
| `/rlcraft reload` | Tải lại cấu hình an toàn | `rlcraft.reload` |
| `/rlcraft give <player> <item> [số lượng]` | Trao vật phẩm tuỳ chỉnh | `rlcraft.give` |
| `/rlcraft spawn <mob> [player \| world x y z]` | Triệu hồi quái vật / boss | `rlcraft.spawn` |
| `/rlcraft event <list\|start\|stop> [id] [world]` | Quản lý sự kiện ngẫu nhiên | `rlcraft.event` |
| `/rlcraft dungeon <list\|place\|remove\|info>` | Quản lý dungeon `.nbt` | `rlcraft.admin` |
| `/rlcraft debug [module\|player <tên>]` | Chế độ gỡ lỗi từng hệ thống | `rlcraft.debug` |

- `rlcraft.admin` (mặc định `op`) bao gồm toàn bộ quyền con.
- `rlcraft.player` mặc định `true`.

## Build từ source

```bash
JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew build
```

File JAR xuất ra tại: `build/libs/RLCraft-1.0.0.jar`.

## Tương thích plugin khác

- **Scoreboard:** tắt mặc định (`ui.scoreboard.enabled: false`). Khi bật sẽ dùng scoreboard riêng và tôn trọng plugin scoreboard khác (`respect-other-scoreboards: true`).
- **Mob & Bảo vệ vùng:** lắng nghe `CreatureSpawnEvent` ở mức `HIGH` (`ignoreCancelled = true`), đồng thời phát sự kiện `CustomMobSpawnEvent`, `WorldEventStartEvent`, `DungeonPlaceEvent` (đều `Cancellable`).
- **Quản lý thế giới:** hỗ trợ `worlds.mode: blacklist/whitelist` trong `config.yml`.
