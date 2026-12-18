# EcoQuest — Chiến lược & Bằng chứng Kiểm thử (TESTING)

## 1. Chiến lược & Lệnh Xác minh Chuẩn
- **Biên dịch & JUnit 5 (Unit + SQLite Integration):**
  ```powershell
  $env:GRADLE_USER_HOME = "D:\DataApp\DevCache\Gradle"
  .\gradlew.bat clean test jar paperTestJar
  ```
- **Self-test Cổng Xác minh Bước 9.1 (5 fixture):**
  ```powershell
  node scripts/verify-selftest.mjs
  ```
- **Cổng Xác minh Tổng hợp + Paper 1.21.11 E2E Smoke:**
  ```powershell
  node scripts/verify.mjs --with-paper
  ```

## 2. Bảng Truy vết & Bằng chứng Kiểm thử (`KT-01` .. `KT-24`)

| Mã thử | Yêu cầu / Việc | Loại | Cách thử | Mong đợi | Thực tế | Trạng thái | Bằng chứng |
|---|---|---|---|---|---|---|---|
| KT-01 | PC-03, PC-06 / T01-01 | Tự động | `verify.mjs` kiểm tra cấu trúc tệp chuẩn và ánh xạ trong `docs/STRUCTURE.md` | Đầy đủ tài liệu, cây thư mục khớp | Đạt truy vết và liên kết nội bộ | Đạt | `node scripts/verify.mjs` (PASS) |
| KT-02 | YC-11 / T01-02 | Tự động | `ConfigLoaderTest`: đọc `config.yml`, `quests.yml` mặc định và phát hiện YAML/giá trị lỗi | Config chuẩn nạp 14 quest; config lỗi báo key sai rõ ràng | 2/2 test PASS | Đạt | `.\gradlew.bat test` (`ConfigLoaderTest`) |
| KT-03 | PC-04 / T01-02 | Tự động | `MessageServiceTest`: nạp `messages_vi.yml`, `messages_en.yml`, thay thế placeholder MiniMessage | Thông điệp tiếng Việt/Anh hiển thị đúng không ném ngoại lệ | 1/1 test PASS | Đạt | `.\gradlew.bat test` (`MessageServiceTest`) |
| KT-04 | YC-10, PC-05 / T01-03 | Tự động | `SqliteQuestRepositoryTest`: tạo WAL DB, chạy `SchemaMigrator` 2 lần liên tiếp | Migration idempotent, CRUD profile/quest/ledger hoạt động đúng | 1/1 test PASS | Đạt | `.\gradlew.bat test` (`SqliteQuestRepositoryTest`) |
| KT-05 | YC-10, PC-05 / T01-03 | Tự động | `SqliteQuestRepositoryTest`: backup DB -> ghi đè/xóa bảng -> restore từ file backup | Dữ liệu sau restore khớp 100% trước khi hỏng | 1/1 test PASS | Đạt | `.\gradlew.bat test` (`SqliteQuestRepositoryTest`) |
| KT-06 | PC-05 / T01-04 | Tự động | `node scripts/verify-selftest.mjs` trên 5 fixture Bước 9.1 | Phát hiện đúng 4 trường hợp lỗi và pass fixture chuẩn (5/5) | 5/5 fixtures PASSED | Đạt | `node scripts/verify-selftest.mjs` (Exit 0) |
| KT-07 | PC-03 / T01-04 | Tự động | Nạp `EcoQuest-0.1.0.jar` trên Paper `1.21.11-132` (`D:\DataApp\DevCache\EcoQuest\paper-1.21.11-test`) | Enable và disable sạch, không ERROR/Exception | enabled=true, disabled=true, errorCount=0 | Đạt | Paper `1.21.11-132` smoke load (task-134, Exit 0) |
| KT-08 | PC-06 / T02-01 | Tự động | `PublicApiTest`: đăng ký `ObjectiveHandler`/`RewardProvider` qua `EcoQuestAPI` | API nhận diện handler/provider mới không sửa lõi | 1/1 test PASS | Đạt | `.\gradlew.bat test` (`PublicApiTest`) |
| KT-09 | YC-01, YC-02 / T02-02 | Tự động | `CycleClockTest`: kiểm tra ranh giới 23:59->00:00, Chủ nhật->Thứ Hai, cuối năm ISO theo `Asia/Ho_Chi_Minh` | Sinh khóa `daily:YYYY-MM-DD` và `weekly:YYYY-Www` chính xác | 2/2 test PASS | Đạt | `.\gradlew.bat test` (`CycleClockTest`) |
| KT-10 | YC-01, YC-02, YC-06 / T02-02 | Tự động | `QuestAssignmentServiceTest`: cấp không trùng ID, reroll khi còn lượt/hết lượt/đã xong | Không trùng ID; hết lượt hoặc hết quest ACTIVE thì từ chối không trừ lượt | 1/1 test PASS | Đạt | `.\gradlew.bat test` (`QuestAssignmentServiceTest`) |
| KT-11 | YC-07 / T02-02 | Tự động | `StreakServiceTest`: hoàn thành 1 ngày, hoàn thành nhiều quest cùng ngày, bỏ qua 1 ngày | Tăng +1 tối đa 1 lần/ngày; bỏ lỡ 1 ngày reset về 1 | 1/1 test PASS | Đạt | `.\gradlew.bat test` (`StreakServiceTest`) |
| KT-12 | YC-03 / T02-03 | Tự động | `QuestProgressServiceTest`: ghi nhận tiến độ qua cả 7 `ObjectiveType`, chặn vượt target | Đạt đúng target chuyển `COMPLETED` một lần | 1/1 test PASS | Đạt | `.\gradlew.bat test` (`QuestProgressServiceTest`) |
| KT-13 | YC-04 / T02-03 | Tự động | `AntiExploitTest`: kiểm tra `PlacedBlockTracker`, tuổi cây `Ageable`, tag Spawner và shift-click | Chặn đúng trường hợp gian lận và giữ phần hợp lệ | 2/2 test PASS | Đạt | `.\gradlew.bat test` (`AntiExploitTest`) |
| KT-14 | YC-05 / T03-01 | Tự động | `DynamicRewardCalculatorTest`: kiểm tra độ khó, streak, VIP boost, diminishing returns, cap trần | Hệ số tổng không vượt `max-total-multiplier`; giá trị tiền làm tròn đúng | 1/1 test PASS | Đạt | `.\gradlew.bat test` (`DynamicRewardCalculatorTest`) |
| KT-15 | YC-08, PC-05 / T03-02 | Tự động | `RewardClaimServiceTest`: 8 luồng claim đồng thời + mô phỏng crash để kẹt `CLAIMING` | Chỉ trả thưởng đúng 1 lần; trạng thái `CLAIMING` chờ admin reconcile | PASS (1/8 thành công, reconcile retry OK) | Đạt | `.\gradlew.bat test` (`RewardClaimServiceTest`) |
| KT-16 | PC-02 / T03-02 | Tự động | `RewardClaimServiceTest`: kiểm tra tên người chơi chứa `;`, khoảng trắng hoặc quá 16 ký tự | Từ chối thực thi lệnh console khi dữ liệu không an toàn | PASS | Đạt | `.\gradlew.bat test` (`RewardClaimServiceTest`) |
| KT-17 | YC-13 / T03-03 | Tự động | `HookBridgeTest`: chạy `NoOpEconomyBridge` và định dạng 7 placeholder `ecoquest_*` | Không crash khi thiếu Vault; 7 placeholder trả chuỗi chuẩn | 2/2 test PASS | Đạt | `.\gradlew.bat test` (`HookBridgeTest`) |
| KT-18 | YC-09, PC-02, PC-04 / T04-01, T06-02 | Tự động + Paper | `QuestMenuTest` + probe mở GUI trên Paper 1.21.11 kiểm tra 54 slot đa màn hình & chống theft | Layout đúng phác thảo v0.2.0, click/drag/shift-click đều bị hủy | `QuestMenuTest` PASS; `PROBE_GUI_OK size=54 views=4 filter=ACTIVE antiTheft=true` & `mineflayer` `slots=90` PASS | Đạt | `.\gradlew.bat test` + `paper-smoke.mjs` (v0.2.0) |
| KT-19 | YC-12, PC-02 / T04-02 | Tự động | `CommandValidationTest`: kiểm tra quyền và phân tích tham số `/quest`, `/eqadmin` | Thiếu quyền bị chặn; tham số sai báo hướng dẫn rõ | 1/1 test PASS | Đạt | `.\gradlew.bat test` (`CommandValidationTest`) |
| KT-20 | YC-01..YC-04 / T05-01 | Paper E2E | `paper-smoke.mjs` + `EcoQuest-PaperProbe`: chạy thật các sự kiện break/place/kill/fish/craft/harvest/playtime & anti-exploit | Tiến độ trong game & SQLite khớp kỳ vọng; block tự đặt/cây non/spawner bị bỏ qua | `PROBE_SETUP_OK total=5` & `PROBE_EVENTS_OK tracked=true consumed=true spawnerTag=true craftTested=true progressed=5` | Đạt | `node scripts/paper-smoke.mjs` (`D:\DataApp\DevCache\EcoQuest\paper-smoke-latest.log`) |
| KT-21 | YC-05..YC-09, YC-13, YC-14 / T05-01, T06-03 | Paper E2E + Visual QA | `paper-smoke.mjs`: mở GUI `/quest` v0.2.0, nhận thưởng, test double-claim, reroll, kiểm tra lore/nút/tiếng Việt | GUI 54 slot đa màn hình hiển thị đúng Gradient tiếng Việt, nhận thưởng 1 lần, reroll trừ lượt đúng | `PROBE_GUI_OK size=54 views=4`, `mineflayer` `title="✦ EcoQuest ┃ Nhiệm Vụ Survival"`, `PROBE_DOUBLECLAIM_OK deliveries=1`, `PROBE_REROLL_OK` | Đạt | `node scripts/paper-smoke.mjs` (v0.2.0) |
| KT-22 | YC-08, YC-10..YC-12 / T05-01 | Paper E2E | `paper-smoke.mjs`: chèn dòng `CLAIMING` mô phỏng crash, restart Paper, chạy `/eqadmin reconcile`, `/eqadmin reload` (đúng/lỗi), `/eqadmin backup` & restore | Reconcile xử lý sạch; reload config lỗi giữ nguyên config cũ; backup/restore bền vững qua restart | Reload fail/ok PASS, backup PASS, Phase 2 reconcile retry `crash-token-001` PASS, Phase 3 restore & restart PASS | Đạt | `node scripts/paper-smoke.mjs` |
| KT-23 | PC-01, PC-03 / T05-01, T06-03 | Paper E2E | Rà soát toàn bộ log `latest.log` của server Paper 1.21.11 sau khi tắt | Không có `ERROR`, `Unhandled exception`, hay cảnh báo leak thread/DB | 0 dòng `ERROR` / `Exception` qua cả 3 pha chạy Paper `1.21.11-132` (v0.2.0) | Đạt | `paper-smoke.mjs` (`assertCleanLogs()`) |
| KT-24 | Toàn bộ YC/PC / T05-02, T06-03 | Tự động | `node scripts/verify.mjs --with-paper` trên bản làm việc cuối cùng | Exit code `0`, toàn bộ cổng tự động Đạt, có SHA-256 của `EcoQuest-<version>.jar` | Đạt toàn bộ cổng tự động cho v0.2.0 | Đạt | `node scripts/verify.mjs --with-paper` |
| KT-25 | YC-14, PC-04 / T06-01 | Tự động | `ConfigLoaderTest`: nạp `config.yml` mới & `config.yml` cũ thiếu key `gui.sounds-enabled`/`bossbar-*`/`title-on-complete` | Tương thích ngược mặc định hợp lệ; validate `bossbar-duration-seconds` trong `1..30` | 4/4 test PASS (`ConfigLoaderTest`) | Đạt | `.\gradlew.bat test` (`ConfigLoaderTest`) |
| KT-26 | YC-09, PC-04 / T06-02 | Tự động | `QuestMenuTest` & `QuestIconResolverTest`: layout 54/27 slot, filter cycling, `progressBarRich`, icon 7 loại mục tiêu | Đủ slot, icon crop/mob chính xác, màu thanh tiến độ đổi theo ngưỡng | PASS (`QuestMenuTest`, `QuestIconResolverTest`) | Đạt | `.\gradlew.bat test` (`QuestMenuTest`, `QuestIconResolverTest`) |
| KT-27 | YC-09, YC-14 / T06-03 | Paper E2E + Visual QA | `paper-smoke.mjs` + `EcoQuest-PaperProbe`: điều hướng đủ 4 màn hình GUI (`OVERVIEW`, `STREAK_ROADMAP`, `MULTIPLIER_BREAKDOWN`, `CONFIRM_REROLL_DAILY`), bộ lọc, `PLAYER_HEAD`, anti-theft & `mineflayer` `>=54` slot + HUD | Toàn bộ chuyển màn hình đúng, hủy click/shift-click, HUD không lỗi packet | `PROBE_GUI_OK size=54 views=4 filter=ACTIVE antiTheft=true` & `mineflayer` `slots=90` | Đạt | `D:\DataApp\DevCache\EcoQuest\paper-smoke-latest.log` |
