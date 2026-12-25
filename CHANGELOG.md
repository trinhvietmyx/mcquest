# Changelog — MCQuest

Tất cả thay đổi đáng chú ý của dự án được ghi theo chuẩn SemVer.

## [0.4.0] - 2026-12-25 (Preferences, Leaderboard, New Objectives & Hardening)

### Tính năng mới & Nâng cấp trải nghiệm
- **Lưu bền vững tùy chọn người chơi (SQLite Migration v2):** Bổ sung bảng `player_preferences` và model `PlayerPreferences`, lưu cài đặt bật/tắt âm thanh và BossBar xuyên qua thoát game / khởi động lại server (`SchemaMigrator` hỗ trợ chạy nối tiếp `v1 → v2` idempotent).
- **Bảng xếp hạng Top 10 (`/quest top [streak|completed]` & GUI `LEADERBOARD`):** Thêm truy vấn SQLite có chỉ mục (`idx_player_profiles_streak_top`, `idx_player_profiles_completed_top`) kèm bộ nhớ đệm TTL 30 giây ngoài main tick; mở trực tiếp từ biểu tượng `GOLDEN_HELMET` (slot 6) trên thanh tiêu đề GUI và chuyển đổi tiêu chí sắp xếp ngay trong menu.
- **Nút bật/tắt nhanh Âm thanh & BossBar ngay trên Chest GUI:** Thêm nút tương tác trực tiếp tại slot `1` và `2` trên hàng đầu `OVERVIEW` (tự động lưu SQLite).
- **Mở rộng 3 loại mục tiêu Survival mới:** `SMELT_ITEM` (`FurnaceExtractEvent`), `BREED_MOB` (`EntityBreedEvent`), `TAME_MOB` (`EntityTameEvent`) kèm ánh xạ icon riêng trong `QuestIconResolver`.
- **Mở rộng PlaceholderAPI:** Bổ sung `%mcquest_best_streak%`, `%mcquest_total_completed%`, `%mcquest_daily_reset%` và `%mcquest_weekly_reset%` (tổng 11 placeholder).
- **Cải thiện CLI & phản hồi UX:** Thêm `/mcqadmin pool` thống kê nhanh pool nhiệm vụ theo chu kỳ & loại mục tiêu; việt hóa/anh hóa nhãn trạng thái trong `/quest info`; cho phép chạy `/quest toggle` & `/quest top` ngay cả khi đang tải hồ sơ; phản hồi rõ ràng khi bấm vào nhiệm vụ `ACTIVE` / `CLAIMED` trong GUI thay vì báo "không tìm thấy".

### Sửa lỗi & Cứng hóa bảo mật
- **Chống chèn thẻ MiniMessage:** Escape an toàn dữ liệu động (`questName`, `description`, `playerName`, `itemLabel`, tiền tệ) trong `QuestFeedbackService` và `QuestMenuGui` bằng `Placeholder.unparsed` / `escapeTags`.
- **Sửa lỗi `reconcileMarkDelivered`:** Cộng bù `player_cycle_state.claims_count` khi admin đối soát giao dịch đã giao thưởng để đảm bảo tính đúng hệ số diminishing returns.
- **Sửa lỗi hậu tố tiền tệ khi không có Vault:** `NoOpEconomyBridge` tự động dùng `"xu"` (tiếng Việt) hoặc `"coins"` (tiếng Anh) và đồng bộ khi `/mcqadmin reload`.
- **Sửa lỗi biên Anti-Exploit & Cycle Rollover:**
  - Sửa lỗi tính góc xoay vượt mốc 360° (`359° → 0.5°`) trong `AfkActivityTracker.angularDelta` & `QuestObjectiveListener.onPlayerMove`.
  - Chặn cộng tiến độ `CRAFT_ITEM` giả khi `InventoryAction.NOTHING` hoặc cursor không tương thích ở thao tác `PICKUP_*`.
  - Bỏ qua thu hoạch `SWEET_BERRY_BUSH` khi `useInteractedBlock() == Event.Result.DENY`.
  - Kiểm tra `needsCycleRollover` ngay trong `handleObjectiveProgress` để tránh cộng tiến độ vào nhiệm vụ cũ sau mốc reset.
- **Tăng cường an toàn vận hành:** Khóa thế hệ (`sessionGeneration`) trong `PlayerSessionManager` tránh ghi đè session của người chơi đã thoát giữa lúc nạp DB; nối tuần tự bước reload session online trong `reconcileAsync`; kiểm tra magic header `SQLite format 3\0` trước khi `restoreFrom`; cảnh báo log khi `objective.type` lạ rơi về `CUSTOM` trong `quests.yml`.

## [0.3.0] - 2026-12-19 (Hardening, Anti-Exploit, i18n & Automation)

### Hiệu năng & Độ tin cậy
- Chuyển quy trình nhận thưởng 2 pha sang **bất đồng bộ ngoài main tick** (`RewardClaimService.claimAsync`), tránh chặn server thread khi SQLite đang sao lưu hoặc ghi tiến độ; tự động rollback an toàn về `COMPLETED` nếu người chơi thoát trước khi giao thưởng.
- Tự động **chuyển chu kỳ (`cycle rollover`)** khi người chơi online xuyên mốc reset (`00:00`) qua `PlayerSessionManager.needsCycleRollover` / `refreshIfCycleChangedAsync`, và dọn session khi thoát giữa lúc nạp bất đồng bộ.
- Đồng bộ đầy đủ toàn bộ service phụ thuộc (`assignmentService`, `progressService`, `sessionManager`, `placedBlockTracker`) khi chạy `/mcqadmin reload` và nạp session cho người chơi đang online khi `onEnable()`.
- Gộp thao tác đổi mới nhiệm vụ (`replaceActiveQuestsAndIncrementReroll`) và xóa toàn bộ (`deleteAllQuests`) vào **SQLite transaction nguyên tử**.
- Siết kiểm tra quyền `mcquest.reroll` ở mọi lối vào (`QuestMenuListener`, `McQuestPlugin.rerollCycle`) và hiển thị trạng thái thiếu quyền ngay trên Chest GUI.

### Chống gian lận & Gameplay Survival
- Chặn cộng tiến độ khi ở chế độ `CREATIVE` / `SPECTATOR` (riêng `BlockPlaceEvent` vẫn đánh dấu block đặt ở Creative để chống mẹo đặt-ở-Creative → đào-ở-Survival).
- Theo dõi `BlockPistonExtendEvent` / `BlockPistonRetractEvent`, dịch chuyển tọa độ block theo chuỗi **2 pha** (`PlacedBlockTracker.shiftMovedBlocks`) để chống đẩy block qua mặt kiểm tra đặt-rồi-đào.
- Mở rộng chặn quái từ **`TRIAL_SPAWNER` (1.21)** và **`SPAWNER_EGG`** bên cạnh `SPAWNER`.
- Hỗ trợ thu hoạch **`SWEET_BERRY_BUSH` bằng chuột phải** (`PlayerInteractEvent`), bỏ qua khi bón `BONE_MEAL` lúc cây chưa chín.
- Thêm `AfkActivityTracker` chống cộng `PLAYTIME_MINUTES` khi đứng yên AFK (`anti-exploit.ignore-afk-playtime`, `anti-exploit.afk-timeout-seconds`).

### Trải nghiệm, Đa ngôn ngữ & Vận hành
- Thêm **cooldown chống ồn âm thanh/BossBar** (`gui.progress-feedback-cooldown-ms: 750`, mốc hoàn thành luôn phát ngay) và lệnh **`/quest toggle <sound|bossbar>`** cho từng người chơi.
- Đồng bộ đầy đủ đa ngôn ngữ **Anh/Việt (`vi`/`en`)** trên cả 4 màn hình Chest GUI, `QuestFilterMode`, `QuestMenuLayout.formatDuration`, Title/BossBar, nhãn chu kỳ và tiêu đề mặc định; thay hậu tố `"xu"` hardcode bằng `economyBridge.formatMoney(...)`.
- Mở rộng `quests.yml` hỗ trợ **`objective.targets` / `#TAG`** (`#LOGS`, `#ORES`, `#PLANKS`, `#WOOL`, `#CROPS`, `#FISHES` + fallback Bukkit `Tag`) và **vật phẩm thưởng tùy chỉnh** (`material`, `amount`, `name`, `lore`, `enchantments`, `custom-model-data`), tương thích ngược với dạng `"MATERIAL:AMOUNT"`.
- Thêm xoay vòng bản sao lưu tự động (`backup.max-retained-files: 10`, `DatabaseManager.pruneOldBackups`).
- Bổ sung GitHub Actions workflow **`.github/workflows/ci.yml`** (CI tự động trên push/PR) và **`.github/workflows/release.yml`** (tự động build, test & xuất bản Release khi đẩy tag `v*.*.*`).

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
- Bộ tính phần thưởng động (`DynamicRewardCalculator`) theo độ khó, streak, permission booster (`mcquest.boost.<tier>`), diminishing returns và giới hạn trần chống lạm phát.
- Cơ chế nhận thưởng nguyên tử 2 pha (`COMPLETED -> CLAIMING -> CLAIMED`) với `reward_ledger`, khóa in-flight, kiểm tra tên người chơi chạy lệnh console và công cụ đối soát `/mcqadmin reconcile`.
- Giao diện Chest GUI 45 slot tiếng Việt chống trộm vật phẩm cùng bộ lệnh `/quest` và `/mcqadmin`.
- Lưu trữ SQLite WAL (`migration_v1.sql`) chạy ngoài main tick, hỗ trợ `/mcqadmin backup` và phục hồi.
- Soft-depend `Vault` & `PlaceholderAPI` (`%mcquest_*%`) và Public API/SPI `com.mcquest.api`.
- Bộ kiểm thử JUnit 5, `MCQuest-PaperProbe`, `scripts/paper-smoke.mjs` và cổng xác minh `scripts/verify.mjs`.
