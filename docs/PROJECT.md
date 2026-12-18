# EcoQuest — Tổng quan Dự án

## 1. Tóm tắt (Bước 1)
- **Định vị sản phẩm:** Tôi làm **EcoQuest** cho **chủ server Minecraft Survival Việt Nam và người chơi Survival** để họ có thể **tham gia hệ thống nhiệm vụ hằng ngày, hằng tuần trực quan bằng tiếng Việt với phần thưởng động công bằng, ổn định và dễ mở rộng thương mại**.
- **Tình huống sử dụng tiêu biểu:** Người chơi mới vào server Survival gõ `/quest`, mở giao diện rương tiếng Việt thấy 3 nhiệm vụ ngày (ví dụ: chặt 64 gỗ sồi, hạ 15 thây ma, thu hoạch 32 lúa mì) và 2 nhiệm vụ tuần (đào 12 quặng kim cương, chơi đủ 120 phút). Khi hoàn thành, người chơi bấm trực tiếp vào biểu tượng nhiệm vụ để nhận tiền Vault + vật phẩm thưởng được nhân thêm theo chuỗi ngày (Streak) và quyền VIP (`ecoquest.boost.<tier>`), đồng thời không thể lợi dụng đặt lại khối hoặc bấm đúp để nhận trùng thưởng.

## 2. Profile Dự án & Môi trường
- **Profile chính:** `Minecraft Plugin` (Paper 1.21.x, Java 21, Gradle 9.5.0).
- **Profile phụ:** Không áp dụng (giao diện nằm trong Minecraft Chest GUI; chưa phát triển Web Panel hoặc Discord Bot ở bản MVP).
- **Bảng áp dụng checklist Profile Minecraft Plugin:**
  - *Áp dụng đầy đủ:* Game/server/API/JDK (`Paper 1.21.11`, `api-version: '1.21'`, `Java 21`), metadata (`plugin.yml`), quyền/lệnh/sự kiện, `onEnable`/`onDisable`, chạy I/O ngoài tick chính (`SingleThreadExecutor` SQLite + `BukkitScheduler`), giải phóng tài nguyên khi tắt, `config` validation + `schema_migrations`, chống trùng thưởng nguyên tử (`COMPLETED -> CLAIMING -> CLAIMED`), chống đặt-rồi-đào / cây chưa chín / quái spawner / shift-click craft, kiểm tra trên server Paper 1.21.11 thật và đóng gói JAR chuẩn.
  - *Không áp dụng:* Hỗ trợ đa loader (Spigot cũ < 1.21 / Fabric / Forge / Folia regionized) và kết nối MySQL/Redis từ xa ở MVP (giữ `QuestRepository` làm cổng mở rộng cho v1.1).

## 3. Phân nhóm Phạm vi MVP (Bước 2)
- **Cần có ngay (MVP):**
  - Chu kỳ Daily / Weekly tự động theo múi giờ cấu hình (`Asia/Ho_Chi_Minh`).
  - 7 loại mục tiêu Survival: `BREAK_BLOCK`, `PLACE_BLOCK`, `KILL_MOB`, `FISH_ITEM`, `CRAFT_ITEM`, `HARVEST_CROP`, `PLAYTIME_MINUTES`.
  - Cơ chế chống gian lận cơ bản (đặt-rồi-đào, cây chưa chín, spawner mob, shift-click craft).
  - Phần thưởng động (tiền Vault, vật phẩm, lệnh console) nhân theo độ khó + streak + permission booster + giới hạn trần chống lạm phát.
  - Đổi mới nhiệm vụ (`reroll`) có giới hạn lượt theo chu kỳ.
  - Nhận thưởng nguyên tử 2 pha chống trùng thưởng + sổ cái `reward_ledger` + lệnh đối soát `/eqadmin reconcile`.
  - Chest GUI tiếng Việt 45 slot trực quan, chặn lấy/kéo vật phẩm.
  - Lưu trữ SQLite WAL bền vững, migration v1, sao lưu (`/eqadmin backup`), tải lại nóng (`/eqadmin reload`).
  - Tích hợp mềm Vault & PlaceholderAPI; gói Public API (`com.ecoquest.api`) phục vụ mở rộng/thương mại.
- **Để sau (v1.1+):**
  - Lưu trữ MySQL/MariaDB dùng chung cho mạng BungeeCord/Velocity.
  - Battle Pass theo mùa, nhiệm vụ theo nhóm/Guild, MythicMobs/ItemsAdder/Oraxen adapter tích hợp sẵn.
  - Hệ thống License key / cấp phép thương mại trực tuyến (chỉ thiết kế sẵn ranh giới API trong MVP).
- **Loại khỏi phạm vi MVP:**
  - Web dashboard quản trị, Discord webhook/bot, hỗ trợ Minecraft < 1.21 hoặc server offline-mode tự xác thực mật khẩu.

## 4. Tiêu chí Thành công (Dấu hiệu MVP có ích)
1. Chủ server chỉ cần thả `EcoQuest-0.1.0.jar` vào thư mục `plugins/` của Paper 1.21.11 là chạy sạch lỗi cả khi có hoặc không có Vault/PlaceholderAPI.
2. Toàn bộ luồng Daily/Weekly/Streak/Dynamic Reward/Reroll/GUI/Backup/Reconcile hoạt động đúng qua kịch bản kiểm thử tự động và trên Paper 1.21.11 thật.
3. Không xảy ra trùng thưởng khi bấm liên tục hoặc sự cố gián đoạn giữa chừng.
