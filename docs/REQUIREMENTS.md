# EcoQuest — Đặc tả Yêu cầu (Bước 3 & Bước 4)

Tất cả yêu cầu dưới đây được truy vết trực tiếp bằng mã `YC-*` / `PC-*` trong `planning/TODO.md` và `docs/TESTING.md`.

## 1. Yêu cầu Chức năng (`YC-01` .. `YC-13`)

- **YC-01 (Bắt buộc) — Cấp nhiệm vụ hằng ngày theo múi giờ cấu hình**
  - *Điều kiện ban đầu:* Người chơi đăng nhập lần đầu trong chu kỳ ngày hiện tại (tính theo `cycle.timezone`, mặc định `Asia/Ho_Chi_Minh`, và `cycle.daily-reset-hour`).
  - *Hành động:* Hệ thống chọn ngẫu nhiên có trọng số `daily-count` nhiệm vụ từ nhóm `DAILY` (mặc định 3) chưa xuất hiện trong cùng chu kỳ của người chơi.
  - *Kết quả:* Người chơi nhận đúng số lượng nhiệm vụ Daily không trùng ID; đăng nhập lại trong cùng chu kỳ giữ nguyên tiến độ.
  - *Trường hợp lỗi:* Nếu pool `DAILY` có ít nhiệm vụ hợp lệ hơn `daily-count`, hệ thống cấp tối đa số lượng hợp lệ và ghi cảnh báo rõ ở log khởi động/reload, không crash.

- **YC-02 (Bắt buộc) — Cấp nhiệm vụ hằng tuần theo múi giờ cấu hình**
  - *Điều kiện ban đầu:* Người chơi đăng nhập lần đầu trong chu kỳ tuần ISO (`YYYY-Www`) theo `cycle.timezone` và `cycle.weekly-reset-day`.
  - *Hành động:* Hệ thống chọn có trọng số `weekly-count` nhiệm vụ từ nhóm `WEEKLY` (mặc định 2) không trùng ID.
  - *Kết quả:* Tiến độ tuần được giữ nguyên xuyên qua các lần đổi ngày cho tới thời điểm sang tuần mới.
  - *Trường hợp lỗi:* Pool `WEEKLY` rỗng -> cảnh báo rõ trong log, không cấp nhiệm vụ rỗng và không ném ngoại lệ.

- **YC-03 (Bắt buộc) — Theo dõi tiến độ 7 loại nhiệm vụ Survival**
  - *Điều kiện ban đầu:* Người chơi đang có ít nhất 1 nhiệm vụ ở trạng thái `ACTIVE`.
  - *Hành động:* Thực hiện `BREAK_BLOCK`, `PLACE_BLOCK`, `KILL_MOB`, `FISH_ITEM`, `CRAFT_ITEM`, `HARVEST_CROP`, hoặc trực tuyến đủ phút cho `PLAYTIME_MINUTES`.
  - *Kết quả:* Tiến độ tăng đúng theo trọng số hành động (chặn không vượt `target`), gửi ActionBar tiến độ tiếng Việt; khi đạt `target`, chuyển sang `COMPLETED`, gửi thông báo hoàn thành và phát `QuestCompleteEvent`.
  - *Trường hợp lỗi:* Mục tiêu không khớp loại block/mob/item hoặc nhiệm vụ đã `COMPLETED`/`CLAIMING`/`CLAIMED` -> không cộng thêm tiến độ.

- **YC-04 (Bắt buộc) — Chống gian lận (Anti-Exploit)**
  - *Điều kiện ban đầu:* Người chơi đang có nhiệm vụ `BREAK_BLOCK`, `HARVEST_CROP`, `KILL_MOB` hoặc `CRAFT_ITEM`.
  - *Hành động & Kết quả:*
    1. Đặt khối rồi tự phá lại (`BREAK_BLOCK`) -> không cộng tiến độ.
    2. Phá cây trồng chưa chín (`Ageable.getAge() < getMaximumAge()`) -> không cộng tiến độ `HARVEST_CROP`.
    3. Hạ quái sinh ra từ Mob Spawner (khi bật `anti-exploit.ignore-spawner-mobs: true`) -> không cộng tiến độ `KILL_MOB`.
    4. Shift-click chế tạo nhiều vật phẩm một lần (`CRAFT_ITEM`) -> cộng đúng số lượng thực tế đã chế tạo.
  - *Trường hợp lỗi:* Nếu túi đồ đầy không thể nhận thêm sản phẩm craft khi shift-click -> số lượng cộng bằng đúng số sản phẩm thực nhận (0 nếu không chế tạo được).

- **YC-05 (Bắt buộc) — Phần thưởng động & Giới hạn chống lạm phát**
  - *Điều kiện ban đầu:* Nhiệm vụ chuyển sang `COMPLETED`.
  - *Hành động:* Tính phần thưởng động gồm tiền (Vault nếu có), danh sách vật phẩm và lệnh console.
  - *Kết quả:*
    $$\text{Hệ số tổng} = \min\Big(\text{maxTotalMultiplier},\; M_{\text{difficulty}} \times M_{\text{streak}} \times M_{\text{booster}} \times M_{\text{diminishing}}\Big)$$
    Mỗi khoản thưởng cuối cùng được tính theo khoảng `min..max` nhân với hệ số tổng (làm tròn tiền theo cấu hình).
  - *Trường hợp lỗi:* Quyền `ecoquest.boost.<tier>` cấu hình sai số âm -> bỏ qua tier lỗi, cảnh báo log, fallback hệ số `1.0`.

- **YC-06 (Bắt buộc) — Đổi mới nhiệm vụ (`Reroll`)**
  - *Điều kiện ban đầu:* Người chơi có quyền `ecoquest.reroll` và số lượt reroll còn lại trong chu kỳ > 0.
  - *Hành động:* Dùng `/quest reroll <daily|weekly>` hoặc bấm nút Đổi mới trong GUI.
  - *Kết quả:* Toàn bộ nhiệm vụ đang ở trạng thái `ACTIVE` trong chu kỳ đó được thay bằng nhiệm vụ mới không trùng ID đã có trong chu kỳ, trừ đi 1 lượt reroll. Nhiệm vụ `COMPLETED`/`CLAIMING`/`CLAIMED` được giữ nguyên.
  - *Trường hợp lỗi:* Hết lượt reroll hoặc không còn nhiệm vụ `ACTIVE` nào -> từ chối thao tác, gửi thông báo tiếng Việt rõ lý do, không trừ lượt.

- **YC-07 (Bắt buộc) — Chuỗi ngày (`Streak`)**
  - *Điều kiện ban đầu:* Người chơi hoàn thành đủ `streak.required-daily-completions` (mặc định 1) nhiệm vụ Daily trong một chu kỳ ngày.
  - *Hành động:* Ghi nhận chu kỳ hoàn thành gần nhất (`last_completed_daily_cycle`).
  - *Kết quả:* Nếu chu kỳ liền trước cũng đã hoàn thành streak -> tăng `streak_count` lên 1 (tối đa 1 lần mỗi chu kỳ ngày); nếu đứt chuỗi > 1 ngày -> đặt lại `streak_count = 1`.
  - *Trường hợp lỗi:* Hoàn thành thêm nhiệm vụ ngày thứ 2, 3 trong cùng ngày -> không tăng trùng streak trong cùng ngày.

- **YC-08 (Bắt buộc) — Nhận thưởng nguyên tử & Chống trùng thưởng**
  - *Điều kiện ban đầu:* Nhiệm vụ đang ở trạng thái `COMPLETED`.
  - *Hành động:* Người chơi bấm nhận trong GUI hoặc chạy `/quest claim [id]`.
  - *Kết quả:* Hệ thống khóa in-flight theo `(uuid, questRowId)`, chuyển trạng thái nguyên tử `COMPLETED -> CLAIMING` kèm `claim_token` trong SQLite, cấp thưởng trên main thread, ghi sổ `reward_ledger` với trạng thái `DELIVERED`, rồi cập nhật `CLAIMED`.
  - *Trường hợp lỗi:*
    - Click đúp đồng thời -> lượt thứ 2 bị chặn ngay lập tức, tổng phần thưởng cấp chỉ đúng 1 lần.
    - Crash/tắt server khi đang ở `CLAIMING` -> lần khởi động/đăng nhập sau giữ nguyên trạng thái `CLAIMING` (tuyệt đối không tự chạy lại lệnh console mù quáng) và hiển thị cảnh báo để admin xử lý qua `/eqadmin reconcile`.

- **YC-09 (Bắt buộc) — Giao diện Chest GUI tiếng Việt đa màn hình (`/quest`)**
  - *Điều kiện ban đầu:* Người chơi có quyền `ecoquest.use` (mặc định `true`).
  - *Hành động:* Gõ `/quest` (hoặc `/eq`, `/nhiemvu`) và tương tác các tab/nút điều hướng.
  - *Kết quả:* Mở Chest GUI 54 slot (`OVERVIEW`) khớp phác thảo mục 3 bên dưới với đầu người chơi thật (`PLAYER_HEAD`), icon phù hợp từng mục tiêu (`QuestIconResolver`), hiệu ứng phát sáng Glint cho nhiệm vụ đã hoàn thành, tiêu đề & thanh tiến độ Gradient MiniMessage, bộ lọc trạng thái (`ALL`/`ACTIVE`/`COMPLETED`), cùng 3 màn hình phụ: `STREAK_ROADMAP` (54 slot), `MULTIPLIER_BREAKDOWN` (54 slot) và `CONFIRM_REROLL` (27 slot xác nhận đổi mới).
  - *Trường hợp lỗi:* Mọi thao tác kéo/lấy/shift-click/bấm phím số/swap offhand trên tất cả màn hình GUI đều bị hủy sự kiện hoàn toàn, không thể lấy vật phẩm trang trí ra ngoài.

- **YC-14 (Bắt buộc) — Phản hồi HUD & Âm thanh tương tác**
  - *Điều kiện ban đầu:* Người chơi tiến độ nhiệm vụ, hoàn thành nhiệm vụ, nhận thưởng, đổi mới hoặc thao tác GUI.
  - *Hành động:* Hệ thống đọc `gui.sounds-enabled`, `gui.bossbar-enabled`, `gui.bossbar-duration-seconds`, `gui.title-on-complete` (mặc định tương thích ngược nếu thiếu trong `config.yml` cũ).
  - *Kết quả:* Hiển thị Adventure `BossBar` tiến độ tự ẩn sau N giây (đổi màu `BLUE` < 50%, `YELLOW` < 100%, `GREEN` == 100%), `Title` chúc mừng khi hoàn thành nhiệm vụ, và phát `Sound` phản hồi rõ ràng cho các thao tác click/đóng/từ chối/reroll/claim.
  - *Trường hợp lỗi:* Khi người chơi thoát server hoặc plugin tắt (`onDisable`), toàn bộ `BossBar` và tác vụ hẹn giờ tự ẩn phải được giải phóng sạch, không rò rỉ.

- **YC-10 (Bắt buộc) — Lưu trữ SQLite, Migration & Sao lưu**
  - *Điều kiện ban đầu:* Plugin khởi động lần đầu hoặc nâng cấp schema.
  - *Hành động:* Kết nối SQLite chế độ WAL, chạy `SchemaMigrator` (idempotent theo `schema_migrations`), lưu mọi cập nhật dữ liệu ngoài main tick.
  - *Kết quả:* Dữ liệu bền vững qua restart server; `/eqadmin backup` tạo bản sao DB an toàn bằng SQLite `VACUUM INTO` / copy nhất quán.
  - *Trường hợp lỗi:* Thư mục DB chưa tồn tại -> tự động tạo; nếu tệp cấu hình/backup lỗi quyền ghi -> báo lỗi tiếng Việt rõ cho admin và ghi stacktrace vào log.

- **YC-11 (Bắt buộc) — Cấu hình dễ dùng & Reload nóng**
  - *Điều kiện ban đầu:* Quản trị viên chỉnh `config.yml`, `quests.yml`, `messages_vi.yml`, `messages_en.yml`.
  - *Hành động:* Chạy `/eqadmin reload`.
  - *Kết quả:* Nạp lại và kiểm tra hợp lệ toàn bộ cấu hình; nếu hợp lệ thì áp dụng ngay không cần restart server.
  - *Trường hợp lỗi:* Nếu YAML sai cú pháp hoặc thiếu trường bắt buộc -> giữ nguyên bản cấu hình đang chạy an toàn, liệt kê rõ key lỗi cho người chạy lệnh.

- **YC-12 (Bắt buộc) — Bộ lệnh quản trị `/eqadmin`**
  - *Điều kiện ban đầu:* Người gửi lệnh có quyền `ecoquest.admin` (hoặc là Console).
  - *Hành động:* Gọi `/eqadmin reload`, `reset <player> <daily|weekly|all>`, `progress <player> <questId> <amount>`, `debug <player>`, `backup`, `reconcile <list|mark-delivered|retry> [token]`.
  - *Kết quả:* Thực thi đúng tác vụ và phản hồi rõ ràng; người chơi không có quyền `ecoquest.admin` bị từ chối ngay.

- **YC-13 (Bắt buộc) — Tích hợp mềm Vault & PlaceholderAPI**
  - *Điều kiện ban đầu:* Server có hoặc không có plugin Vault / PlaceholderAPI.
  - *Hành động:* Plugin khởi động và phục vụ yêu cầu thưởng tiền / phân giải placeholder.
  - *Kết quả:* Nếu có Vault -> cộng tiền qua Economy provider; nếu thiếu Vault -> tự chuyển sang `NoOpEconomyBridge` (không lỗi `ClassNotFoundException`) và cảnh báo rõ nếu có reward tiền. Nếu có PlaceholderAPI -> đăng ký expansion `ecoquest` với đủ 7 placeholder: `daily_done`, `daily_total`, `weekly_done`, `weekly_total`, `streak`, `multiplier`, `unclaimed`.

## 2. Yêu cầu Phi chức năng (`PC-01` .. `PC-06`)

- **PC-01 (Bắt buộc) — Hiệu năng & Luồng Paper:** Không thực hiện truy vấn SQLite đồng bộ trong các listener sự kiện gameplay thường xuyên; dùng async DB executor cho mọi tác vụ ghi bền vững; mọi API Bukkit (GUI, inventory, dispatchCommand, Vault deposit) chạy đúng trên main thread; `onDisable` đợi xả hàng đợi tối đa 5 giây trước khi đóng kết nối.
- **PC-02 (Bắt buộc) — Bảo mật & Toàn vẹn:** Kiểm tra quyền tại nơi thực thi lệnh/GUI; tên người chơi truyền vào lệnh console phải khớp `^[A-Za-z0-9_]{1,16}$`; chặn hoàn toàn GUI theft; không lưu hay in bí mật vào log.
- **PC-03 (Bắt buộc) — Tương thích & Đóng gói:** Biên dịch với Java 21, nhắm Paper `1.21.11-R0.1-SNAPSHOT` (`api-version: '1.21'`), đóng gói thành JAR sạch không chứa class rác, khởi động sạch lỗi trên Paper 1.21.11 thật.
- **PC-04 (Bắt buộc) — Bản địa hóa & UX:** Mặc định tiếng Việt đầy đủ (`messages_vi.yml`, `quests.yml`), hỗ trợ chuyển sang `messages_en.yml`, đạt Visual QA trên Chest GUI 45 slot.
- **PC-05 (Bắt buộc) — Khả năng phục hồi:** SQLite WAL + `busy_timeout=5000`; migration lặp lại không lỗi; sao lưu/khôi phục nguyên vẹn dữ liệu qua restart; xử lý an toàn trạng thái `CLAIMING`.
- **PC-06 (Bắt buộc) — Mở rộng & Thương mại hóa:** Cung cấp gói `com.ecoquest.api` ổn định (`EcoQuestAPI`, `EcoQuestProvider`, `ObjectiveHandler`, `RewardProvider`, custom events) và tách `QuestRepository` để dễ thêm backend MySQL/MariaDB ở bản thương mại.

## 3. Phác thảo Giao diện Chest GUI Đa Màn Hình (CR-01 · v0.2.0)

Tiêu đề mặc định: `<gradient:#10b981:#f59e0b><bold>✦ EcoQuest</bold></gradient> <dark_gray>┃</dark_gray> <gray>Nhiệm Vụ Survival</gray>`

### Màn hình `OVERVIEW` (54 slot — 6 hàng × 9 cột)
```text
Hàng 0: [ # ] [ # ] [ # ] [Streak] [Hồ Sơ] [Hệ Số] [ # ] [ # ] [ # ]
Hàng 1: [TagD] [D-1] [D-2] [ D-3 ] [ D-4 ] [ D-5 ] [D-6] [D-7] [ # ]
Hàng 2: [ # ] [ # ] [ # ] [  #  ] [  #  ] [  #  ] [ # ] [ # ] [ # ]
Hàng 3: [TagW] [W-1] [W-2] [ W-3 ] [ W-4 ] [ W-5 ] [W-6] [W-7] [ # ]
Hàng 4: [ # ] [ # ] [ # ] [  #  ] [  #  ] [  #  ] [ # ] [ # ] [ # ]
Hàng 5: [Lọc] [ # ] [RerD] [ # ] [Nhận Tất] [ # ] [RerW] [ # ] [Đóng]
```
- **Slot 3:** Mở màn hình `STREAK_ROADMAP`. **Slot 4:** Đầu người chơi thật (`PLAYER_HEAD`) hiển thị Streak, hệ số thưởng và đếm ngược reset. **Slot 5:** Mở màn hình `MULTIPLIER_BREAKDOWN`.
- **Slot 9 / 10..16:** Nhiệm vụ Hằng ngày. **Slot 27 / 28..34:** Nhiệm vụ Hằng tuần (icon theo loại mục tiêu, hiệu ứng Glint khi `COMPLETED`).
- **Slot 45:** Bộ lọc (`Tất cả` / `Đang làm` / `Chờ nhận`). **Slot 47/51:** Mở `CONFIRM_REROLL_DAILY` / `CONFIRM_REROLL_WEEKLY`. **Slot 49:** Nhận tất cả. **Slot 53:** Đóng menu.

### Màn hình phụ
- **`STREAK_ROADMAP` (54 slot):** 7 mốc ngày liên tiếp tại slot `19..25`, nút Quay lại slot `49`.
- **`MULTIPLIER_BREAKDOWN` (54 slot):** 4 thẻ phân tích tại slot `19` (Độ khó), `21` (Streak), `23` (Booster quyền), `25` (Chống lạm phát/trần), đèn `BEACON` tổng hợp slot `40`, nút Quay lại slot `49`.
- **`CONFIRM_REROLL_DAILY` / `CONFIRM_REROLL_WEEKLY` (27 slot):** Xác nhận slot `11`, thông tin slot `13`, hủy bỏ slot `15`.

## 4. Thẩm định Đặc tả (Bước 4)

1. **Mâu thuẫn có thể xảy ra:** Nếu người chơi để đầy túi đồ và nhận thưởng có vật phẩm, cấp tiền trước rồi rơi vật phẩm hay từ chối cả hai?
   - *Chốt:* Hỗ trợ `reward.full-inventory-policy` (`DROP` mặc định cho Survival để nhận mượt mà bằng cách rơi vật phẩm có chủ/gửi thông báo ngay dưới chân, hoặc `REQUIRE_SPACE` từ chối trước khi ghi trạng thái `CLAIMING`).
2. **Trường hợp biên `CLAIMING` khi tắt server đột ngột:** Nếu tự động retry lệnh console sau crash có nguy cơ cấp trùng item/rank qua console.
   - *Chốt:* Ghi nhận `CLAIMING` với `claim_token` và bảng `reward_ledger`; khi server khởi động lại, giữ nguyên `CLAIMING`, thông báo cho người chơi biết đang chờ admin đối soát bằng `/eqadmin reconcile`.
3. **Lạm phát khi ghép nhiều booster (Streak + VIP + Difficulty):**
   - *Chốt:* Luôn áp dụng trần `rewards.max-total-multiplier` (mặc định `3.0`) và hệ số giảm dần theo số nhiệm vụ đã nhận trong chu kỳ (`diminishing-returns`).
