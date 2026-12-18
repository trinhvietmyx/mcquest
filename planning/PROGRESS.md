# MCQuest — Bản bàn giao Tiến độ (PROGRESS)

- **Đường dẫn bản đồ cấu trúc và các ngoại lệ** — [STRUCTURE.md](../docs/STRUCTURE.md); ngoại lệ: tệp quy trình dùng chung ở `../VIBE-CODING-Pro.md`.
- **Phiên bản tệp hướng dẫn và mức đang dùng** — VIBE-CODING · Pro v1.3.
- **Profile chính/phụ; preflight và giới hạn môi trường** — Profile chính: `Minecraft Plugin` (Paper 1.21.11, Java 21.0.8, Gradle 9.5.0); Profile phụ: không áp dụng. Preflight đạt: Gradle cache tại `.gradle-user-home`, server thử cô lập tại `.cache/paper-smoke/paper-1.21.11-test`, client thử `mineflayer` tại `.cache/paper-smoke\minecraft-client`.
- **Dự án và người dùng** — MCQuest: plugin nhiệm vụ hằng ngày, hằng tuần và phần thưởng động cho server Minecraft Survival Việt Nam.
- **Trình độ lập trình của tôi** — Chủ sản phẩm giao quyền Auto phân tích, thiết kế, triển khai và kiểm thử toàn bộ MVP; giải thích rõ bằng tiếng Việt.
- **Mục tiêu và phạm vi bản đầu** — Xem [PROJECT.md](../docs/PROJECT.md) và [REQUIREMENTS.md](../docs/REQUIREMENTS.md) (`YC-01`..`YC-13`, `PC-01`..`PC-06`).
- **Chế độ, phạm vi được giao, bước, mốc và mã công việc hiện tại** — Chế độ `Auto`; phạm vi: toàn bộ MVP + `CR-01` (v0.2.0 Premium In-Game UI & HUD) + `CR-02` (đổi tên `MCQuest` / `mcquest` & đẩy lên GitHub `https://github.com/trinhvietmyx/mcquest.git`).
- **Quyết định đã chốt và lý do** — Xem `DEC-01`..`DEC-08`, `CR-01` và `CR-02` trong [DECISIONS.md](../docs/DECISIONS.md).
- **Yêu cầu, tiêu chí và tài liệu cần mang theo** — [REQUIREMENTS.md](../docs/REQUIREMENTS.md), [ARCHITECTURE.md](../docs/ARCHITECTURE.md), [TODO.md](TODO.md), [TESTING.md](../docs/TESTING.md), [DEPLOYMENT.md](../docs/DEPLOYMENT.md).
- **Việc vừa đạt và liên kết bằng chứng kiểm thử (phiên bản/lệnh)** — Hoàn thành `CR-02` (đổi tên `mcquest`) và xác minh lại `.\gradlew.bat clean test jar paperTestJar`, `node scripts/verify-selftest.mjs` (5/5), `node scripts/verify.mjs --with-paper` (Paper `1.21.11-132` + `mineflayer` port `25585`).
- **Nhánh/trạng thái làm việc và điểm khôi phục gần nhất (commit hoặc bản sao)** — Nhánh Git `main`, đẩy lên `origin` (`https://github.com/trinhvietmyx/mcquest.git`).
- **Việc còn dở, giả định và trở ngại** — Không còn việc bắt buộc dở trong phạm vi v0.2.0; lưu ý cổng test mặc định của `MCQuest` đặt ở `25585` để không đụng máy chủ Paper khác đang chạy ở `25575`.
- **Cổng xác minh hiện tại, mục bắt buộc chưa đạt và người cần xác nhận** — Cổng xác minh `scripts/verify.mjs --with-paper` Đạt (0 mục bắt buộc chưa đạt).
- **Câu hỏi hoặc hành động tiếp theo** — Sẵn sàng bảo trì (Bước 13) hoặc phát triển tính năng v1.1 theo yêu cầu mới.
