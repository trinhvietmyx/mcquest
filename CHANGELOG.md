# Changelog — EcoQuest

Tất cả thay đổi đáng chú ý của dự án được ghi theo chuẩn SemVer.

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
