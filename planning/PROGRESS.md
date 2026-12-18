# EcoQuest — Bản bàn giao Tiến độ (PROGRESS)

- **Đường dẫn bản đồ cấu trúc và các ngoại lệ** — [STRUCTURE.md](../docs/STRUCTURE.md); ngoại lệ: tệp quy trình dùng chung ở `../VIBE-CODING-Pro.md`.
- **Phiên bản tệp hướng dẫn và mức đang dùng** — VIBE-CODING · Pro v1.3.
- **Profile chính/phụ; preflight và giới hạn môi trường** — Profile chính: `Minecraft Plugin` (Paper 1.21.11, Java 21.0.8, Gradle 9.5.0); Profile phụ: không áp dụng. Preflight đạt: Gradle cache dùng `D:\DataApp\DevCache\Gradle`, server thử cô lập dùng `D:\DataApp\DevCache\EcoQuest\paper-1.21.11-test`, Maven repos HTTP 200.
- **Dự án và người dùng** — EcoQuest: plugin nhiệm vụ hằng ngày, hằng tuần và phần thưởng động cho server Minecraft Survival Việt Nam.
- **Trình độ lập trình của tôi** — Chủ sản phẩm giao quyền Auto phân tích, thiết kế, triển khai và kiểm thử toàn bộ MVP; giải thích rõ bằng tiếng Việt.
- **Mục tiêu và phạm vi bản đầu** — Xem [PROJECT.md](../docs/PROJECT.md) và [REQUIREMENTS.md](../docs/REQUIREMENTS.md) (`YC-01`..`YC-13`, `PC-01`..`PC-06`).
- **Chế độ, phạm vi được giao, bước, mốc và mã công việc hiện tại** — Chế độ `Auto`; phạm vi: toàn bộ MVP (dừng ở cổng nghiệm thu Bước 12, không phát hành công khai); Bước hiện tại: Bước 8–10, vừa hoàn thành Mốc `M1`, chuyển sang Mốc `M2` (`T02-01`).
- **Quyết định đã chốt và lý do** — Xem `DEC-01`..`DEC-08` trong [DECISIONS.md](../docs/DECISIONS.md).
- **Yêu cầu, tiêu chí và tài liệu cần mang theo** — [REQUIREMENTS.md](../docs/REQUIREMENTS.md), [ARCHITECTURE.md](../docs/ARCHITECTURE.md), [TODO.md](TODO.md), [TESTING.md](../docs/TESTING.md).
- **Việc vừa đạt và liên kết bằng chứng kiểm thử (phiên bản/lệnh)** — M1 (`T01-01`..`T01-04`): `KT-01`..`KT-07` Đạt (`.\gradlew.bat test jar`, `node scripts/verify-selftest.mjs` 5/5, Paper `1.21.11-132` smoke load sạch lỗi).
- **Nhánh/trạng thái làm việc và điểm khôi phục gần nhất (commit hoặc bản sao)** — Nhánh Git `main`, chuẩn bị commit mốc M1.
- **Việc còn dở, giả định và trở ngại** — Triển khai M2 (`T02-01`..`T02-03`) → M5.
- **Cổng xác minh hiện tại, mục bắt buộc chưa đạt và người cần xác nhận** — `verify-selftest.mjs` 5/5 Đạt; cổng tổng thể đang chạy kiểm tra M1 và mở tiếp qua M2–M5.
- **Câu hỏi hoặc hành động tiếp theo** — Triển khai `T02-01` (Public API/SPI), `T02-02` (`CycleClock`, `StreakService`, `QuestAssignmentService`), `T02-03` (`QuestProgressService` + 7 Objective Listeners).
