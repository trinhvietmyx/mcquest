# Changelog — EcoQuest

Tất cả thay đổi đáng chú ý của dự án được ghi theo chuẩn SemVer.

## [0.2.0] - 2026-12-19 (CR-01: Premium In-Game UI & HUD)

### Thêm mới & Nâng cấp
- Nâng cấp Chest GUI `/quest` lên **54 slot đa màn hình**:
  - `OVERVIEW` (54 slot): đầu người chơi thật (`PLAYER_HEAD`), tab `Lộ Trình Streak`, tab `Phân Tích Thưởng Động`, bộ lọc trạng thái (`Tất cả` / `Đang làm` / `Chờ nhận`), hiệu ứng phát sáng Glint (`setEnchantmentGlintOverride`), tiêu đề & thanh tiến độ Gradient MiniMessage.
  - `STREAK_ROADMAP` (54 slot): lộ trình 7 mốc chuỗi ngày liên tiếp.
  - `MULTIPLIER_BREAKDOWN` (54 slot): phân tích trực quan 4 thành phần hệ số thưởng (Độ khó, Streak, Booster quyền, Chống lạm phát/trần).
  - `CONFIRM_REROLL_DAILY` / `CONFIRM_REROLL_WEEKLY` (27 slot): hộp thoại xác nhận đổi mới nhiệm vụ.
- Thêm `QuestIconResolver` ánh xạ icon phù hợp theo từng loại nhiệm vụ, cây trồng và quái vật.
- Thêm `QuestFeedbackService`: Adventure `BossBar` tiến độ tự ẩn (đổi màu theo % hoàn thành), `Title` chúc mừng khi hoàn thành nhiệm vụ, và `Sound` tương tác GUI/tiến độ/nhận thưởng/đổi mới.
- Mở rộng `config.yml` với `gui.sounds-enabled`, `gui.bossbar-enabled`, `gui.bossbar-duration-seconds`, `gui.title-on-complete` (tương thích ngược với cấu hình v0.1.0 cũ).
- Cập nhật `scripts/verify.mjs` và `scripts/paper-smoke.mjs` tự động đọc phiên bản từ `build.gradle.kts`, giải mã tiêu đề Gradient NBT thật và kiểm chứng chuyển đổi đủ 4 màn hình GUI trên Paper `1.21.11-132`.

## [0.1.0] - 2026-12-19 (MVP)

### Thêm mới
- Hệ thống nhiệm vụ hằng ngày & hằng tuần theo múi giờ cấu hình (`Asia/Ho_Chi_Minh`) với `CycleClock`, `StreakService`, `QuestAssignmentService`.
- Hỗ trợ 7 loại nhiệm vụ Survival (`BREAK_BLOCK`, `PLACE_BLOCK`, `KILL_MOB`, `FISH_ITEM`, `CRAFT_ITEM`, `HARVEST_CROP`, `PLAYTIME_MINUTES`) kèm chống gian lận đặt-rồi-đào, cây chưa chín, quái Spawner và tính đúng shift-click craft.
- Bộ tính phần thưởng động (`DynamicRewardCalculator`) theo độ khó, streak, permission booster (`ecoquest.boost.<tier>`), diminishing returns và giới hạn trần chống lạm phát.
- Cơ chế nhận thưởng nguyên tử 2 pha (`COMPLETED -> CLAIMING -> CLAIMED`) với `reward_ledger`, khóa in-flight, kiểm tra tên người chơi chạy lệnh console và công cụ đối soát `/eqadmin reconcile`.
- Giao diện Chest GUI 45 slot tiếng Việt chống trộm vật phẩm cùng bộ lệnh `/quest` và `/eqadmin`.
- Lưu trữ SQLite WAL (`migration_v1.sql`) chạy ngoài main tick, hỗ trợ `/eqadmin backup` và phục hồi.
- Soft-depend `Vault` & `PlaceholderAPI` (`%ecoquest_*%`) và Public API/SPI `com.ecoquest.api`.
- Bộ kiểm thử JUnit 5, `EcoQuest-PaperProbe`, `scripts/paper-smoke.mjs` và cổng xác minh `scripts/verify.mjs`.
