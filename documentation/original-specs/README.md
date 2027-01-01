# Phase 0 — Original Data Extraction (`RLCraft v2.9.3` — MC `1.12.2`)

> **Baseline chính thức:** `RLCraft 1.12.2 - Release v2.9.3.zip` (Shivaxi, CurseForge file ID `4612979`, Forge `14.23.5.2860`).
> **Nguyên tắc bắt buộc:** Không tự suy diễn thông số khi chưa có dữ liệu gốc. Mọi mục chưa trích xuất trực tiếp từ file `.cfg`/`.json` gốc đều được đánh dấu rõ **`UNVERIFIED`**.

## Trạng thái dữ liệu nguồn
- **Nguồn đã xác minh trực tuyến:**
  - CurseForge RLCraft Release `v2.9.3` (`https://www.curseforge.com/minecraft/modpacks/rlcraft/files/4612979`)
  - MCMod Encyclopedia RLCraft `v2.9.3` (`https://www.mcmod.cn/modpack/16.html`)
  - RLCraft Wiki (`https://rlcraft.fandom.com/wiki/...`)
- **Dữ liệu chưa có trên VM:** File nén gốc `RLCraft 1.12.2 - Release v2.9.3.zip` (đặc biệt `manifest.json`, thư mục `config/`, `scripts/` CraftTweaker, `structures/`).
- **Cách hoàn tất 100% số liệu `UNVERIFIED`:** Tải lên/cung cấp thư mục `config/` + `manifest.json` từ bản RLCraft `v2.9.3` (không cần file `.jar` của các mod). Sau đó có thể đối chiếu tự động từng con số mà không phải đoán.

## Danh mục tài liệu
1. [01-mods-and-versions.md](01-mods-and-versions.md) — Danh sách mod & phiên bản
2. [02-mobs-and-bosses.md](02-mobs-and-bosses.md) — Mob stats, spawn, behavior, drop tables & 3 boss cuối
3. [03-weapons-and-traits.md](03-weapons-and-traits.md) — Spartan Weaponry, Shields, Better Survival & weapon traits
4. [04-armor-and-requirements.md](04-armor-and-requirements.md) — Giáp, Baubles, Set Bonus & yêu cầu trang bị
5. [05-crafting-recipes.md](05-crafting-recipes.md) — Crafting recipes (No Tree Punching, lọc nước, vũ khí, y tế)
6. [06-reskillable-and-traits.md](06-reskillable-and-traits.md) — Reskillable 8 kỹ năng, requirements & passive traits + Level Up! Reloaded
7. [07-first-aid-spec.md](07-first-aid-spec.md) — First Aid 8 vùng cơ thể, damage distribution & healing
8. [08-temperature-thirst-seasons.md](08-temperature-thirst-seasons.md) — SimpleDifficulty, Serene Seasons & Armor Underwear
9. [09-dungeons-and-loot.md](09-dungeons-and-loot.md) — Battle Towers, Doomlike/Roguelike, Recurrent Complex & loot
10. [10-enchantments-and-potions.md](10-enchantments-and-potions.md) — So Many Enchantments, Disenchanter, Potion Core & Rustic
11. [feature-parity-matrix.md](feature-parity-matrix.md) — Bảng đối chiếu Feature Parity Matrix cập nhật xuyên suốt dự án

## Lưu ý tiến độ code
- **Phase 1 đã được triển khai và push trước khi có yêu cầu tách riêng Phase 0** (commit `af55887`, tag `v1.1.0-phase1`).
- Không có thay đổi code gameplay mới nào được thực hiện sau đó cho đến khi bạn xác nhận **Phase 0**. Các thông số mặc định tạm trong code Phase 1 sẽ được **đối chiếu và hiệu chỉnh lại** khi có dữ liệu `config/` gốc từ `RLCraft v2.9.3`.
