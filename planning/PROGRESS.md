# EcoQuest — Bản bàn giao Tiến độ (PROGRESS)

- **Đường dẫn bản đồ cấu trúc và các ngoại lệ** — [STRUCTURE.md](../docs/STRUCTURE.md); ngoại lệ: tệp quy trình dùng chung ở `../VIBE-CODING-Pro.md`.
- **Phiên bản tệp hướng dẫn và mức đang dùng** — VIBE-CODING · Pro v1.3.
- **Profile chính/phụ; preflight và giới hạn môi trường** — Profile chính: `Minecraft Plugin` (Paper 1.21.11, Java 21.0.8, Gradle 9.5.0); Profile phụ: không áp dụng. Preflight đạt: Gradle cache tại `D:\DataApp\DevCache\Gradle`, server thử cô lập tại `D:\DataApp\DevCache\EcoQuest\paper-1.21.11-test`, client thử `mineflayer` tại `D:\DataApp\DevCache\EcoQuest\minecraft-client`.
- **Dự án và người dùng** — EcoQuest: plugin nhiệm vụ hằng ngày, hằng tuần và phần thưởng động cho server Minecraft Survival Việt Nam.
- **Trình độ lập trình của tôi** — Chủ sản phẩm giao quyền Auto phân tích, thiết kế, triển khai và kiểm thử toàn bộ MVP; giải thích rõ bằng tiếng Việt.
- **Mục tiêu và phạm vi bản đầu** — Xem [PROJECT.md](../docs/PROJECT.md) và [REQUIREMENTS.md](../docs/REQUIREMENTS.md) (`YC-01`..`YC-13`, `PC-01`..`PC-06`).
- **Chế độ, phạm vi được giao, bước, mốc và mã công việc hiện tại** — Chế độ `Auto`; phạm vi: toàn bộ MVP + `CR-01` (v0.2.0 Premium In-Game UI & HUD); Bước hiện tại: Bước 12 (Nghiệm thu v0.2.0, chờ duyệt phát hành); Mốc `M1`–`M6` (`T01-01`..`T06-03`) Đạt.
- **Quyết định đã chốt và lý do** — Xem `DEC-01`..`DEC-08` và `CR-01` trong [DECISIONS.md](../docs/DECISIONS.md).
- **Yêu cầu, tiêu chí và tài liệu cần mang theo** — [REQUIREMENTS.md](../docs/REQUIREMENTS.md), [ARCHITECTURE.md](../docs/ARCHITECTURE.md), [TODO.md](TODO.md), [TESTING.md](../docs/TESTING.md), [DEPLOYMENT.md](../docs/DEPLOYMENT.md).
- **Việc vừa đạt và liên kết bằng chứng kiểm thử (phiên bản/lệnh)** — Hoàn thành M6 (`CR-01`, `T06-01`..`T06-03`): `KT-01`..`KT-27` Đạt qua `.\gradlew.bat clean test jar paperTestJar`, `node scripts/verify-selftest.mjs` (5/5), `node scripts/verify.mjs --with-paper` (Paper `1.21.11-132` + `mineflayer` port `25585`).
- **Nhánh/trạng thái làm việc và điểm khôi phục gần nhất (commit hoặc bản sao)** — Nhánh Git `main`, các mốc M1..M6 đã commit cục bộ; chưa `git push` và chưa phát hành công khai.
- **Việc còn dở, giả định và trở ngại** — Không còn việc bắt buộc dở trong phạm vi v0.2.0; lưu ý cổng test mặc định của `EcoQuest` đặt ở `25585` để không đụng máy chủ Paper khác đang chạy ở `25575`.
- **Cổng xác minh hiện tại, mục bắt buộc chưa đạt và người cần xác nhận** — Cổng xác minh `scripts/verify.mjs --with-paper` Đạt (0 mục bắt buộc chưa đạt); đang chờ **Chủ sản phẩm** phê duyệt phát hành.
- **Câu hỏi hoặc hành động tiếp theo** — Xin phép phát hành phiên bản `0.2.0` (chọn đích phát hành nếu muốn xuất bản).
