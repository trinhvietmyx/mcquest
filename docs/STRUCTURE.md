# EcoQuest — Bản đồ Cấu trúc Thư mục (Bước 5.1)

## Ánh xạ đường dẫn chuẩn `VIBE-CODING-Pro.md`

| Đường dẫn chuẩn | Đường dẫn thực tế | Ghi chú |
|---|---|---|
| `VIBE-CODING.md` | `../VIBE-CODING-Pro.md` | Dùng chung tệp quy trình ở thư mục cha (`d:\Workspace\Game\Minecraft\plugins\VIBE-CODING-Pro.md`) |
| `docs/*`, `planning/*`, `scripts/*` | Nằm trực tiếp trong `ecoquest/` | Theo chuẩn thư mục dự án Java/Gradle |
| Server thử nghiệm Paper | `D:\DataApp\DevCache\EcoQuest\paper-1.21.11-test` | Cô lập ngoài Git và ngoài ổ C theo quy tắc lưu trữ |

## Cây thư mục & Trách nhiệm

| Đường dẫn | Trách nhiệm | Khi nào thêm tệp ở đây | Cách kiểm tra |
|---|---|---|---|
| `README.md`, `CHANGELOG.md` | Giới thiệu, hướng dẫn nhanh và lịch sử thay đổi SemVer | Khi đổi tính năng/phiên bản | Đọc đối chiếu lệnh và phiên bản |
| `build.gradle.kts`, `settings.gradle.kts` | Cấu hình Gradle, dependencies, sourceSet `paperTest` | Khi đổi phiên bản API/phụ thuộc | `.\gradlew.bat tasks` |
| `src/main/java/com/ecoquest/api/` | Public API/SPI (`EcoQuestAPI`, `ObjectiveHandler`, `RewardProvider`, Events) | Khi mở rộng API cho plugin ngoài | Unit test + `EcoQuest-PaperProbe` |
| `src/main/java/com/ecoquest/model/` | Domain models thuần Java (`QuestDefinition`, `PlayerQuest`, `PlayerProfile`, ...) | Khi thêm thuộc tính/trạng thái nghiệp vụ | JUnit 5 unit tests |
| `src/main/java/com/ecoquest/config/` | Đọc/kiểm tra `config.yml`, `quests.yml`, `messages_*.yml` | Khi thêm cấu hình mới | `ConfigLoaderTest` + `/eqadmin reload` |
| `src/main/java/com/ecoquest/service/` | Nghiệp vụ thuần Java (`CycleClock`, `StreakService`, `DynamicRewardCalculator`, `RewardClaimService`, ...) | Khi thêm logic chu kỳ, thưởng, đối soát | JUnit 5 unit/concurrency tests |
| `src/main/java/com/ecoquest/storage/` | `QuestRepository`, `DatabaseManager`, `SchemaMigrator`, `SqliteQuestRepository` | Khi thêm truy vấn DB hoặc migration `vN` | `SqliteQuestRepositoryTest` |
| `src/main/java/com/ecoquest/bukkit/` | Adapter Paper/Bukkit: `EcoQuestPlugin`, listeners, `gui/` (`QuestMenuGui`, `QuestMenuView`, `QuestFilterMode`, `QuestIconResolver`, `QuestMenuLayout`, `QuestMenuHolder`, `QuestMenuListener`), `hud/` (`QuestFeedbackService`), commands, rewards, soft-depend hooks | Khi nối sự kiện/lệnh/UI/HUD Bukkit | `EcoQuest-PaperProbe` trên Paper 1.21.11 |
| `src/main/resources/` | `plugin.yml`, `config.yml`, `quests.yml`, `messages_vi.yml`, `messages_en.yml`, `db/migration_v1.sql` | Khi thêm tài nguyên mặc định hoặc migration mới | `ConfigLoaderTest` + Paper load |
| `src/test/java/com/ecoquest/` | JUnit 5 unit tests & SQLite integration tests | Cho mọi module nghiệp vụ/storage | `.\gradlew.bat test` |
| `src/paperTest/` | Plugin probe độc lập kiểm chứng hành vi trong Paper 1.21.11 thật | Khi bổ sung kịch bản kiểm thử Paper | `.\gradlew.bat paperTestJar` + `paper-smoke.mjs` |
| `scripts/` | `verify.mjs`, `verify-selftest.mjs`, `paper-smoke.mjs` | Khi mở rộng cổng kiểm tra tự động | `node scripts/verify-selftest.mjs` |
| `docs/` | Tài liệu kỹ thuật, đặc tả, kiến trúc, kiểm thử, vận hành | Khi chốt/đổi thiết kế hoặc nghiệm thu | Kiểm tra tự động bởi `verify.mjs` |
| `planning/` | `ROADMAP.md`, `TODO.md`, `PROGRESS.md` | Sau mỗi việc/mốc hoàn thành | Kiểm tra tự động bởi `verify.mjs` |
