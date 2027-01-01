# 09 — Dungeons, Structures & Loot Tables

> **Nguồn:** CurseForge RLCraft `4612979`, MCMod `modpack/16.html`, Reddit RLCraft.

## 1. Các mod sinh cấu trúc đã xác minh
- **AtomicStryker's Battle Towers** — tháp nhiều tầng + Battle Tower Golem + nổ đỉnh tháp.
- **Doomlike Dungeons (`1.14.0`)** — phòng ngầm lớn nhiều spawner.
- **Roguelike Dungeons** — hầm nhiều tầng, càng sâu càng khó và loot càng tốt.
- **Recurrent Complex (`1.4.8.5`)** — hàng trăm cấu trúc bề mặt/biển ngẫu nhiên.
- **Ruins** — cấu trúc theo biome.
- **Nether Cities & Mega End Cities** — xác minh từ changelog `v2.9.x` (`mcmod.cn`).
- **Defiled Lands (`1.4.3`)** & **The Lost Cities** — biome/chiều không gian endgame.

## 2. Dữ liệu cần trích xuất từ `v2.9.3`
- Danh sách cấu trúc `.rcst`/`.tml`, khoảng cách sinh, biome whitelist/blacklist: **`UNVERIFIED`**.
- Toàn bộ loot tables (`LootTweaker 0.3.1`, `config/roguelike_dungeons/`, `config/dldungeonsjbg/`, `config/battletowers.cfg`): **`UNVERIFIED`**.
- **Lưu ý triển khai:** Không tự sinh cấu trúc ngẫu nhiên sai với gốc; cần bảng cấu hình và `.nbt`/schematic chuẩn.
