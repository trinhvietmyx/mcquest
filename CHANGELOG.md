# Changelog — MCQuest

Tất cả thay đổi đáng chú ý của dự án được ghi theo chuẩn SemVer.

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
