# EcoQuest — Lộ trình Thực thi (ROADMAP)

| Mốc | Sản phẩm chạy thử được | Mã yêu cầu bao phủ | Phụ thuộc | Điều kiện hoàn thành mốc (DoD) | Trạng thái |
|---|---|---|---|---|---|
| M1 | Khung Gradle + Tài liệu chuẩn + Config/Localization + SQLite WAL + Cổng xác minh + Smoke Load Paper 1.21.11 | YC-10, YC-11, PC-01, PC-03, PC-05 | Preflight đạt | `T01-01..T01-04` đạt; `verify-selftest.mjs` đạt 5/5; Paper 1.21.11 bật/tắt `EcoQuest-0.1.0.jar` sạch lỗi | Đạt |
| M2 | Public API/SPI + Chu kỳ Daily/Weekly + Streak + 7 loại nhiệm vụ Survival & Anti-Exploit | YC-01, YC-02, YC-03, YC-04, YC-07, PC-01, PC-06 | M1 | `T02-01..T02-03` đạt; toàn bộ unit tests chu kỳ/streak/objective/anti-exploit PASS | Đạt |
| M3 | Phần thưởng động + Nhận thưởng nguyên tử chống trùng + Vault/PlaceholderAPI soft-depend | YC-05, YC-08, YC-13, PC-02, PC-05 | M2 | `T03-01..T03-03` đạt; kiểm thử đa luồng double-claim & mô phỏng crash `CLAIMING` PASS | Đạt |
| M4 | Giao diện Chest GUI 45 slot tiếng Việt + Bộ lệnh `/quest` & `/eqadmin` | YC-06, YC-09, YC-12, PC-02, PC-04 | M3 | `T04-01..T04-02` đạt; kiểm thử lệnh, quyền và chặn GUI theft PASS | Đạt |
| M5 | Kiểm thử E2E trên Paper 1.21.11 thật + Visual QA + Backup/Restore + Nghiệm thu Bước 12 | Toàn bộ YC-01..YC-13, PC-01..PC-06 | M4 | `T05-01..T05-02` đạt; `verify.mjs --with-paper` trả mã 0; bản phát hành sẵn sàng chờ người dùng duyệt | Đạt |
| M6 | CR-01 (v0.2.0): Premium 54-slot Multi-View Chest GUI, `QuestIconResolver`, đầu người chơi thật, Glint, Gradient & HUD (`BossBar`/`Title`/`Sound`) | YC-09, YC-14, PC-04 | M5 | `T06-01..T06-03` đạt; toàn bộ unit tests & Paper 1.21.11 E2E (`verify.mjs --with-paper`) PASS | Đạt |
