# EcoQuest — Bản bàn giao Tiến độ (PROGRESS)

- **Đường dẫn bản đồ cấu trúc và các ngoại lệ** — [STRUCTURE.md](../docs/STRUCTURE.md); ngoại lệ: tệp quy trình dùng chung ở `../VIBE-CODING-Pro.md`.
- **Phiên bản tệp hướng dẫn và mức đang dùng** — VIBE-CODING · Pro v1.3.
- **Profile chính/phụ; preflight và giới hạn môi trường** — Profile chính: `Minecraft Plugin` (Paper 1.21.11, Java 21.0.8, Gradle 9.5.0); Profile phụ: không áp dụng. Preflight đạt: Gradle cache dùng `D:\DataApp\DevCache\Gradle`, server thử cô lập dùng `D:\DataApp\DevCache\EcoQuest\paper-1.21.11-test`, Maven repos HTTP 200.
- **Dự án và người dùng** — EcoQuest: plugin nhiệm vụ hằng ngày, hằng tuần và phần thưởng động cho server Minecraft Survival Việt Nam.
- **Trình độ lập trình của tôi** — Chủ sản phẩm giao quyền Auto phân tích, thiết kế, triển khai và kiểm thử toàn bộ MVP; giải thích rõ bằng tiếng Việt.
- **Mục tiêu và phạm vi bản đầu** — Xem [PROJECT.md](../docs/PROJECT.md) và [REQUIREMENTS.md](../docs/REQUIREMENTS.md) (`YC-01`..`YC-13`, `PC-01`..`PC-06`).
- **Chế độ, phạm vi được giao, bước, mốc và mã công việc hiện tại** — Chế độ `Auto`; phạm vi: toàn bộ MVP (dừng ở cổng nghiệm thu Bước 12, không phát hành công khai); Bước hiện tại: Bước 8–10, vừa hoàn thành Mốc `M2`, chuyển sang Mốc `M3` (`T03-01`).
- **Quyết định đã chốt và lý do** — Xem `DEC-01`..`DEC-08` trong [DECISIONS.md](../docs/DECISIONS.md).
- **Yêu cầu, tiêu chí và tài liệu cần mang theo** — [REQUIREMENTS.md](../docs/REQUIREMENTS.md), [ARCHITECTURE.md](../docs/ARCHITECTURE.md), [TODO.md](TODO.md), [TESTING.md](../docs/TESTING.md).
- **Việc vừa đạt và liên kết bằng chứng kiểm thử (phiên bản/lệnh)** — M2 (`T02-01`..`T02-03`): `KT-08`..`KT-13` Đạt (`.\gradlew.bat test jar --no-daemon` PASS, `BUILD SUCCESSFUL`).
- **Nhánh/trạng thái làm việc và điểm khôi phục gần nhất (commit hoặc bản sao)** — Nhánh Git `main`, commit `1c483e8` (M1), chuẩn bị commit M2.
- **Việc còn dở, giả định và trở ngại** — Triển khai M3 (`T03-01`..`T03-03`) → M5.
- **Cổng xác minh hiện tại, mục bắt buộc chưa đạt và người cần xác nhận** — Cổng tổng thể chờ M3–M5.
- **Câu hỏi hoặc hành động tiếp theo** — Triển khai `DynamicRewardCalculator`, `RewardClaimService` (chống trùng thưởng 2 pha), và cầu nối soft-depend Vault/PlaceholderAPI.
