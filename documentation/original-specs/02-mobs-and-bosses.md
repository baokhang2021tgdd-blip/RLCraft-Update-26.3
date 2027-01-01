# 02 — Mobs, Spawn Conditions, Behaviors, Drop Tables & Bosses

> **Nguồn:** RLCraft Wiki (`rlcraft.fandom.com/wiki/Rahovart`, `Asmodeus`, `Amalgalich`, `Mob_Events`, `RLCraft_2.9`), MCMod `modpack/16.html`.
> **Nguyên tắc:** Không tự bịa HP/damage/drop rate khi chưa đọc `config/lycanitesmobs/`, `config/iceandfire/`, `config/incontrol/` từ gói `v2.9.3`.

## 1. Boss tối thượng (Lycanites Mobs)
| Boss | Chiều không gian triệu hồi | Thứ tự tiến trình | Cơ chế đặc trưng đã xác minh | HP / Damage / Damage Cap | Drop table chính xác |
|---|---|---|---|---|---|
| **Rahovart** | Nether | Boss Lycanite đầu tiên (sau/trước Ender Dragon) | Triệu hồi qua Altar; có **damage cap**; nhiều giai đoạn | `UNVERIFIED` (cần `config/lycanitesmobs/`) | `UNVERIFIED` |
| **Asmodeus** | The End | Sau Rahovart & Ender Dragon | Triệu hồi qua Altar; có **damage cap**; nhiều giai đoạn | `UNVERIFIED` | `UNVERIFIED` |
| **Amalgalich** | The Lost Cities | Boss khó nhất modpack | Triệu hồi qua Altar; có **damage cap**; nhiều giai đoạn | `UNVERIFIED` | `UNVERIFIED` |

## 2. Sinh vật Lycanites Mobs cốt lõi (danh mục ưu tiên)
| Mob | Hành vi/Trigger đặc trưng đã xác minh | HP / Damage / Speed / Drop |
|---|---|---|
| **Geonach / Vapula** | Bật ra tấn công khi người chơi đào quặng | `UNVERIFIED` |
| **Aegis** | Nhận sát thương gấp đôi khi ở chế độ tấn công (`RLCraft 2.9` wiki) | `UNVERIFIED` |
| **Jengu** | Tốc độ ×2 trong nước, ×1.5 khi trời mưa (`RLCraft 2.9` wiki) | `UNVERIFIED` |
| **Roc** | Thú cưỡi bay tame bằng Avian Treat; xuất hiện ban đêm ở Plains (Reddit/Wiki) | `UNVERIFIED` |
| **Grue / Darkling / Reaper / Banshee / Spriggan / Cinder / Djinn / Chupacabra** | Thuộc hệ sinh thái Lycanites (rơi Equipment Parts dùng cho Equipment Forge) | `UNVERIFIED` |

## 3. Ice and Fire: Dragons (`v1.7.1`)
| Sinh vật | Đặc điểm đã xác minh | HP / Damage / Drop chính xác |
|---|---|---|
| **Fire Dragon / Ice Dragon (Stage 1–5)** | Rồng bay, phá block, hang ngầm; rơi xương/vảy rồng làm Dragonbone/Dragonscale | `UNVERIFIED` (cần `config/iceandfire.cfg`) |
| **Sea Serpent, Hippogryph, Amphithere, Cyclops, Gorgon, Siren, Pixie, Myrmex** | Sinh vật thần thoại Ice & Fire `1.7.1` | `UNVERIFIED` |

## 4. Infernal / Champions / Blight Mobs
- **Champions (`1.0.11.10`)** & **Scaling Health (Blight mobs):** Gắn modifier/affix động lên mob thường. Tỷ lệ spawn, danh sách affix và multiplier: `UNVERIFIED` (cần `config/champions.cfg` & `config/scalinghealth/`).

## 5. Lycanites Mob Events
- Đã xác minh tồn tại từ RLCraft Wiki (`Mob_Events`) và bản patch `v2.9.x`, bao gồm các sự kiện mob riêng biệt (không phải event tự đặt tên).
- Danh sách đầy đủ event ID, weight, cooldown, điều kiện kích hoạt và pool mob chính xác: `UNVERIFIED` (cần `config/lycanitesmobs/mobevents/`).
