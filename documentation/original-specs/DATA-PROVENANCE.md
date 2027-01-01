# Data Provenance — `RLCraft-Update-26.3` (`documentation/original-specs/`)

Mọi thông số đánh dấu `VERIFIED` trong Phase 0 đều truy xuất được trực tiếp về archive gốc sau:

| Thuộc tính | Giá trị |
|---|---|
| Tên file gốc | `RLCraft 1.12.2 - Release v2.9.3.zip` |
| Nguồn chính thức | CurseForge Project ID `285109`, File ID `4612979` |
| URL redirect chính thức | `https://www.curseforge.com/api/v1/mods/285109/files/4612979/download` → `https://mediafilez.forgecdn.net/files/4612/979/RLCraft%201.12.2%20-%20Release%20v2.9.3.zip` |
| Thời điểm tải về VM | `2027-01-01T23:48:09Z` |
| Dung lượng | `51,324,367 bytes` (`49 MB`) |
| SHA-256 | `5caa25d31f47f4ac69846e4faa741811baa9239804747769f6d54f7b1bbf1291` |
| ZIP integrity | `unzip -t` → `No errors detected in compressed data` |
| Last-Modified (S3) | `Tue, 27 Jun 2023 23:32:09 GMT` |
| Vị trí lưu cục bộ | `documentation/original-specs/source-archive/RLCraft 1.12.2 - Release v2.9.3.zip` *(gitignored do dung lượng 49 MB & chính sách phân phối lại CurseForge)* |

## Ánh xạ nguồn → tài liệu
| Tài liệu trong `documentation/original-specs/` | Nguồn trong archive gốc | Trạng thái |
|---|---|---|
| `manifest-verified.md` | `manifest.json` (`187` entry), `modlist.html` (`188` link) | `VERIFIED` (chưa resolve chuỗi semver từng mod jar qua API) |
| `original-config-index.md` | `overrides/config/*` (25 file/thư mục mục tiêu) | `VERIFIED` (các mục trích xuất cốt lõi) |
| `original-recipe-index.md` | `overrides/scripts/*.zs` | `VERIFIED` (index & thống kê; chi tiết từng dòng script đọc khi làm phase liên quan) |
| `07-first-aid-spec.md` | `overrides/config/firstaid.cfg` | `VERIFIED` (số liệu đã trích xuất vào `original-config-index.md`) |
| `08-temperature-thirst-seasons.md` | `overrides/config/simpledifficulty.cfg`, `sereneseasons/seasons.cfg`, `wabbity_armorunder.cfg` | `PARTIALLY VERIFIED` (đã trích xuất mùa & armorunder; chưa trích xuất toàn bộ bảng biome) |
| `05-crafting-recipes.md` | `overrides/config/notreepunching.cfg`, `realistictorches.cfg`, `comforts.cfg`, `overrides/scripts/*.zs` | `PARTIALLY VERIFIED` |
| `02-mobs-and-bosses.md` | `overrides/config/lycanitesmobs/` (506 files), `ice_and_fire.cfg`, `champions.cfg`, `scalinghealth/` | `PARTIALLY VERIFIED` (file đã có trên đĩa, chưa parse hết 506 JSON) |
| `03-weapons-and-traits.md` | `overrides/config/spartanweaponry.cfg`, `spartanfire.cfg`, `spartanshields.cfg` | `PARTIALLY VERIFIED` (file đã có trên đĩa, chưa parse từng tier) |
| `04-armor-and-requirements.md` | `overrides/config/qualitytools/` (16 files), `setbonus/` (1 file), `reskillable.cfg` | `PARTIALLY VERIFIED` |
| `06-reskillable-and-traits.md` | `overrides/config/reskillable.cfg`, `compatskills.cfg`, `levelup2/` (27 files) | `PARTIALLY VERIFIED` |
| `09-dungeons-and-loot.md` | `overrides/structures/`, `overrides/scripts/LootTweaker_*.zs` | `PARTIALLY VERIFIED` |
| `10-enchantments-and-potions.md` | `overrides/config/somanyenchantments.cfg`, `potioncore.cfg`, `disenchanter.cfg` | `PARTIALLY VERIFIED` |
