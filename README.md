[![MCQuest v0.2.0](https://img.shields.io/badge/MCQuest_v0.2.0-10b981?style=flat-square&logo=modrinth&logoColor=white)](CHANGELOG.md)
[![Paper 1.21.x](https://img.shields.io/badge/Paper_1.21.x-2563eb?style=flat-square&logo=spigotmc&logoColor=white)](https://papermc.io/)
[![Java 21](https://img.shields.io/badge/Java_21-b45309?style=flat-square&logo=openjdk&logoColor=white)](https://adoptium.net/)
[![Last Commit](https://img.shields.io/github/last-commit/trinhvietmyx/mcquest?style=flat-square&color=10b981)](https://github.com/trinhvietmyx/mcquest/commits/main)
[![Repo Size](https://img.shields.io/github/repo-size/trinhvietmyx/mcquest?style=flat-square&color=3b82f6)](https://github.com/trinhvietmyx/mcquest)
[![Paper E2E Verified](https://img.shields.io/badge/Paper_E2E-Verified-059669?style=flat-square&logo=testinglibrary&logoColor=white)](docs/TESTING.md)

![MCQuest Banner](assets/banner.jpg)

# MCQuest

**MCQuest** là gì?

* Là plugin nhiệm vụ hằng ngày, hằng tuần và phần thưởng động dành cho server Minecraft Survival chạy **Paper 1.21+**.
* Có giao diện **Chest GUI 54 slot đa màn hình** tiếng Việt (`OVERVIEW`, `STREAK_ROADMAP`, `MULTIPLIER_BREAKDOWN`, `CONFIRM_REROLL`) kèm **BossBar**, **Title** và **Sound** phản hồi.
* Theo dõi **7 loại mục tiêu Survival** (`BREAK_BLOCK`, `PLACE_BLOCK`, `KILL_MOB`, `FISH_ITEM`, `CRAFT_ITEM`, `HARVEST_CROP`, `PLAYTIME_MINUTES`) có chống gian lận đặt-rồi-đào, cây chưa chín, quái Spawner và shift-click craft.
* Áp dụng **phần thưởng động** có trần chống lạm phát và giao dịch **nhận thưởng 2 pha** chống trùng thưởng, lưu trữ bất đồng bộ bằng **SQLite WAL** ngoài main tick.
* Tương thích mềm với **Vault** và **PlaceholderAPI** (`%mcquest_*%`), đồng thời mở sẵn Public API/SPI tại `com.mcquest.api` để mở rộng.

***

## Tải xuống & Cài đặt

Tải gói `MCQuest-0.2.0.jar` tại mục **[Releases](https://github.com/trinhvietmyx/mcquest/releases)** (hoặc tự biên dịch ở phần bên dưới).

1. Yêu cầu **Paper `1.21.x`** và **Java 21 LTS** (*tùy chọn:* `Vault`, `PlaceholderAPI`).
2. Chép `MCQuest-0.2.0.jar` vào thư mục `plugins/` và khởi động server để tự sinh `config.yml`, `quests.yml`, `messages_vi.yml`, `messages_en.yml` và `mcquest.db`.
3. Chỉnh sửa cấu hình theo kinh tế server và chạy `/mcqadmin reload`.

## Tài liệu

Toàn bộ hướng dẫn chi tiết được tổ chức gọn trong thư mục `docs/`:

* **[Triển khai & Vận hành](docs/DEPLOYMENT.md)** — cài đặt, phân quyền, lệnh `/quest` & `/mcqadmin`, PlaceholderAPI, sao lưu và đối soát giao dịch `CLAIMING`.
* **[Đặc tả & Giao diện](docs/REQUIREMENTS.md)** — toàn bộ yêu cầu `YC-01..YC-14`, `PC-01..PC-06` và bố cục 4 màn hình Chest GUI.
* **[Kiến trúc & API](docs/ARCHITECTURE.md)** — phân lớp, threading model, lược đồ SQLite v1 và ranh giới `com.mcquest.api`.
* **[Kiểm thử](docs/TESTING.md)** — chiến lược và bằng chứng kiểm thử (`KT-01..KT-27`) trên Paper `1.21.11-132`.
* **[Changelog](CHANGELOG.md)** — lịch sử thay đổi theo chuẩn SemVer (`0.1.0` → `0.2.0`).

## Công nghệ

<p>
  <img src="https://img.shields.io/badge/Java_21-b45309?style=flat-square&logo=openjdk&logoColor=white" height="28" alt="Java 21" />
  <img src="https://img.shields.io/badge/Paper_1.21.x-2563eb?style=flat-square&logo=spigotmc&logoColor=white" height="28" alt="Paper 1.21.x" />
  <img src="https://img.shields.io/badge/Gradle-02303A?style=flat-square&logo=gradle&logoColor=white" height="28" alt="Gradle" />
  <img src="https://img.shields.io/badge/Kotlin_DSL-7F52FF?style=flat-square&logo=kotlin&logoColor=white" height="28" alt="Kotlin DSL" />
  <img src="https://img.shields.io/badge/SQLite-003B57?style=flat-square&logo=sqlite&logoColor=white" height="28" alt="SQLite" />
  <img src="https://img.shields.io/badge/YAML-CB171E?style=flat-square&logo=yaml&logoColor=white" height="28" alt="YAML" />
  <br />
  <img src="https://img.shields.io/badge/JUnit_5-25A162?style=flat-square&logo=junit5&logoColor=white" height="28" alt="JUnit 5" />
  <img src="https://img.shields.io/badge/Node.js-339933?style=flat-square&logo=nodedotjs&logoColor=white" height="28" alt="Node.js" />
  <img src="https://img.shields.io/badge/Vault-d97706?style=flat-square&logo=bitcoin&logoColor=white" height="28" alt="Vault" />
  <img src="https://img.shields.io/badge/PlaceholderAPI-7c3aed?style=flat-square&logo=codeblocks&logoColor=white" height="28" alt="PlaceholderAPI" />
  <img src="https://img.shields.io/badge/Git-F05032?style=flat-square&logo=git&logoColor=white" height="28" alt="Git" />
  <img src="https://img.shields.io/badge/GitHub-181717?style=flat-square&logo=github&logoColor=white" height="28" alt="GitHub" />
</p>

## Biên dịch từ mã nguồn

```powershell
.\gradlew.bat clean test jar paperTestJar --no-daemon
node scripts/verify-selftest.mjs
node scripts/verify.mjs --with-paper
```

## Báo lỗi & Đóng góp

Nếu gặp lỗi hoặc muốn đề xuất tính năng mới, mở **[Issue](https://github.com/trinhvietmyx/mcquest/issues)** hoặc gửi **[Pull Request](https://github.com/trinhvietmyx/mcquest/pulls)** trên kho GitHub này.
