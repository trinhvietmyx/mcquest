# MCQuest — Bản đồ Cấu trúc Thư mục (Bước 5.1)

## Ánh xạ đường dẫn chuẩn `VIBE-CODING-Pro.md`

| Đường dẫn chuẩn | Đường dẫn thực tế | Ghi chú |
|---|---|---|
| `VIBE-CODING.md` | `../VIBE-CODING-Pro.md` | Dùng chung tệp quy trình ở thư mục cha (`d:\Workspace\Game\Minecraft\plugins\VIBE-CODING-Pro.md`) |
| `docs/*`, `planning/*`, `scripts/*` | Nằm trực tiếp trong `mcquest/` | Theo chuẩn thư mục dự án Java/Gradle |
| Server thử nghiệm Paper | `.cache/paper-smoke/paper-1.21.11-test` | Cô lập trong repo và ngoài Git |

## Cây thư mục & Trách nhiệm

| Đường dẫn | Trách nhiệm | Khi nào thêm tệp ở đây | Cách kiểm tra |
|---|---|---|---|
| `README.md`, `CHANGELOG.md` | Giới thiệu, hướng dẫn nhanh và lịch sử thay đổi SemVer | Khi đổi tính năng/phiên bản | Đọc đối chiếu lệnh và phiên bản |
| `.github/workflows/` | GitHub Actions (`ci.yml` — tự động build/test/verify trên push & PR; `release.yml` — tự động build, test và tạo GitHub Release kèm `MCQuest-<version>.jar` khi đẩy tag `v*.*.*`) | Khi thêm/chỉnh sửa quy trình CI/CD | Kiểm tra YAML và lần chạy trên GitHub Actions |
| `assets/` | Tài nguyên hình ảnh README (`assets/banner.png`) | Khi cập nhật banner/minh họa | Mở kiểm tra trực quan và đường dẫn trong `README.md` |
| `build.gradle.kts`, `settings.gradle.kts` | Cấu hình Gradle, dependencies, sourceSet `paperTest` | Khi đổi phiên bản API/phụ thuộc | `.\gradlew.bat tasks` |
| `src/main/java/com/mcquest/api/` | Public API/SPI (`McQuestAPI`, `ObjectiveHandler`, `RewardProvider`, Events) | Khi mở rộng API cho plugin ngoài | Unit test + `MCQuest-PaperProbe` |
| `src/main/java/com/mcquest/model/` | Domain models thuần Java (`QuestDefinition`, `PlayerQuest`, `PlayerProfile`, ...) | Khi thêm thuộc tính/trạng thái nghiệp vụ | JUnit 5 unit tests |
| `src/main/java/com/mcquest/config/` | Đọc/kiểm tra `config.yml`, `quests.yml`, `messages_*.yml` | Khi thêm cấu hình mới | `ConfigLoaderTest` + `/mcqadmin reload` |
| `src/main/java/com/mcquest/service/` | Nghiệp vụ thuần Java (`CycleClock`, `StreakService`, `DynamicRewardCalculator`, `RewardClaimService`, ...) | Khi thêm logic chu kỳ, thưởng, đối soát | JUnit 5 unit/concurrency tests |
| `src/main/java/com/mcquest/storage/` | `QuestRepository`, `DatabaseManager`, `SchemaMigrator`, `SqliteQuestRepository` | Khi thêm truy vấn DB hoặc migration `vN` | `SqliteQuestRepositoryTest` |
| `src/main/java/com/mcquest/bukkit/` | Adapter Paper/Bukkit: `McQuestPlugin`, listeners, `gui/` (`QuestMenuGui`, `QuestMenuView`, `QuestFilterMode`, `QuestIconResolver`, `QuestMenuLayout`, `QuestMenuHolder`, `QuestMenuListener`), `hud/` (`QuestFeedbackService`), commands, rewards, soft-depend hooks | Khi nối sự kiện/lệnh/UI/HUD Bukkit | `MCQuest-PaperProbe` trên Paper 1.21.11 |
| `src/main/resources/` | `plugin.yml`, `config.yml`, `quests.yml`, `messages_vi.yml`, `messages_en.yml`, `db/migration_v1.sql` | Khi thêm tài nguyên mặc định hoặc migration mới | `ConfigLoaderTest` + Paper load |
| `src/test/java/com/mcquest/` | JUnit 5 unit tests & SQLite integration tests | Cho mọi module nghiệp vụ/storage | `.\gradlew.bat test` |
| `src/paperTest/` | Plugin probe độc lập kiểm chứng hành vi trong Paper 1.21.11 thật | Khi bổ sung kịch bản kiểm thử Paper | `.\gradlew.bat paperTestJar` + `paper-smoke.mjs` |
| `scripts/` | `verify.mjs`, `verify-selftest.mjs`, `paper-smoke.mjs` | Khi mở rộng cổng kiểm tra tự động | `node scripts/verify-selftest.mjs` |
| `docs/` | Tài liệu kỹ thuật, đặc tả, kiến trúc, kiểm thử, vận hành | Khi chốt/đổi thiết kế hoặc nghiệm thu | Kiểm tra tự động bởi `verify.mjs` |
| `planning/` | `ROADMAP.md`, `TODO.md`, `PROGRESS.md` | Sau mỗi việc/mốc hoàn thành | Kiểm tra tự động bởi `verify.mjs` |
