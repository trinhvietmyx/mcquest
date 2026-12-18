# MCQuest — Hướng dẫn Cài đặt, Vận hành & Khôi phục (DEPLOYMENT)

## 1. Yêu cầu Hệ thống
- **Server:** Paper `1.21.x` (đã kiểm chứng trên Paper `1.21.11-132`).
- **Java:** JDK 21 trở lên.
- **Tùy chọn (Soft-depend):**
  - `Vault` + plugin Economy (ví dụ EssentialsX) để trao thưởng tiền.
  - `PlaceholderAPI` để hiển thị biến `%mcquest_*%` trên Scoreboard/Tab/Hologram.

## 2. Cài đặt Mới
1. Dừng server Minecraft (khuyến nghị) hoặc đặt tệp mới khi bảo trì.
2. Sao chép `MCQuest-<version>.jar` vào thư mục `plugins/`.
3. Khởi động server để plugin tự sinh:
   - `plugins/MCQuest/config.yml`
   - `plugins/MCQuest/quests.yml`
   - `plugins/MCQuest/messages_vi.yml` và `messages_en.yml`
   - `plugins/MCQuest/mcquest.db` (SQLite WAL mode)
4. Chỉnh sửa cấu hình phù hợp kinh tế server của bạn rồi chạy `/mcqadmin reload`.

## 3. Phân quyền Mặc định
- `mcquest.use` (mặc định `true`): Mở `/quest`, xem tiến độ, nhận thưởng.
- `mcquest.reroll` (mặc định `true`): Đổi mới nhiệm vụ trong giới hạn lượt chu kỳ.
- `mcquest.boost.<tier>` (mặc định `false`, cấu hình trong `config.yml`, ví dụ `mcquest.boost.vip`, `mcquest.boost.mvp`): Nhận thêm hệ số thưởng động.
- `mcquest.admin` (mặc định `op`): Toàn quyền `/mcqadmin`.

## 4. PlaceholderAPI (Khi cài PlaceholderAPI)
- `%mcquest_daily_done%` — Số nhiệm vụ hằng ngày đã hoàn thành hoặc đã nhận.
- `%mcquest_daily_total%` — Tổng số nhiệm vụ hằng ngày được giao trong chu kỳ.
- `%mcquest_weekly_done%` — Số nhiệm vụ hằng tuần đã hoàn thành hoặc đã nhận.
- `%mcquest_weekly_total%` — Tổng số nhiệm vụ hằng tuần được giao.
- `%mcquest_streak%` — Số ngày chuỗi liên tiếp hiện tại.
- `%mcquest_multiplier%` — Hệ số thưởng động tổng hiện tại (ví dụ `1.35`).
- `%mcquest_unclaimed%` — Số nhiệm vụ đã hoàn thành nhưng chưa bấm nhận thưởng.

## 5. Vận hành, Sao lưu & Khôi phục
- **Sao lưu định kỳ:** Chạy `/mcqadmin backup` (từ Console hoặc OP) để tạo bản sao SQLite nhất quán tại `plugins/MCQuest/backups/`.
- **Xử lý nhiệm vụ bị kẹt `CLAIMING` sau sự cố sập điện/crash server:**
  1. Chạy `/mcqadmin reconcile list` để xem danh sách `claim_token` bị kẹt.
  2. Kiểm tra người chơi đã nhận tiền/vật phẩm/rank hay chưa.
  3. Nếu đã nhận rồi -> chạy `/mcqadmin reconcile mark-delivered <claim_token>`.
  4. Nếu chưa nhận -> chạy `/mcqadmin reconcile retry <claim_token>` (đưa trạng thái về `COMPLETED` để người chơi nhận lại an toàn).
- **Quay lại phiên bản cũ (Rollback):** Dừng server, thay lại tệp JAR bản trước và khôi phục tệp `mcquest.db` từ bản sao lưu tương ứng trước khi nâng cấp.
