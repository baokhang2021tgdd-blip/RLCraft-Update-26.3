# 07 — First Aid (`v1.6.22`) — Damage Distribution & Healing

> **Nguồn:** MCMod `modpack/16.html` (`First Aid 1.6.22`), Reddit RLCraft `2.8.2–2.9.3`.

## 1. Cơ chế cốt lõi đã xác minh
- **8 vùng cơ thể riêng biệt:** `HEAD`, `BODY`, `LEFT_ARM`, `RIGHT_ARM`, `LEFT_LEG`, `RIGHT_LEG`, `LEFT_FOOT`, `RIGHT_FOOT`.
- **Chí mạng:** `HEAD == 0` hoặc `BODY == 0` → tử vong ngay cả khi các vùng khác còn máu (đã xác minh từ thảo luận RLCraft `2.9.3`).
- **Tắt hồi máu tự nhiên vanilla:** Hồi phục thông qua Bandage / Plaster / Medkit / Golden Apple / ngủ.
- **Debuff theo vùng:** Đầu (Mờ/Buồn nôn), Tay (Đào chậm), Chân/Bàn chân (Chậm).

## 2. Thông số cần trích xuất chính xác từ `config/firstaid.cfg` (`v2.9.3`)
- HP mặc định từng vùng & cap sau khi dùng Heart Crystal: **`UNVERIFIED`**.
- Tỷ lệ phân bổ sát thương theo `DamageSource` (rơi, lửa, nổ, đánh cận chiến, cung tên): **`UNVERIFIED`**.
- Thời gian & tốc độ hồi từng vật phẩm y tế (Plaster vs Bandage vs Medkit): **`UNVERIFIED`**.
- Tốc độ/tỷ lệ tràn sát thương (overflow multiplier): **`UNVERIFIED`**.
