# EcoQuest — Danh sách Công việc Theo Mốc (TODO)

Quy ước trạng thái: `Chờ` → `Đang làm` → `Cần xác minh` → `Đạt` (chỉ đánh dấu `[x]` khi có bằng chứng kiểm thử đạt trong `docs/TESTING.md`).

## Mốc 1 (M1) — Khởi tạo dự án, Bộ tài liệu, Config, SQLite & Smoke Paper 1.21.11
Mục tiêu: Dựng bộ khung chuẩn VIBE-CODING Pro v1.3, tầng cấu hình/ngôn ngữ, SQLite WAL + migration v1, cổng xác minh Bước 9.1 và kiểm chứng nạp được trên Paper 1.21.11 thật.

- [x] T01-01 · Khởi tạo repo, Gradle 9.5.0 và toàn bộ tài liệu Bước 1–7
  - Yêu cầu liên quan — PC-03, PC-06
  - Phụ thuộc — Preflight môi trường đạt
  - Ước tính — 1–2 giờ
  - Trạng thái — Đạt
  - Phạm vi — Tạo `ecoquest/`, wrapper Gradle, `build.gradle.kts`, `.gitignore`, các tệp `docs/*` và `planning/*`
  - Nghiệm thu — Cây thư mục khớp `docs/STRUCTURE.md`, đầy đủ mã `YC-*`/`PC-*`/`T*`/`KT-*`
  - Kiểm tra — KT-01

- [x] T01-02 · Khung `EcoQuestPlugin`, Config YAML, Validator và Localization (VI/EN)
  - Yêu cầu liên quan — YC-11, PC-03, PC-04
  - Phụ thuộc — T01-01
  - Ước tính — 2–3 giờ
  - Trạng thái — Đạt
  - Phạm vi — `plugin.yml`, `config.yml`, `quests.yml` (14 nhiệm vụ mẫu), `messages_vi.yml`, `messages_en.yml`, `ConfigLoader`, `MessageService`, `EcoQuestPlugin`
  - Nghiệm thu — Cấu hình hợp lệ nạp đúng; YAML/giá trị sai báo lỗi rõ theo key và giữ bản cũ khi reload
  - Kiểm tra — KT-02, KT-03

- [x] T01-03 · Tầng lưu trữ SQLite WAL, Migration v1 và Backup/Restore
  - Yêu cầu liên quan — YC-10, PC-01, PC-05
  - Phụ thuộc — T01-01
  - Ước tính — 2–3 giờ
  - Trạng thái — Đạt
  - Phạm vi — `migration_v1.sql`, `DatabaseManager`, `SchemaMigrator`, `QuestRepository`, `SqliteQuestRepository`
  - Nghiệm thu — WAL mode hoạt động, migration lặp an toàn (idempotent), backup/restore giữ nguyên toàn bộ dữ liệu
  - Kiểm tra — KT-04, KT-05

- [x] T01-04 · Cổng xác minh `verify.mjs`, self-test 5 fixture & Smoke Load Paper 1.21.11
  - Yêu cầu liên quan — PC-03, PC-05
  - Phụ thuộc — T01-02, T01-03
  - Ước tính — 1–2 giờ
  - Trạng thái — Đạt
  - Phạm vi — `scripts/verify.mjs`, `scripts/verify-selftest.mjs`, dựng server thử tại `D:\DataApp\DevCache\EcoQuest\paper-1.21.11-test` và chạy nạp plugin đầu tiên
  - Nghiệm thu — `verify-selftest.mjs` đạt 5/5; Paper 1.21.11 bật & tắt `EcoQuest-0.1.0.jar` sạch lỗi
  - Kiểm tra — KT-06, KT-07

## Mốc 2 (M2) — Public API, Chu kỳ Daily/Weekly, Streak & 7 Loại Nhiệm vụ Survival
Mục tiêu: Hoàn thiện lõi nghiệp vụ chu kỳ thời gian Việt Nam, public SPI thương mại và theo dõi 7 loại mục tiêu kèm chống gian lận.

- [x] T02-01 · Public API/SPI (`com.ecoquest.api`) và Domain Models
  - Yêu cầu liên quan — PC-06
  - Phụ thuộc — T01-02
  - Ước tính — 1–2 giờ
  - Trạng thái — Đạt
  - Phạm vi — `EcoQuestAPI`, `EcoQuestProvider`, `ObjectiveType`, `ObjectiveHandler`, `RewardProvider`, custom Bukkit events, model records
  - Nghiệm thu — Đăng ký/truy cập `EcoQuestProvider.get()` hoạt động, custom handler/event biên dịch và chạy đúng
  - Kiểm tra — KT-08

- [x] T02-02 · `CycleClock`, `StreakService` và `QuestAssignmentService`
  - Yêu cầu liên quan — YC-01, YC-02, YC-06, YC-07
  - Phụ thuộc — T01-03, T02-01
  - Ước tính — 2–3 giờ
  - Trạng thái — Đạt
  - Phạm vi — Tính chu kỳ theo múi giờ `Asia/Ho_Chi_Minh`, cấp nhiệm vụ không trùng ID, logic reroll & streak
  - Nghiệm thu — Đổi ngày/tuần/năm chính xác; streak không tăng trùng trong ngày; reroll giữ nhiệm vụ đã xong
  - Kiểm tra — KT-09, KT-10, KT-11

- [x] T02-03 · `QuestProgressService` và 7 Objective Listeners kèm Anti-Exploit
  - Yêu cầu liên quan — YC-03, YC-04, PC-01
  - Phụ thuộc — T02-02
  - Ước tính — 3–4 giờ
  - Trạng thái — Đạt
  - Phạm vi — `PlacedBlockTracker`, `QuestObjectiveListener`, `PlaytimeTrackerTask`, `PlayerSessionListener`, ActionBar/Chat tiếng Việt
  - Nghiệm thu — Đủ 7 objective; chặn khối tự đặt, cây chưa chín, quái spawner; tính đúng shift-click craft
  - Kiểm tra — KT-12, KT-13

## Mốc 3 (M3) — Phần thưởng Động, Chống Trùng thưởng Nguyên tử & Tích hợp Mềm
Mục tiêu: Hoàn thiện công thức thưởng động có trần chống lạm phát, nhận thưởng 2 pha chống trùng và cầu nối Vault/PlaceholderAPI.

- [x] T03-01 · `DynamicRewardCalculator`
  - Yêu cầu liên quan — YC-05
  - Phụ thuộc — T02-02
  - Ước tính — 1–2 giờ
  - Trạng thái — Đạt
  - Phạm vi — Nhân hệ số độ khó, streak, booster quyền, diminishing returns và giới hạn `max-total-multiplier`
  - Nghiệm thu — Giá trị trả về khớp công thức ở mọi ngưỡng biên và không vượt trần
  - Kiểm tra — KT-14

- [x] T03-02 · `RewardClaimService`, `BukkitRewardExecutor` và Đối soát `CLAIMING`
  - Yêu cầu liên quan — YC-08, PC-02, PC-05
  - Phụ thuộc — T01-03, T03-01
  - Ước tính — 3–4 giờ
  - Trạng thái — Đạt
  - Phạm vi — Giao dịch 2 pha `COMPLETED -> CLAIMING -> CLAIMED`, `reward_ledger`, in-flight lock, sanitize command, full-inventory policy, `reconcileStuckClaims`
  - Nghiệm thu — Double-claim đa luồng chỉ trả thưởng 1 lần; crash giữa chừng giữ `CLAIMING` chờ đối soát; chặn tên người chơi chứa ký tự tiêm lệnh
  - Kiểm tra — KT-15, KT-16

- [x] T03-03 · Cầu nối Soft-depend Vault & PlaceholderAPI
  - Yêu cầu liên quan — YC-13
  - Phụ thuộc — T03-02
  - Ước tính — 1–2 giờ
  - Trạng thái — Đạt
  - Phạm vi — `EconomyBridge`, `VaultEconomyBridge`, `NoOpEconomyBridge`, `PlaceholderApiHook` (7 placeholder)
  - Nghiệm thu — Chạy sạch lỗi khi thiếu Vault/PAPI; phân giải đúng đủ 7 placeholder khi có dữ liệu
  - Kiểm tra — KT-17

## Mốc 4 (M4) — Giao diện Chest GUI Tiếng Việt & Bộ lệnh Người chơi / Quản trị
Mục tiêu: Cung cấp trải nghiệm người chơi qua Chest GUI 45 slot và đầy đủ lệnh vận hành cho admin.

- [x] T04-01 · Chest GUI `/quest` 45 slot (`QuestMenuGui` & `QuestMenuListener`)
  - Yêu cầu liên quan — YC-06, YC-09, PC-02, PC-04
  - Phụ thuộc — T03-02
  - Ước tính — 2–3 giờ
  - Trạng thái — Đạt
  - Phạm vi — Dựng giao diện khớp phác thảo Bước 3, nhận thưởng, nhận tất cả, reroll, chặn tuyệt đối mọi thao tác trộm/kéo vật phẩm
  - Nghiệm thu — Đúng 45 slot tiếng Việt, mọi loại click/drag trong GUI bị hủy và hoạt động đúng trạng thái
  - Kiểm tra — KT-18

- [x] T04-02 · Bộ lệnh `/quest` và `/eqadmin` kèm TabCompleter & Phân quyền
  - Yêu cầu liên quan — YC-06, YC-10, YC-11, YC-12, PC-02
  - Phụ thuộc — T04-01
  - Ước tính — 2–3 giờ
  - Trạng thái — Đạt
  - Phạm vi — `/quest [claim|info|streak|reroll]`, `/eqadmin <reload|reset|progress|debug|backup|reconcile>`
  - Nghiệm thu — Thiếu quyền bị từ chối; đủ quyền thực thi đúng từng subcommand và TabCompleter
  - Kiểm tra — KT-19

## Mốc 5 (M5) — Kiểm thử Thực tế Paper 1.21.11, Visual QA & Nghiệm thu Bước 12
Mục tiêu: Xác minh toàn bộ hệ thống trên máy chủ Paper 1.21.11 thật, hoàn tất tài liệu vận hành và cổng nghiệm thu.

- [x] T05-01 · `EcoQuest-PaperProbe` (`src/paperTest`) & Kịch bản E2E `scripts/paper-smoke.mjs`
  - Yêu cầu liên quan — YC-01..YC-13, PC-01..PC-06
  - Phụ thuộc — T04-02
  - Ước tính — 3–4 giờ
  - Trạng thái — Đạt
  - Phạm vi — Probe kiểm chứng API, 7 loại nhiệm vụ, anti-exploit, GUI 45 slot & Visual QA, double-claim, crash `CLAIMING` + reconcile, hot reload, backup/restore trên Paper 1.21.11 thật
  - Nghiệm thu — Toàn bộ kịch bản trên Paper 1.21.11 PASS, SQLite khớp thực tế, log sạch lỗi bất ngờ
  - Kiểm tra — KT-20, KT-21, KT-22, KT-23

- [x] T05-02 · Hoàn thiện tài liệu, Cổng xác minh & Nghiệm thu Bước 12
  - Yêu cầu liên quan — PC-03, PC-04, PC-05, PC-06
  - Phụ thuộc — T05-01
  - Ước tính — 1–2 giờ
  - Trạng thái — Đạt
  - Phạm vi — `README.md`, `CHANGELOG.md`, `docs/DEPLOYMENT.md`, `docs/TESTING.md`, `docs/STRUCTURE.md`, chạy `verify-selftest.mjs` + `verify.mjs --with-paper`, cập nhật `PROGRESS.md`
  - Nghiệm thu — Cổng xác minh trả mã 0, mọi mục bắt buộc Đạt, gói `EcoQuest-0.1.0.jar` có mã SHA-256 sẵn sàng chờ duyệt phát hành
  - Kiểm tra — KT-24

## Mốc 6 (M6) — CR-01 (v0.2.0): Nâng cấp Premium In-Game UI & HUD
Mục tiêu: Nâng cấp Chest GUI lên 54 slot đa màn hình (`OVERVIEW`, `STREAK_ROADMAP`, `MULTIPLIER_BREAKDOWN`, `CONFIRM_REROLL_*`), `PLAYER_HEAD`, `QuestIconResolver`, hiệu ứng Glint, Gradient MiniMessage, bộ lọc trạng thái và HUD (`BossBar`/`Title`/`Sound`).

- [x] T06-01 · Mở rộng cấu hình UI & xây dựng `QuestFeedbackService` (BossBar, Title, Sound)
  - Yêu cầu liên quan — YC-14, PC-04
  - Phụ thuộc — T05-02
  - Ước tính — 1–2 giờ
  - Trạng thái — Đạt
  - Phạm vi — `config.yml`, `EcoQuestConfig`, `ConfigLoader`, `QuestFeedbackService`, nối vào `EcoQuestPlugin` & `PlayerSessionListener`
  - Nghiệm thu — `config.yml` cũ thiếu key `gui.*` mới vẫn nạp sạch với giá trị mặc định; BossBar/Title/Sound hoạt động và giải phóng sạch khi quit/disable
  - Kiểm tra — KT-25

- [x] T06-02 · Premium 54-slot Multi-View Chest GUI, `QuestIconResolver` & điều hướng `QuestMenuListener`
  - Yêu cầu liên quan — YC-09, PC-02, PC-04
  - Phụ thuộc — T06-01
  - Ước tính — 2–3 giờ
  - Trạng thái — Đạt
  - Phạm vi — `QuestMenuView`, `QuestFilterMode`, `QuestIconResolver`, `QuestMenuLayout`, `QuestMenuHolder`, `QuestMenuGui`, `QuestMenuListener`
  - Nghiệm thu — Đủ 4 màn hình (54/27 slot), đầu người chơi thật, icon theo mục tiêu, Glint, Gradient, lọc trạng thái và chống trộm vật phẩm trên mọi màn hình
  - Kiểm tra — KT-18, KT-26

- [x] T06-03 · Kiểm thử đơn vị, Paper 1.21.11 E2E Visual QA & Nghiệm thu v0.2.0
  - Yêu cầu liên quan — YC-09, YC-14, PC-03, PC-04
  - Phụ thuộc — T06-02
  - Ước tính — 1–2 giờ
  - Trạng thái — Đạt
  - Phạm vi — Cập nhật unit tests, `EcoQuestPaperProbePlugin`, `paper-smoke.mjs`, `verify.mjs` đọc version động, `README.md`, `CHANGELOG.md`, `TESTING.md`, `PROGRESS.md`
  - Nghiệm thu — `clean test jar paperTestJar`, `verify-selftest.mjs` (5/5) và `verify.mjs --with-paper` trả mã 0 cho bản `0.2.0`
  - Kiểm tra — KT-21, KT-23, KT-24, KT-27

## Nợ kỹ thuật ngoài phạm vi MVP (để v1.1+)
- Hỗ trợ MySQL/MariaDB cho mạng multi-server (`QuestRepository` đã tách sẵn giao diện, ưu tiên trung bình, xem xét ở v1.1).
- Giao diện xác nhận/nhận phần thưởng liên server hoặc MythicMobs/ItemsAdder adapter tích hợp sẵn (ưu tiên thấp, có thể cài qua `com.ecoquest.api` SPI).
