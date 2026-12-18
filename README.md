# MCQuest

Plugin **MCQuest** dành cho máy chủ **Paper 1.21.x** (Java 21), cung cấp hệ thống **nhiệm vụ hằng ngày, hằng tuần và phần thưởng động** tối ưu cho các server **Minecraft Survival Việt Nam**.

## Tính năng nổi bật (v0.2.0)
- **Chu kỳ Daily / Weekly chuẩn múi giờ Việt Nam (`Asia/Ho_Chi_Minh`):** Tự động làm mới theo giờ/thứ cấu hình, phân bổ nhiệm vụ ngẫu nhiên có trọng số không trùng ID.
- **7 loại nhiệm vụ Survival + Chống gian lận:**
  - `BREAK_BLOCK` (chặn phá lại khối vừa tự đặt bằng `PlacedBlockTracker` giới hạn LRU)
  - `PLACE_BLOCK`
  - `KILL_MOB` (tùy chọn bỏ qua quái sinh từ Mob Spawner qua PDC)
  - `FISH_ITEM`
  - `CRAFT_ITEM` (tính chính xác số lượng khi shift-click và giới hạn ô trống)
  - `HARVEST_CROP` (kiểm tra cây trồng chín `Ageable.getAge() >= getMaximumAge()`)
  - `PLAYTIME_MINUTES`
- **Phần thưởng động & Chống lạm phát:** Tự động nhân theo độ khó (`EASY`/`MEDIUM`/`HARD`), chuỗi ngày (`Streak`), booster quyền (`mcquest.boost.<tier>`), hệ số giảm dần theo số lần nhận trong chu kỳ và trần `max-total-multiplier`.
- **Nhận thưởng nguyên tử chống trùng thưởng:** Giao dịch 2 pha `COMPLETED -> CLAIMING -> CLAIMED` kèm khóa in-flight, sổ cái `reward_ledger` và đối soát an toàn sau sự cố (`/mcqadmin reconcile`).
- **Giao diện Premium Chest GUI 54 slot đa màn hình (`OVERVIEW`, `STREAK_ROADMAP`, `MULTIPLIER_BREAKDOWN`, `CONFIRM_REROLL`):** Đầu người chơi thật (`PLAYER_HEAD`), icon theo từng mục tiêu (`QuestIconResolver`), hiệu ứng Glint, tiêu đề & thanh tiến độ Gradient MiniMessage, bộ lọc trạng thái (`Tất cả`/`Đang làm`/`Chờ nhận`), và chặn tuyệt đối lấy/kéo vật phẩm.
- **Phản hồi HUD & Âm thanh (`QuestFeedbackService`):** `BossBar` tiến độ tự ẩn đổi màu theo %, `Title` chúc mừng khi hoàn thành và `Sound` tương tác mượt mà (tùy chọn bật/tắt trong `config.yml`).
- **Dễ cấu hình & Vận hành:** `config.yml`, `quests.yml`, `messages_vi.yml`, `messages_en.yml`; nạp lại nóng an toàn (`/mcqadmin reload`), sao lưu SQLite WAL (`/mcqadmin backup`), tích hợp mềm `Vault` & `PlaceholderAPI`.
- **Public API / SPI (`com.mcquest.api`):** Sẵn sàng mở rộng mục tiêu (`ObjectiveHandler`), nguồn thưởng (`RewardProvider`) và sự kiện Bukkit (`QuestProgressEvent`, `QuestCompleteEvent`, `QuestRewardClaimEvent`).

## Yêu cầu hệ thống
- Paper `1.21.x` (đã kiểm chứng trên Paper `1.21.11-132`)
- Java 21 LTS
- Tùy chọn: `Vault` + plugin Economy, `PlaceholderAPI`

## Cài đặt nhanh
1. Sao chép `MCQuest-0.2.0.jar` vào thư mục `plugins/` của Paper server.
2. Khởi động server để sinh `config.yml`, `quests.yml`, `messages_vi.yml`, `messages_en.yml` và `mcquest.db`.
3. Tùy chỉnh cấu hình theo kinh tế server và chạy `/mcqadmin reload`.

Xem hướng dẫn vận hành, sao lưu và đối soát chi tiết tại [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

## Lệnh & Phân quyền

| Lệnh | Quyền | Mô tả |
|---|---|---|
| `/quest` (`/mcq`, `/mcquest`, `/nhiemvu`) | `mcquest.use` | Mở Chest GUI nhiệm vụ |
| `/quest claim [id]` | `mcquest.use` | Nhận thưởng 1 nhiệm vụ hoặc tất cả nhiệm vụ đã xong |
| `/quest info` / `streak` | `mcquest.use` | Xem tiến độ và chuỗi ngày hiện tại |
| `/quest reroll <daily\|weekly>` | `mcquest.reroll` | Đổi mới nhiệm vụ đang làm trong giới hạn lượt |
| `/mcqadmin reload` | `mcquest.admin` | Nạp lại cấu hình nóng an toàn |
| `/mcqadmin reset <player> <daily\|weekly\|all>` | `mcquest.admin` | Đặt lại nhiệm vụ theo chu kỳ |
| `/mcqadmin progress <player> <questId> <amount>` | `mcquest.admin` | Cộng tiến độ trực tiếp |
| `/mcqadmin debug <player>` | `mcquest.admin` | Xem trạng thái hồ sơ & nhiệm vụ |
| `/mcqadmin backup` | `mcquest.admin` | Sao lưu SQLite an toàn |
| `/mcqadmin reconcile <list\|mark-delivered\|retry> [token]` | `mcquest.admin` | Đối soát giao dịch `CLAIMING` |

## Xây dựng & Kiểm thử (Dành cho lập trình viên)

```powershell
$env:GRADLE_USER_HOME = Join-Path (Get-Location) '.gradle-user-home'
.\gradlew.bat clean test jar paperTestJar --no-daemon
node scripts/verify-selftest.mjs
node scripts/verify.mjs --with-paper
```
