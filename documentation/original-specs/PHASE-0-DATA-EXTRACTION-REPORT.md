# Phase 0 — Original Data Extraction Report (`RLCraft v2.9.3`)

- **Ngày thực hiện:** `2027-01-01`
- **Commit code hiện tại:** `fdad7d1` (code Phase 1 repair: `19cfaa1`, tag `v1.1.1-phase1-repair`)
- **Không sửa code gameplay / không tự ý đổi thông số Phase 1 / không bắt đầu Phase 2.**

---

## 1. Archive Acquisition Status: **THÀNH CÔNG (nguồn chính thức CurseForge)**
- Tải trực tiếp qua endpoint chính thức: `https://www.curseforge.com/api/v1/mods/285109/files/4612979/download` (`HTTP 307 → 302 → 200 OK`, không vượt bất kỳ cơ chế bảo vệ nào).
- File: `RLCraft 1.12.2 - Release v2.9.3.zip` (`51,324,367 bytes`).
- Kiểm tra toàn vẹn (`unzip -t`): **`No errors detected in compressed data`**.

## 2. SHA-256
```
5caa25d31f47f4ac69846e4faa741811baa9239804747769f6d54f7b1bbf1291  RLCraft 1.12.2 - Release v2.9.3.zip
```
Lưu tại: `documentation/original-specs/source-archive/RLCraft 1.12.2 - Release v2.9.3.zip` (thêm vào `.gitignore` để tránh đẩy file modpack 49 MB lên git; nguồn & checksum ghi rõ tại [DATA-PROVENANCE.md](DATA-PROVENANCE.md)).

## 3. Manifest Verification
- `manifest.json`: **`VERIFIED`** — `name=RLCraft`, `version=2.9.3`, `author=Shivaxi`, `minecraft=1.12.2`, `modLoader=forge-14.23.5.2860`.
- Tổng cộng **`187` mod file entries** (`projectID` + `fileID`).
- `modlist.html`: **`188` link** (`178` mod + `10` texture pack).
- Chi tiết đầy đủ: [manifest-verified.md](manifest-verified.md).

## 4. Mod Version Verification
- `manifest.json` chỉ chứa `(projectID, fileID)`, **không chứa chuỗi semantic version** của từng mod JAR.
- Vì vậy, chuỗi version chính xác của cả `187` mod chưa được resolve tự động qua CurseForge API (tránh ghép lệch hoặc suy diễn).

## 5. Configuration Extraction Coverage
- **25/25** file/thư mục mục tiêu đã kiểm tra trực tiếp trong archive gốc (lưu ý 3 tên file khác giả định ban đầu: `wabbity_armorunder.cfg`, `ice_and_fire.cfg`, `somanyenchantments.cfg`).
- Chi tiết dung lượng, SHA-256 từng file và thông số cốt lõi đã đọc verbatim: [original-config-index.md](original-config-index.md).

## 6. Recipe Extraction Coverage
- Đã kiểm kê toàn bộ `overrides/scripts/` (`Shiv.zs`, `Shiv2.zs`, `why.zs`, `LootTweaker_*.zs` và 2 file backup không hoạt động).
- Chi tiết: [original-recipe-index.md](original-recipe-index.md).

## 7. Các thông số vẫn chưa parse chi tiết / còn `UNVERIFIED`
- Chuỗi semantic version của từng `fileID` trong `187` entry của `manifest.json`.
- Chi tiết từng con số bên trong `lycanitesmobs/` (506 file JSON), `spartanweaponry.cfg`, `ice_and_fire.cfg`, `champions.cfg`, `scalinghealth/`, `reskillable.cfg`, `levelup2/` (27 file), `qualitytools/` (16 file), `somanyenchantments.cfg`, `potioncore.cfg`, và toàn bộ bảng nhiệt độ biome trong `simpledifficulty/`.

## 8. Sai lệch mới phát hiện khi đối chiếu Phase 1 với **file gốc `RLCraft v2.9.3`** *(CHƯA sửa code)*

| Hệ thống | Giá trị gốc **`VERIFIED`** (`v2.9.3`) | Giá trị Phase 1 hiện tại | Mức độ lệch |
|---|---|---|---|
| **First Aid `maxHealth`** (`firstaid.cfg`) | **Tất cả 8 vùng = `6`** (`Head=6, Body=6, Arms=6, Legs=6, Feet=6`) | `Body=6`, **7 vùng còn lại = `4`** (`BodyPart.java`, `config.yml`) | **Cao** |
| **First Aid `head.nausea`** (`firstaid.cfg`) | **`false`** (đầu chỉ `blindness=true`) | Bật `nausea` khi `headRatio < 0.35` (`FirstAidModule.java`) | **Trung bình** |
| **First Aid `sleepHealPercentage`** (`firstaid.cfg`) | **`0.50`** (50% max HP) | Hồi cố định `+1.0` HP (`ItemsModule.java` `SLEEPING_BAG`) | **Trung bình** |
| **First Aid debuff thresholds** (`firstaid.cfg`) | `arms <=0.21` str 1 / `<=0.01` str 2; `legs/feet <=0.41` str 1 / `<=0.21` str 2 / `<=0.01` str 4 | `armRatio < 0.30` str 0/1; `legRatio < 0.30` str 0/1 | **Cao** |
| **Realistic Torches `burnoutTime`** (`realistictorches.cfg`) | **`576000` ticks = `28,800s` (8 giờ)** | `3600s` (1 giờ) trong `config.yml` | **Cao** |
| **No Tree Punching `flintKnappingChance`** (`notreepunching.cfg`) | **`0.6`** (60%), success `1.0` | `0.35` (35%) trong `config.yml` | **Trung bình** |
| **No Tree Punching `tallGrassDropPlantFiberChance`** (`notreepunching.cfg`) | **`0.5`** (50%) **chỉ khi dùng dao/knife** | `0.45` (45%), rơi bất kể công cụ | **Trung bình** |
| **No Tree Punching `leavesStickDropChance`** (`notreepunching.cfg`) | **`0.3`** (30%) | Chưa triển khai | **Trung bình** |
| **Serene Seasons `Sub Season Duration`** (`seasons.cfg`) | **`7` ngày/sub-season = `21` ngày/mùa** | `24` ngày/mùa trong `config.yml` | **Thấp–TB** |
| **SimpleDifficulty Season Offsets** (`simpledifficulty.cfg`) | `MidSpring=0, MidSummer=5, MidAutumn=0, MidWinter=-14` | `0, +12, -2, -16` trong `Season.java` | **Cao** |

## 9. Dữ liệu cần bổ sung thêm (nếu muốn đạt trích xuất 100%)
- **Không còn bị chặn thiếu archive nữa!** Toàn bộ file gốc `RLCraft 1.12.2 - Release v2.9.3.zip` đã có trên VM để parse từng bước theo từng phase (`Phase 1 calibration` → `Phase 2 Reskillable/LevelUp2` → `Phase 3 Spartan/Quality/SetBonus` → ...).
- Bước tiếp theo đề xuất (chờ bạn phê duyệt): **Phase 1.3 — Calibration theo config gốc `v2.9.3`** (sửa 10 sai lệch bảng mục 8 cho khớp verbatim với `firstaid.cfg`, `realistictorches.cfg`, `notreepunching.cfg`, `sereneseasons/seasons.cfg`, `simpledifficulty.cfg`), **rồi mới mở Phase 2**.

---

## Kết luận: **`DATA EXTRACTION PARTIAL`**
*(Đã tải và xác minh toàn vẹn archive gốc `RLCraft 1.12.2 - Release v2.9.3.zip`, `manifest.json`, toàn bộ 25 config mục tiêu và `overrides/scripts/`, trích xuất verbatim các thông số Phase 1; nhưng chưa resolve semver của toàn bộ 187 mod và chưa parse sâu 506 JSON Lycanites / toàn bộ config Phase 2–8. Phase 0 **chưa tự chuyển sang `PASS`**, Phase 2 **chưa bắt đầu**.)*
