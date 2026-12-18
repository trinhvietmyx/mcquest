<div align="center">

<img src="assets/banner.jpg" alt="MCQuest Banner" width="100%" />

<br />

**Plugin nhiệm vụ hằng ngày, hằng tuần và phần thưởng động cho server Minecraft Survival (Paper 1.21+)**

<p>
  <a href="CHANGELOG.md"><img src="https://img.shields.io/badge/MCQuest_v0.2.0-10b981?style=flat-square&logo=modrinth&logoColor=white" height="28" alt="MCQuest v0.2.0" /></a>
  <a href="https://papermc.io/"><img src="https://img.shields.io/badge/Paper_1.21.x-2563eb?style=flat-square&logo=spigotmc&logoColor=white" height="28" alt="Paper 1.21.x" /></a>
  <a href="https://adoptium.net/"><img src="https://img.shields.io/badge/Java_21-b45309?style=flat-square&logo=openjdk&logoColor=white" height="28" alt="Java 21" /></a>
  <a href="docs/ARCHITECTURE.md"><img src="https://img.shields.io/badge/SQLite_WAL-003B57?style=flat-square&logo=sqlite&logoColor=white" height="28" alt="SQLite WAL" /></a>
  <a href="docs/TESTING.md"><img src="https://img.shields.io/badge/Paper_E2E_Verified-059669?style=flat-square&logo=testinglibrary&logoColor=white" height="28" alt="Paper E2E Verified" /></a>
</p>

[Công nghệ](#công-nghệ-sử-dụng) ·
[Tính năng](#tổng-quan-tính-năng) ·
[Giao diện](#giao-diện-trong-game--hud) ·
[Phần thưởng động](#cơ-chế-phần-thưởng-động) ·
[Cài đặt](#cài-đặt) ·
[Lệnh & Quyền](#lệnh-và-phân-quyền) ·
[API](#developer-api) ·
[Kiến trúc](#kiến-trúc)

</div>

---

## Công nghệ sử dụng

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

---

## Tổng quan tính năng

| Nhóm | Chi tiết kỹ thuật |
|---|---|
| **Chu kỳ Daily / Weekly** | Làm mới tự động theo múi giờ cấu hình (`Asia/Ho_Chi_Minh`), tùy chỉnh giờ reset ngày và thứ reset tuần; chọn nhiệm vụ có trọng số, không trùng ID trong cùng chu kỳ. |
| **7 loại mục tiêu Survival** | `BREAK_BLOCK`, `PLACE_BLOCK`, `KILL_MOB`, `FISH_ITEM`, `CRAFT_ITEM`, `HARVEST_CROP`, `PLAYTIME_MINUTES`. Kèm sẵn 14 nhiệm vụ mẫu tiếng Việt trong `quests.yml`. |
| **Chống gian lận (Anti-Exploit)** | Chặn đặt-rồi-đào (`PlacedBlockTracker` giới hạn LRU), kiểm tra cây chín (`Ageable`), lọc quái sinh từ Mob Spawner qua PDC, và tính chính xác số lượng khi shift-click chế tạo. |
| **Phần thưởng động** | Tính theo độ khó, chuỗi ngày (Streak), booster quyền (`mcquest.boost.<tier>`), hệ số giảm dần theo số lần nhận và giới hạn trần `max-total-multiplier`. |
| **Nhận thưởng nguyên tử** | Giao dịch 2 pha `COMPLETED -> CLAIMING -> CLAIMED` kèm khóa in-flight, sổ cái `reward_ledger`, chống bấm đúp và công cụ đối soát sau sự cố (`/mcqadmin reconcile`). |
| **Chest GUI 54 slot & HUD** | 4 màn hình tương tác tiếng Việt, đầu người chơi thật (`PLAYER_HEAD`), icon theo loại mục tiêu, hiệu ứng phát sáng Glint, tiêu đề và thanh tiến độ Gradient MiniMessage, BossBar tự ẩn, Title và Sound. |
| **Lưu trữ SQLite WAL** | Toàn bộ I/O chạy trên single-thread worker ngoài main tick; migration v1 lặp an toàn, sao lưu nhất quán bằng `VACUUM INTO` và khôi phục nhanh. |
| **Tích hợp & mở rộng** | Soft-depend `Vault` và `PlaceholderAPI` (chạy sạch khi thiếu plugin ngoài); Public API/SPI tại `com.mcquest.api` cho `ObjectiveHandler`, `RewardProvider` và sự kiện Bukkit. |

---

## Giao diện trong game & HUD

Mọi màn hình GUI đều chặn toàn bộ sự kiện lấy, kéo, shift-click, đổi tay phụ và bấm phím số để chống thất thoát vật phẩm.

```text
OVERVIEW (54 slot - 6 hàng x 9 cột)
+----+----+----+--------+--------+--------+----+----+----+
|  # |  # |  # | Streak | Hồ Sơ  | Hệ Số  |  # |  # |  # |  <- PLAYER_HEAD (slot 4)
+----+----+----+--------+--------+--------+----+----+----+
|  D | D1 | D2 |   D3   |   D4   |   D5   | D6 | D7 |  # |  <- Nhiệm vụ Hằng ngày (10..16)
+----+----+----+--------+--------+--------+----+----+----+
|  # |  # |  # |    #   |    #   |    #   |  # |  # |  # |
+----+----+----+--------+--------+--------+----+----+----+
|  W | W1 | W2 |   W3   |   W4   |   W5   | W6 | W7 |  # |  <- Nhiệm vụ Hằng tuần (28..34)
+----+----+----+--------+--------+--------+----+----+----+
|  # |  # |  # |    #   |    #   |    #   |  # |  # |  # |
+----+----+----+--------+--------+--------+----+----+----+
| Lọc|  # |RerD|    #   |Nhận Tất|    #   |RerW|  # |Đóng|  <- Bộ lọc / Reroll / Claim All
+----+----+----+--------+--------+--------+----+----+----+
```

| Màn hình | Kích thước | Chức năng |
|---|---|---|
| `OVERVIEW` | `54 slot` | Danh sách nhiệm vụ Ngày/Tuần, thanh tiến độ đổi màu theo ngưỡng (`#60a5fa` / `#fbbf24` / `#10b981`), lọc trạng thái (`Tất cả` / `Đang làm` / `Chờ nhận`), nhận từng nhiệm vụ hoặc nhận tất cả. |
| `STREAK_ROADMAP` | `54 slot` | Theo dõi trực quan lộ trình 7 mốc chuỗi ngày liên tiếp và mức bonus đạt được. |
| `MULTIPLIER_BREAKDOWN` | `54 slot` | Phân tích 4 thành phần hệ số thực nhận: Độ khó, Streak, Booster quyền, Chống lạm phát/trần cùng đèn `BEACON` tổng hợp. |
| `CONFIRM_REROLL_*` | `27 slot` | Hộp thoại xác nhận trước khi đổi mới nhiệm vụ Ngày hoặc Tuần; giữ nguyên các nhiệm vụ đã hoàn thành. |

**Phản hồi HUD & âm thanh (`QuestFeedbackService`):**
- **BossBar tiến độ:** tự động cập nhật và ẩn sau `bossbar-duration-seconds` (`1..30s`), đổi màu `BLUE` (< 50%), `YELLOW` (< 100%), `GREEN` (100%).
- **Title & Sound:** hiển thị Title khi hoàn thành nhiệm vụ và phát âm thanh tương tác cho click, chuyển tab, đóng menu, từ chối, reroll, tiến độ và nhận thưởng. Tự động dọn sạch khi người chơi thoát hoặc plugin tắt.

---

## Cơ chế phần thưởng động

$$M_{\text{tổng}} = \min\Big(M_{\max},\; M_{\text{độ khó}} \times M_{\text{streak}} \times M_{\text{booster}} \times M_{\text{giảm dần}}\Big)$$

- **Mặc định:** `EASY = 1.00`, `MEDIUM = 1.35`, `HARD = 1.85` · **Streak:** `+5%/ngày` (tối đa `+50%`) · **Booster:** `vip = 1.15`, `mvp = 1.35` · **Giảm dần:** `-5%/lần nhận` (sàn `0.70`) · **Trần tối đa:** `3.00x`.
- **Ví dụ:** Nhiệm vụ `Thợ Mỏ Sắt Thép` (`MEDIUM`, nền `300–450 xu`), người chơi có **Streak 4 ngày** (`x1.20`), quyền `mcquest.boost.vip` (`x1.15`) và chưa nhận lần nào trong chu kỳ (`x1.00`):  
  `M_tổng = 1.35 * 1.20 * 1.15 * 1.00 = 1.863x` → tiền thực nhận trong khoảng `558.90 – 838.35 xu`.

> [!TIP]
> Có thể tắt hoàn toàn hệ số giảm dần (`rewards.diminishing-returns.enabled: false`) hoặc tăng/giảm trần `max-total-multiplier` trực tiếp trong `config.yml` rồi chạy `/mcqadmin reload`.

---

## Cài đặt

**Yêu cầu hệ thống**
- Paper `1.21.x` (đã kiểm chứng trên Paper `1.21.11-132`)
- Java `21 LTS`
- Tùy chọn: `Vault` (+ plugin Economy), `PlaceholderAPI`

**Các bước cài đặt**
1. Tải `MCQuest-0.2.0.jar` từ [Releases](https://github.com/trinhvietmyx/mcquest/releases) hoặc build từ mã nguồn (`build/libs/MCQuest-0.2.0.jar`), chép vào thư mục `plugins/`.
2. Khởi động server để plugin tự tạo `config.yml`, `quests.yml`, `messages_vi.yml`, `messages_en.yml` và `mcquest.db`.
3. Điều chỉnh cấu hình theo nền kinh tế server rồi chạy `/mcqadmin reload`.

> [!NOTE]
> Khi chạy `/mcqadmin reload` gặp lỗi cú pháp YAML hoặc giá trị không hợp lệ, MCQuest giữ nguyên cấu hình đang chạy và báo chính xác key bị lỗi thay vì làm gián đoạn server.

> [!IMPORTANT]
> Nếu server gặp sự cố mất điện hoặc sập tiến trình đúng lúc đang trao thưởng (`CLAIMING`), MCQuest sẽ **không tự chạy lại lệnh console** khi khởi động lại. Hãy kiểm tra bằng `/mcqadmin reconcile list` và xử lý bằng `mark-delivered` hoặc `retry`.

<details>
<summary>Cấu hình mẫu <code>config.yml</code></summary>

```yaml
language: vi

cycle:
  timezone: "Asia/Ho_Chi_Minh"
  daily-reset-hour: 0
  weekly-reset-day: MONDAY
  daily-count: 3
  weekly-count: 2
  daily-rerolls: 1
  weekly-rerolls: 1

streak:
  enabled: true
  required-daily-completions: 1
  bonus-per-day: 0.05
  max-streak-bonus: 0.50

rewards:
  max-total-multiplier: 3.00
  round-money-decimals: 2
  full-inventory-policy: DROP # DROP | REQUIRE_SPACE
  difficulty-multipliers:
    EASY: 1.00
    MEDIUM: 1.35
    HARD: 1.85
  diminishing-returns:
    enabled: true
    step-per-claim: 0.05
    min-factor: 0.70
  permission-boosters:
    vip: 1.15
    mvp: 1.35

anti-exploit:
  ignore-placed-blocks: true
  placed-block-cache-limit: 16384
  ignore-spawner-mobs: true
  require-mature-crops: true

gui:
  title: "<gradient:#10b981:#f59e0b><bold>✦ MCQuest</bold></gradient> <dark_gray>┃</dark_gray> <gray>Nhiệm Vụ Survival</gray>"
  sounds-enabled: true
  bossbar-enabled: true
  bossbar-duration-seconds: 4
  title-on-complete: true
```

</details>

<details>
<summary>Nhiệm vụ mẫu <code>quests.yml</code></summary>

```yaml
quests:
  daily_woodcutter:
    name: "Thợ Chặt Gỗ Chăm Chỉ"
    description: "Chặt 32 thân gỗ sồi để tích trữ nguyên liệu xây nhà."
    cycle: DAILY
    difficulty: EASY
    weight: 10
    objective:
      type: BREAK_BLOCK
      target: "OAK_LOG"
      amount: 32
    reward:
      money-min: 150.0
      money-max: 250.0
      items:
        - "COOKED_BEEF:8"
      commands: []
```

</details>

---

## Lệnh và phân quyền

| Lệnh | Alias | Quyền | Mô tả |
|---|---|---|---|
| `/quest` | `/mcq`, `/mcquest`, `/nhiemvu` | `mcquest.use` | Mở Chest GUI 54 slot |
| `/quest claim [id]` | — | `mcquest.use` | Nhận 1 nhiệm vụ hoặc toàn bộ nhiệm vụ đã hoàn thành |
| `/quest info` / `streak` | — | `mcquest.use` | Xem tiến độ chu kỳ và chuỗi ngày hiện tại |
| `/quest reroll <daily\|weekly>` | — | `mcquest.reroll` | Đổi mới các nhiệm vụ đang làm trong giới hạn lượt |
| `/mcqadmin reload` | `/eqadmin` | `mcquest.admin` | Nạp lại cấu hình nóng an toàn |
| `/mcqadmin reset <player> <daily\|weekly\|all>` | `/eqadmin` | `mcquest.admin` | Đặt lại nhiệm vụ theo chu kỳ |
| `/mcqadmin progress <player> <questId> <amount>` | `/eqadmin` | `mcquest.admin` | Cộng tiến độ trực tiếp |
| `/mcqadmin debug <player>` | `/eqadmin` | `mcquest.admin` | Xem trạng thái hồ sơ và nhiệm vụ |
| `/mcqadmin backup` | `/eqadmin` | `mcquest.admin` | Sao lưu SQLite vào `plugins/MCQuest/backups/` |
| `/mcqadmin reconcile <list\|mark-delivered\|retry> [token]` | `/eqadmin` | `mcquest.admin` | Đối soát các giao dịch kẹt `CLAIMING` |

Quyền booster thưởng mặc định: `mcquest.boost.vip` (`x1.15`), `mcquest.boost.mvp` (`x1.35`).

---

## PlaceholderAPI

Khi máy chủ cài **PlaceholderAPI**, MCQuest tự động đăng ký expansion `mcquest`:

| Placeholder | Ý nghĩa |
|---|---|
| `%mcquest_daily_done%` / `%mcquest_daily_total%` | Số nhiệm vụ Ngày đã hoàn thành / tổng số |
| `%mcquest_weekly_done%` / `%mcquest_weekly_total%` | Số nhiệm vụ Tuần đã hoàn thành / tổng số |
| `%mcquest_streak%` | Chuỗi ngày liên tiếp hiện tại |
| `%mcquest_multiplier%` | Hệ số thưởng động tổng hiện tại (ví dụ `1.35`) |
| `%mcquest_unclaimed%` | Số nhiệm vụ đã hoàn thành nhưng chưa nhận thưởng |

---

## Developer API

Gói `com.mcquest.api` cung cấp `McQuestAPI`, `McQuestProvider`, `ObjectiveHandler`, `RewardProvider` và 3 sự kiện Bukkit (`QuestProgressEvent`, `QuestCompleteEvent`, `QuestRewardClaimEvent`):

```java
import com.mcquest.api.McQuestAPI;
import com.mcquest.api.McQuestProvider;
import com.mcquest.api.ObjectiveHandler;
import com.mcquest.api.event.QuestCompleteEvent;
import com.mcquest.model.ObjectiveSpec;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public final class MyAddon implements Listener {
    public void hook() {
        if (!McQuestProvider.isRegistered()) return;
        McQuestAPI api = McQuestProvider.get();

        api.registerObjectiveHandler(new ObjectiveHandler() {
            @Override
            public String customKey() { return "MYTHIC_BOSS"; }

            @Override
            public boolean matches(ObjectiveSpec spec, String targetKey) {
                return spec.target().equalsIgnoreCase(targetKey);
            }
        });
    }

    @EventHandler
    public void onQuestComplete(QuestCompleteEvent event) {
        // Xử lý thông báo, bảng xếp hạng hoặc Battle Pass
    }
}
```

---

## Kiến trúc

```mermaid
flowchart LR
    P["Paper 1.21.x Events & GUI"] --> B["com.mcquest.bukkit (Listeners, GUI, HUD, Commands)"]
    B --> A["com.mcquest.api (SPI, Events, Provider)"]
    B --> S["com.mcquest.service (CycleClock, Streak, Rewards, Claim)"]
    S --> R["QuestRepository Interface"]
    R --> DB[("SQLite WAL (Async Worker Thread)")]
    B -. "soft-depend" .-> H["Vault & PlaceholderAPI"]
```

---

## Build và kiểm thử

```powershell
$env:GRADLE_USER_HOME = "D:\DataApp\DevCache\Gradle"

# Build sạch, chạy toàn bộ JUnit 5 và đóng gói MCQuest + MCQuest-PaperProbe
.\gradlew.bat clean test jar paperTestJar --no-daemon

# Self-test cổng xác minh (5 fixture)
node scripts/verify-selftest.mjs

# Cổng xác minh đầy đủ + E2E trên Paper 1.21.11 thật (mineflayer)
node scripts/verify.mjs --with-paper
```

---

## Tài liệu

| Tài liệu | Nội dung |
|---|---|
| [CHANGELOG.md](CHANGELOG.md) | Lịch sử phiên bản theo SemVer (`0.1.0` → `0.2.0`) |
| [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) | Cài đặt, phân quyền, sao lưu, khôi phục và đối soát `CLAIMING` |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Thiết kế phân lớp, threading model và lược đồ SQLite v1 |
| [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md) | Đặc tả `YC-01..YC-14`, `PC-01..PC-06` và bố cục GUI |
| [docs/TESTING.md](docs/TESTING.md) | Chiến lược và bằng chứng kiểm thử (`KT-01..KT-27`) |
| [docs/STRUCTURE.md](docs/STRUCTURE.md) | Bản đồ cấu trúc thư mục |
| [docs/DECISIONS.md](docs/DECISIONS.md) | Nhật ký quyết định và thay đổi (`DEC-*`, `CR-*`) |

---

<div align="center">

<sub>MCQuest v0.2.0 · Paper 1.21.11 Verified · SHA-256 <code>2ec568dcae2694b1cac2a99a013b27c506727edeb0df7fb50c16782711f4eee6</code></sub>

</div>
