# EcoQuest — Kiến trúc Hệ thống (Bước 5)

## 1. Kiến trúc Phân lớp & Ranh giới Thành phần

```text
+-------------------------------------------------------------------+
|                   Paper / Bukkit Adapter Layer                    |
|  EcoQuestPlugin · Listeners · QuestMenuGui · Commands · Hooks     |
+-------------------------------------------------------------------+
         |                                      |
         v                                      v
+-------------------------------+   +-------------------------------+
|     Public API / SPI Layer    |   |   Pure Java Service Layer     |
|  EcoQuestAPI · ObjectiveType  |   | CycleClock · StreakService    |
|  ObjectiveHandler · Events    |   | DynamicRewardCalculator       |
+-------------------------------+   | QuestAssignment/Progress/Claim|
                                    +-------------------------------+
                                                |
                                                v
                                    +-------------------------------+
                                    |        Storage Layer          |
                                    | QuestRepository (interface)   |
                                    | DatabaseManager · Migrator    |
                                    | SqliteQuestRepository (WAL)   |
                                    +-------------------------------+
```

- **Hướng phụ thuộc:** `bukkit` -> `service` + `config` + `api` + `storage`; `service` -> `model` + `config` + `storage` (interface); `model` & `api` không phụ thuộc ngược vào `storage` hay `bukkit` (ngoại trừ các custom Bukkit `Event` nằm trong `com.ecoquest.api.event`).
- **Tách luồng (Threading Model):**
  - Toàn bộ thao tác đọc/ghi SQLite chạy qua `SingleThreadExecutor` riêng của `DatabaseManager`.
  - Trạng thái người chơi online được cache trong bộ nhớ (`ConcurrentHashMap<UUID, PlayerSession>`) khi `PlayerJoinEvent` tải xong async; listener gameplay cập nhật tiến độ tức thời trên main thread và đẩy tác vụ lưu bền vững vào hàng đợi async.
  - Mọi tương tác Bukkit (mở GUI, phát event, Vault deposit, `giveItem`, `Bukkit.dispatchCommand`) chỉ được thực thi trên main server thread.

## 2. Luồng Thao tác Cụ thể (Từ người chơi nhận tới nhận thưởng)

1. Người chơi phá khối quặng kim cương -> `QuestObjectiveListener.onBlockBreak` kiểm tra `PlacedBlockTracker.wasPlaced(block)` -> nếu hợp lệ, gọi `QuestProgressService.recordProgress(uuid, ObjectiveType.BREAK_BLOCK, materialName, 1)`.
2. `QuestProgressService` tăng `progress` cho các nhiệm vụ `ACTIVE` khớp mục tiêu, giữ `progress <= target`. Khi `progress == target`, chuyển trạng thái sang `COMPLETED`, gọi `StreakService` kiểm tra nâng streak nếu đạt ngưỡng Daily trong ngày, bắn `QuestCompleteEvent`, và đẩy thao tác lưu vào `SqliteQuestRepository`.
3. Người chơi mở `/quest` -> `QuestMenuGui` dựng 45 slot từ cache hiện tại và dự tính phần thưởng bằng `DynamicRewardCalculator`.
4. Người chơi bấm vào nhiệm vụ `COMPLETED` -> `QuestMenuListener` hủy `InventoryClickEvent`, gọi `RewardClaimService.claim(player, questRowId)`:
   - Khóa in-flight lock cho `(uuid, questRowId)`.
   - Chạy SQLite transaction nguyên tử: `UPDATE player_quests SET status='CLAIMING', claim_token=? WHERE id=? AND status='COMPLETED'`, đồng thời chèn dòng `PENDING` vào `reward_ledger`.
   - Quay về main thread thực thi `BukkitRewardExecutor` (Vault + Item + Sanitized Console Command).
   - Xác nhận hoàn tất: cập nhật `player_quests.status='CLAIMED'` và `reward_ledger.status='DELIVERED'`.

## 3. Lược đồ Cơ sở Dữ liệu (SQLite v1 — `migration_v1.sql`)

- `schema_migrations(version INTEGER PRIMARY KEY, applied_at TEXT NOT NULL)`
- `player_profiles(player_uuid TEXT PRIMARY KEY, player_name TEXT NOT NULL, streak_count INTEGER NOT NULL, best_streak INTEGER NOT NULL, last_completed_daily_cycle TEXT, total_completed INTEGER NOT NULL, updated_at TEXT NOT NULL)`
- `player_quests(id INTEGER PRIMARY KEY AUTOINCREMENT, player_uuid TEXT NOT NULL, cycle_key TEXT NOT NULL, cycle_type TEXT NOT NULL, quest_id TEXT NOT NULL, difficulty TEXT NOT NULL, objective_type TEXT NOT NULL, target_key TEXT NOT NULL, target_amount INTEGER NOT NULL, progress INTEGER NOT NULL, status TEXT NOT NULL, claim_token TEXT, assigned_at TEXT NOT NULL, completed_at TEXT, claimed_at TEXT, UNIQUE(player_uuid, cycle_key, quest_id))`
- `player_cycle_state(player_uuid TEXT NOT NULL, cycle_key TEXT NOT NULL, rerolls_used INTEGER NOT NULL, claims_count INTEGER NOT NULL, PRIMARY KEY(player_uuid, cycle_key))`
- `reward_ledger(claim_token TEXT PRIMARY KEY, player_uuid TEXT NOT NULL, player_name TEXT NOT NULL, quest_row_id INTEGER NOT NULL, quest_id TEXT NOT NULL, cycle_key TEXT NOT NULL, money_amount REAL NOT NULL, items_summary TEXT NOT NULL, commands_summary TEXT NOT NULL, status TEXT NOT NULL, error_message TEXT, created_at TEXT NOT NULL, updated_at TEXT NOT NULL)`

## 4. Danh sách Kiểm tra An toàn & Vận hành (Bước 5)

1. **Khóa bí mật lưu ở đâu và được loại khỏi kho mã thế nào?**
   - Bản MVP dùng SQLite nội bộ và Vault nội bộ nên không cần API key, token hay mật khẩu DB. Các tệp cấu hình/DB runtime và `.env` được loại khỏi Git qua `.gitignore`.
2. **Dữ liệu nào là nhạy cảm hoặc cá nhân?**
   - Chỉ lưu `player_uuid` và `player_name` (dữ liệu định danh công khai trong Minecraft) phục vụ nhiệm vụ; không lưu IP, email, mật khẩu hay dữ liệu thanh toán.
3. **Dịch vụ bên thứ ba nào có tính phí hoặc giới hạn sử dụng?**
   - Không có dịch vụ đám mây bên thứ ba. Vault và PlaceholderAPI chạy cục bộ trên server Paper.
4. **Dữ liệu được sao lưu thế nào?**
   - Dùng `/eqadmin backup` (thực thi `VACUUM INTO` hoặc sao chép nhất quán trên single-thread DB executor) lưu ra `plugins/EcoQuest/backups/ecoquest-backup-<timestamp>.db` kèm lịch sử `reward_ledger` để đối soát.

## 5. Chuẩn Kỹ thuật & Kế hoạch Xác minh (Bước 5.2 & 5.3)

- **Runtime & Build:** Java 21 (`21.0.8` LTS), Gradle `9.5.0`, Paper API `1.21.11-R0.1-SNAPSHOT`, SQLite JDBC `3.49.1.0`, VaultAPI `1.7.1`, PlaceholderAPI `2.11.6`.
- **Lệnh xác minh chuẩn:**
  - Biên dịch & kiểm thử đơn vị/tích hợp: `.\gradlew.bat clean test jar paperTestJar` (với `GRADLE_USER_HOME=D:\DataApp\DevCache\Gradle`).
  - Self-test cổng xác minh: `node scripts/verify-selftest.mjs` (5 fixture Bước 9.1).
  - Xác minh tổng hợp + Paper E2E: `node scripts/verify.mjs --with-paper`.
- **Tiêu chí Visual QA & Paper thật:**
  - Server Paper `1.21.11-132` chạy tại `D:\DataApp\DevCache\EcoQuest\paper-1.21.11-test` (loopback `127.0.0.1`), nạp `EcoQuest-<version>.jar` + `EcoQuest-PaperProbe-<version>.jar`, xác minh toàn bộ kịch bản 7 nhiệm vụ, anti-exploit, Premium GUI 54 slot đa màn hình (`OVERVIEW`, `STREAK_ROADMAP`, `MULTIPLIER_BREAKDOWN`, `CONFIRM_REROLL_*`), HUD (`BossBar`/`Title`/`Sound`), double-claim, crash recovery `CLAIMING`, backup/restore, hot reload không có `ERROR` / `Exception` bất ngờ.
