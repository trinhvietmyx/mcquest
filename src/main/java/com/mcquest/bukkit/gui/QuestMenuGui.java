package com.mcquest.bukkit.gui;

import com.mcquest.bukkit.McQuestPlugin;
import com.mcquest.config.McQuestConfig;
import com.mcquest.config.MessageService;
import com.mcquest.model.LeaderboardEntry;
import com.mcquest.model.PlayerCycleState;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.QuestDifficulty;
import com.mcquest.model.QuestStatus;
import com.mcquest.model.RewardItemSpec;
import com.mcquest.service.PlayerSession;
import com.mcquest.storage.QuestRepository;
import net.kyori.adventure.text.minimessage.MiniMessage;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

/**
 * Builds and opens the premium multi-view Vietnamese MCQuest Chest GUI (54-slot overview/tabs + 27-slot confirm).
 */
public final class QuestMenuGui {
    private static final String DIVIDER = "<dark_gray>▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬</dark_gray>";

    private final McQuestPlugin plugin;

    public QuestMenuGui(McQuestPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, PlayerSession session) {
        open(player, session, QuestMenuView.OVERVIEW, QuestFilterMode.ALL);
    }

    public void open(Player player, PlayerSession session, QuestMenuView view, QuestFilterMode filterMode) {
        open(player, session, view, filterMode, QuestRepository.LeaderboardMetric.STREAK, List.of());
    }

    public void open(
            Player player,
            PlayerSession session,
            QuestMenuView view,
            QuestFilterMode filterMode,
            QuestRepository.LeaderboardMetric leaderboardMetric,
            List<LeaderboardEntry> leaderboardEntries
    ) {
        Inventory inv = switch (view) {
            case OVERVIEW -> buildOverview(player, session, filterMode == null ? QuestFilterMode.ALL : filterMode);
            case STREAK_ROADMAP -> buildStreakRoadmap(player, session, filterMode);
            case MULTIPLIER_BREAKDOWN -> buildMultiplierBreakdown(player, session, filterMode);
            case LEADERBOARD -> buildLeaderboard(player, leaderboardMetric, leaderboardEntries, filterMode);
            case CONFIRM_REROLL_DAILY -> buildConfirmReroll(player, session, QuestCycleType.DAILY, filterMode);
            case CONFIRM_REROLL_WEEKLY -> buildConfirmReroll(player, session, QuestCycleType.WEEKLY, filterMode);
        };
        player.openInventory(inv);
    }

    public Inventory buildOverview(Player player, PlayerSession session, QuestFilterMode filterMode) {
        McQuestConfig config = plugin.ecoConfig();
        MessageService msg = plugin.messageService();
        boolean en = "en".equalsIgnoreCase(config.language());
        Instant now = Instant.now();

        List<PlayerQuest> dailyFiltered = session.dailyQuests().stream()
                .filter(q -> filterMode.matches(q.status()))
                .toList();
        List<PlayerQuest> weeklyFiltered = session.weeklyQuests().stream()
                .filter(q -> filterMode.matches(q.status()))
                .toList();

        Map<Integer, Long> slotMap = new HashMap<>();
        for (int i = 0; i < Math.min(dailyFiltered.size(), QuestMenuLayout.DAILY_SLOTS.length); i++) {
            slotMap.put(QuestMenuLayout.DAILY_SLOTS[i], dailyFiltered.get(i).id());
        }
        for (int i = 0; i < Math.min(weeklyFiltered.size(), QuestMenuLayout.WEEKLY_SLOTS.length); i++) {
            slotMap.put(QuestMenuLayout.WEEKLY_SLOTS[i], weeklyFiltered.get(i).id());
        }

        QuestMenuHolder holder = new QuestMenuHolder(player.getUniqueId(), QuestMenuView.OVERVIEW, filterMode, slotMap);
        Inventory inv = Bukkit.createInventory(holder, QuestMenuLayout.OVERVIEW_SIZE, msg.parseRich(config.guiTitle()));
        holder.bindInventory(inv);

        fillBorder(inv, msg, Material.BLACK_STAINED_GLASS_PANE, Material.GRAY_STAINED_GLASS_PANE);

        // Top decorative accent panes & interactive toggles/tabs
        ItemStack limeAccent = pane(Material.LIME_STAINED_GLASS_PANE, msg);
        inv.setItem(7, limeAccent);

        boolean soundOn = plugin.feedback().isSoundEnabledFor(player.getUniqueId());
        inv.setItem(QuestMenuLayout.SOUND_TOGGLE_SLOT, item(
                soundOn ? Material.NOTE_BLOCK : Material.GRAY_DYE,
                en
                        ? (soundOn ? "<#10b981><bold>♪ Sounds: ON</bold></#10b981>" : "<gray><bold>♪ Sounds: OFF</bold></gray>")
                        : (soundOn ? "<#10b981><bold>♪ Âm Thanh: BẬT</bold></#10b981>" : "<gray><bold>♪ Âm Thanh: TẮT</bold></gray>"),
                List.of(
                        DIVIDER,
                        en ? "<gray>Toggle quest sound effects." : "<gray>Bật/tắt âm thanh thông báo nhiệm vụ.",
                        en ? "<gray>Saved automatically to your profile." : "<gray>Tự động lưu vào hồ sơ của bạn.",
                        DIVIDER,
                        en ? "<yellow>▸ Click to toggle</yellow>" : "<yellow>▸ Nhấn để chuyển đổi</yellow>"
                ),
                msg,
                soundOn
        ));

        boolean barOn = plugin.feedback().isBossbarEnabledFor(player.getUniqueId());
        inv.setItem(QuestMenuLayout.BOSSBAR_TOGGLE_SLOT, item(
                barOn ? Material.ENDER_PEARL : Material.GRAY_DYE,
                en
                        ? (barOn ? "<#38bdf8><bold>▬ BossBar: ON</bold></#38bdf8>" : "<gray><bold>▬ BossBar: OFF</bold></gray>")
                        : (barOn ? "<#38bdf8><bold>▬ BossBar: BẬT</bold></#38bdf8>" : "<gray><bold>▬ BossBar: TẮT</bold></gray>"),
                List.of(
                        DIVIDER,
                        en ? "<gray>Toggle progress BossBar HUD." : "<gray>Bật/tắt thanh BossBar tiến độ.",
                        en ? "<gray>Saved automatically to your profile." : "<gray>Tự động lưu vào hồ sơ của bạn.",
                        DIVIDER,
                        en ? "<yellow>▸ Click to toggle</yellow>" : "<yellow>▸ Nhấn để chuyển đổi</yellow>"
                ),
                msg,
                barOn
        ));

        inv.setItem(QuestMenuLayout.LEADERBOARD_TAB_SLOT, item(
                Material.GOLDEN_HELMET,
                en
                        ? "<gradient:#facc15:#f97316><bold>♛ Leaderboard</bold></gradient>"
                        : "<gradient:#facc15:#f97316><bold>♛ Bảng Xếp Hạng</bold></gradient>",
                List.of(
                        DIVIDER,
                        en ? "<gray>See the top players by streak" : "<gray>Xem Top 10 người chơi theo chuỗi",
                        en ? "<gray>and total completed quests." : "<gray>ngày và tổng nhiệm vụ hoàn thành.",
                        DIVIDER,
                        en ? "<yellow>▸ Click to view Top 10</yellow>" : "<yellow>▸ Nhấn để xem Top 10</yellow>"
                ),
                msg,
                true
        ));

        double booster = plugin.rewardCalculator().resolvePermissionBooster(config, player::hasPermission);
        double baseMult = plugin.rewardCalculator().computeTotalMultiplier(
                QuestDifficulty.EASY,
                session.profile().streakCount(),
                booster,
                session.totalClaimsInCurrentCycles(),
                config
        );
        String dailyReset = QuestMenuLayout.formatDuration(plugin.cycleClock().timeUntilNextDailyReset(now), config.language());
        String weeklyReset = QuestMenuLayout.formatDuration(plugin.cycleClock().timeUntilNextWeeklyReset(now), config.language());

        // Row 0: Streak Tab (3), Player Head Profile (4), Multiplier Tab (5)
        inv.setItem(QuestMenuLayout.STREAK_TAB_SLOT, item(
                Material.BLAZE_POWDER,
                en
                        ? "<gradient:#f97316:#facc15><bold>🔥 Streak Roadmap</bold></gradient>"
                        : "<gradient:#f97316:#facc15><bold>🔥 Lộ Trình Streak</bold></gradient>",
                List.of(
                        DIVIDER,
                        en
                                ? "<gray>Current streak: <#facc15>" + session.profile().streakCount() + " day(s)</#facc15>"
                                : "<gray>Chuỗi hiện tại: <#facc15>" + session.profile().streakCount() + " ngày</#facc15>",
                        en
                                ? "<gray>Best streak: <white>" + session.profile().bestStreak() + " day(s)</white>"
                                : "<gray>Kỷ lục cao nhất: <white>" + session.profile().bestStreak() + " ngày</white>",
                        en
                                ? "<gray>Bonus per day: <#10b981>+" + formatPct(config.streakBonusPerDay()) + "</#10b981>"
                                : "<gray>Cộng thưởng mỗi ngày: <#10b981>+" + formatPct(config.streakBonusPerDay()) + "</#10b981>",
                        DIVIDER,
                        en ? "<yellow>▸ Click to view 7-day roadmap</yellow>" : "<yellow>▸ Nhấn để xem lộ trình 7 ngày</yellow>"
                ),
                msg,
                session.profile().streakCount() > 0
        ));

        inv.setItem(QuestMenuLayout.PROFILE_SLOT, playerHead(
                player,
                en
                        ? "<gradient:#10b981:#38bdf8><bold>✦ Profile · " + esc(player.getName()) + "</bold></gradient>"
                        : "<gradient:#10b981:#38bdf8><bold>✦ Hồ Sơ · " + esc(player.getName()) + "</bold></gradient>",
                List.of(
                        DIVIDER,
                        en
                                ? "<gray>Daily streak: <#facc15>" + session.profile().streakCount() + " day(s)</#facc15> <dark_gray>(Best: " + session.profile().bestStreak() + ")</dark_gray>"
                                : "<gray>Chuỗi ngày (Streak): <#facc15>" + session.profile().streakCount() + " ngày</#facc15> <dark_gray>(Kỷ lục: " + session.profile().bestStreak() + ")</dark_gray>",
                        en
                                ? "<gray>Total completed: <white>" + session.profile().totalCompleted() + "</white>"
                                : "<gray>Tổng nhiệm vụ đã xong: <white>" + session.profile().totalCompleted() + "</white>",
                        en
                                ? "<gray>Current multiplier: <#38bdf8>x" + String.format(Locale.US, "%.2f", baseMult) + "</#38bdf8>"
                                : "<gray>Hệ số thưởng hiện tại: <#38bdf8>x" + String.format(Locale.US, "%.2f", baseMult) + "</#38bdf8>",
                        en
                                ? "<gray>Daily reset in: <#10b981>" + dailyReset + "</#10b981>"
                                : "<gray>Reset Hằng ngày sau: <#10b981>" + dailyReset + "</#10b981>",
                        en
                                ? "<gray>Weekly reset in: <#38bdf8>" + weeklyReset + "</#38bdf8>"
                                : "<gray>Reset Hằng tuần sau: <#38bdf8>" + weeklyReset + "</#38bdf8>",
                        DIVIDER,
                        en
                                ? "<gray>Active filter: <yellow>" + filterMode.label(config.language()) + "</yellow>"
                                : "<gray>Bộ lọc đang bật: <yellow>" + filterMode.label(config.language()) + "</yellow>"
                ),
                msg
        ));

        inv.setItem(QuestMenuLayout.MULTIPLIER_TAB_SLOT, item(
                Material.AMETHYST_SHARD,
                en
                        ? "<gradient:#a855f7:#38bdf8><bold>✦ Dynamic Reward Analysis</bold></gradient>"
                        : "<gradient:#a855f7:#38bdf8><bold>✦ Phân Tích Thưởng Động</bold></gradient>",
                List.of(
                        DIVIDER,
                        en
                                ? "<gray>Base multiplier: <#38bdf8>x" + String.format(Locale.US, "%.2f", baseMult) + "</#38bdf8>"
                                : "<gray>Hệ số cơ bản: <#38bdf8>x" + String.format(Locale.US, "%.2f", baseMult) + "</#38bdf8>",
                        en
                                ? "<gray>Permission booster: <light_purple>x" + String.format(Locale.US, "%.2f", booster) + "</light_purple>"
                                : "<gray>Booster quyền: <light_purple>x" + String.format(Locale.US, "%.2f", booster) + "</light_purple>",
                        en
                                ? "<gray>Inflation cap: <gold>x" + String.format(Locale.US, "%.2f", config.maxTotalMultiplier()) + "</gold>"
                                : "<gray>Giới hạn chống lạm phát: <gold>x" + String.format(Locale.US, "%.2f", config.maxTotalMultiplier()) + "</gold>",
                        DIVIDER,
                        en ? "<aqua>▸ Click to view formula breakdown</aqua>" : "<aqua>▸ Nhấn để xem chi tiết công thức</aqua>"
                ),
                msg,
                booster > 1.0
        ));

        // Row 1: Daily Quests (tag 9, slots 10..16)
        inv.setItem(QuestMenuLayout.DAILY_TAG_SLOT, item(
                Material.SUNFLOWER,
                en
                        ? "<gradient:#facc15:#f97316><bold>☀ Daily Quests</bold></gradient>"
                        : "<gradient:#facc15:#f97316><bold>☀ Nhiệm Vụ Hằng Ngày</bold></gradient>",
                List.of(
                        DIVIDER,
                        en
                                ? "<gray>Resets at <white>" + config.dailyResetHour() + ":00</white> (" + config.timezone().getId() + ")"
                                : "<gray>Làm mới lúc <white>" + config.dailyResetHour() + ":00</white> (" + config.timezone().getId() + ")",
                        en
                                ? "<gray>Showing: <white>" + dailyFiltered.size() + "/" + session.dailyQuests().size() + "</white>"
                                : "<gray>Hiển thị: <white>" + dailyFiltered.size() + "/" + session.dailyQuests().size() + "</white>",
                        en
                                ? "<gray>Time left: <#10b981>" + dailyReset + "</#10b981>"
                                : "<gray>Còn lại: <#10b981>" + dailyReset + "</#10b981>"
                ),
                msg,
                true
        ));
        populateQuestRow(inv, QuestMenuLayout.DAILY_SLOTS, dailyFiltered, player, session, booster, config, msg);

        // Row 3: Weekly Quests (tag 27, slots 28..34)
        inv.setItem(QuestMenuLayout.WEEKLY_TAG_SLOT, item(
                Material.NETHER_STAR,
                en
                        ? "<gradient:#38bdf8:#818cf8><bold>★ Weekly Quests</bold></gradient>"
                        : "<gradient:#38bdf8:#818cf8><bold>★ Nhiệm Vụ Hằng Tuần</bold></gradient>",
                List.of(
                        DIVIDER,
                        en ? "<gray>Progress persists all week long." : "<gray>Giữ tiến độ xuyên suốt cả tuần.",
                        en
                                ? "<gray>Showing: <white>" + weeklyFiltered.size() + "/" + session.weeklyQuests().size() + "</white>"
                                : "<gray>Hiển thị: <white>" + weeklyFiltered.size() + "/" + session.weeklyQuests().size() + "</white>",
                        en
                                ? "<gray>Time left: <#38bdf8>" + weeklyReset + "</#38bdf8>"
                                : "<gray>Còn lại: <#38bdf8>" + weeklyReset + "</#38bdf8>"
                ),
                msg,
                true
        ));
        populateQuestRow(inv, QuestMenuLayout.WEEKLY_SLOTS, weeklyFiltered, player, session, booster, config, msg);

        // Row 5: Bottom action bar
        inv.setItem(QuestMenuLayout.FILTER_SLOT, item(
                Material.HOPPER,
                en
                        ? "<gradient:#94a3b8:#f8fafc><bold>⛃ Filter: " + filterMode.label(config.language()) + "</bold></gradient>"
                        : "<gradient:#94a3b8:#f8fafc><bold>⛃ Bộ Lọc: " + filterMode.label(config.language()) + "</bold></gradient>",
                List.of(
                        DIVIDER,
                        formatFilterOption(QuestFilterMode.ALL, filterMode, config.language()),
                        formatFilterOption(QuestFilterMode.ACTIVE, filterMode, config.language()),
                        formatFilterOption(QuestFilterMode.COMPLETED, filterMode, config.language()),
                        DIVIDER,
                        en ? "<yellow>▸ Click to cycle filter mode</yellow>" : "<yellow>▸ Nhấn để chuyển chế độ lọc</yellow>"
                ),
                msg,
                filterMode != QuestFilterMode.ALL
        ));

        boolean canReroll = player.hasPermission("mcquest.reroll");
        PlayerCycleState dState = session.cycleState(QuestCycleType.DAILY);
        int dRem = Math.max(0, config.dailyRerolls() - dState.rerollsUsed());
        inv.setItem(QuestMenuLayout.REROLL_DAILY_SLOT, item(
                canReroll && dRem > 0 ? Material.ENDER_EYE : Material.ENDER_PEARL,
                en
                        ? "<gradient:#facc15:#fb923c><bold>↻ Reroll Daily</bold></gradient>"
                        : "<gradient:#facc15:#fb923c><bold>↻ Đổi Mới Ngày</bold></gradient>",
                List.of(
                        DIVIDER,
                        en ? "<gray>Only replaces active quests." : "<gray>Chỉ đổi nhiệm vụ đang thực hiện.",
                        en
                                ? "<gray>Remaining: <#38bdf8>" + dRem + "/" + config.dailyRerolls() + "</#38bdf8>"
                                : "<gray>Lượt còn lại: <#38bdf8>" + dRem + "/" + config.dailyRerolls() + "</#38bdf8>",
                        DIVIDER,
                        !canReroll
                                ? (en ? "<red>✗ You do not have reroll permission</red>" : "<red>✗ Bạn không có quyền đổi mới</red>")
                                : (dRem > 0
                                        ? (en ? "<yellow>▸ Click to confirm reroll</yellow>" : "<yellow>▸ Nhấn để mở xác nhận đổi mới</yellow>")
                                        : (en ? "<red>✗ No daily rerolls left</red>" : "<red>✗ Đã hết lượt đổi mới hôm nay</red>"))
                ),
                msg,
                canReroll && dRem > 0
        ));

        int unclaimed = session.countUnclaimed();
        inv.setItem(QuestMenuLayout.CLAIM_ALL_SLOT, item(
                unclaimed > 0 ? Material.CHEST_MINECART : Material.MINECART,
                unclaimed > 0
                        ? (en
                                ? "<gradient:#10b981:#facc15><bold>✦ Claim All (" + unclaimed + ")</bold></gradient>"
                                : "<gradient:#10b981:#facc15><bold>✦ Nhận Tất Cả (" + unclaimed + ")</bold></gradient>")
                        : (en ? "<gray>No Rewards Ready</gray>" : "<gray>Chưa Có Thưởng Chờ Nhận</gray>"),
                List.of(
                        DIVIDER,
                        unclaimed > 0
                                ? (en
                                        ? "<green><bold>" + unclaimed + "</bold> quest(s) completed!</green>"
                                        : "<green>Có <bold>" + unclaimed + "</bold> nhiệm vụ đã hoàn thành!</green>")
                                : (en
                                        ? "<dark_gray>Complete quests to unlock rewards.</dark_gray>"
                                        : "<dark_gray>Hoàn thành nhiệm vụ để mở khóa thưởng.</dark_gray>"),
                        DIVIDER,
                        unclaimed > 0
                                ? (en ? "<yellow>▸ Click to claim all now</yellow>" : "<yellow>▸ Nhấn để nhận toàn bộ ngay</yellow>")
                                : (en ? "<gray>Keep playing to make progress</gray>" : "<gray>Tiếp tục sinh tồn để tích tiến độ</gray>")
                ),
                msg,
                unclaimed > 0
        ));

        PlayerCycleState wState = session.cycleState(QuestCycleType.WEEKLY);
        int wRem = Math.max(0, config.weeklyRerolls() - wState.rerollsUsed());
        inv.setItem(QuestMenuLayout.REROLL_WEEKLY_SLOT, item(
                canReroll && wRem > 0 ? Material.RECOVERY_COMPASS : Material.COMPASS,
                en
                        ? "<gradient:#38bdf8:#6366f1><bold>↻ Reroll Weekly</bold></gradient>"
                        : "<gradient:#38bdf8:#6366f1><bold>↻ Đổi Mới Tuần</bold></gradient>",
                List.of(
                        DIVIDER,
                        en ? "<gray>Only replaces active weekly quests." : "<gray>Chỉ đổi nhiệm vụ tuần đang thực hiện.",
                        en
                                ? "<gray>Remaining: <#38bdf8>" + wRem + "/" + config.weeklyRerolls() + "</#38bdf8>"
                                : "<gray>Lượt còn lại: <#38bdf8>" + wRem + "/" + config.weeklyRerolls() + "</#38bdf8>",
                        DIVIDER,
                        !canReroll
                                ? (en ? "<red>✗ You do not have reroll permission</red>" : "<red>✗ Bạn không có quyền đổi mới</red>")
                                : (wRem > 0
                                        ? (en ? "<aqua>▸ Click to confirm reroll</aqua>" : "<aqua>▸ Nhấn để mở xác nhận đổi mới</aqua>")
                                        : (en ? "<red>✗ No weekly rerolls left</red>" : "<red>✗ Đã hết lượt đổi mới tuần này</red>"))
                ),
                msg,
                canReroll && wRem > 0
        ));

        inv.setItem(QuestMenuLayout.CLOSE_SLOT, item(
                Material.BARRIER,
                en
                        ? "<gradient:#ef4444:#f97316><bold>✖ Close Menu</bold></gradient>"
                        : "<gradient:#ef4444:#f97316><bold>✖ Đóng Menu</bold></gradient>",
                List.of(en ? "<gray>Click to close the MCQuest menu." : "<gray>Nhấn để đóng giao diện MCQuest."),
                msg,
                false
        ));

        return inv;
    }

    public Inventory buildStreakRoadmap(Player player, PlayerSession session, QuestFilterMode filterMode) {
        McQuestConfig config = plugin.ecoConfig();
        MessageService msg = plugin.messageService();
        boolean en = "en".equalsIgnoreCase(config.language());

        QuestMenuHolder holder = new QuestMenuHolder(player.getUniqueId(), QuestMenuView.STREAK_ROADMAP, filterMode, Map.of());
        Inventory inv = Bukkit.createInventory(
                holder,
                QuestMenuLayout.OVERVIEW_SIZE,
                msg.parseRich(en
                        ? "<gradient:#f97316:#facc15><bold>🔥 Streak Roadmap</bold></gradient> <dark_gray>┃</dark_gray> <gray>7 Days</gray>"
                        : "<gradient:#f97316:#facc15><bold>🔥 Lộ Trình Streak</bold></gradient> <dark_gray>┃</dark_gray> <gray>7 Ngày</gray>")
        );
        holder.bindInventory(inv);

        fillBorder(inv, msg, Material.BLACK_STAINED_GLASS_PANE, Material.ORANGE_STAINED_GLASS_PANE);
        int currentStreak = session.profile().streakCount();
        int bestStreak = session.profile().bestStreak();

        inv.setItem(4, item(
                Material.NETHER_STAR,
                en
                        ? "<gradient:#f97316:#facc15><bold>Current Streak: " + currentStreak + " Day(s)</bold></gradient>"
                        : "<gradient:#f97316:#facc15><bold>Chuỗi Hiện Tại: " + currentStreak + " Ngày</bold></gradient>",
                List.of(
                        DIVIDER,
                        en
                                ? "<gray>Best streak: <white>" + bestStreak + " day(s)</white>"
                                : "<gray>Kỷ lục cao nhất: <white>" + bestStreak + " ngày</white>",
                        en
                                ? "<gray>Daily requirement: <yellow>" + config.streakRequiredDailyCompletions() + " Daily quest(s)</yellow>"
                                : "<gray>Yêu cầu mỗi ngày: <yellow>" + config.streakRequiredDailyCompletions() + " nhiệm vụ Ngày</yellow>",
                        en
                                ? "<gray>Max streak bonus: <#10b981>+" + formatPct(config.maxStreakBonus()) + "</#10b981>"
                                : "<gray>Thưởng tối đa: <#10b981>+" + formatPct(config.maxStreakBonus()) + "</#10b981>",
                        DIVIDER
                ),
                msg,
                currentStreak > 0
        ));

        for (int i = 0; i < QuestMenuLayout.STREAK_DAY_SLOTS.length; i++) {
            int day = i + 1;
            int slot = QuestMenuLayout.STREAK_DAY_SLOTS[i];
            boolean reached = currentStreak >= day;
            boolean next = currentStreak + 1 == day;
            double bonus = Math.min(day * config.streakBonusPerDay(), config.maxStreakBonus());
            Material mat = reached ? Material.GOLD_BLOCK : (next ? Material.GOLD_INGOT : Material.IRON_INGOT);
            String state = reached
                    ? (en ? "<#10b981><bold>✔ Reached</bold></#10b981>" : "<#10b981><bold>✔ Đã đạt mốc</bold></#10b981>")
                    : (next
                            ? (en ? "<#facc15><bold>▸ Next milestone</bold></#facc15>" : "<#facc15><bold>▸ Mốc tiếp theo</bold></#facc15>")
                            : (en ? "<gray>Locked</gray>" : "<gray>Chưa mở khóa</gray>"));
            inv.setItem(slot, item(
                    mat,
                    (reached ? "<#10b981>" : (next ? "<#facc15>" : "<gray>")) + "<bold>" + (en ? "Day " : "Ngày ") + day + "</bold>",
                    List.of(
                            DIVIDER,
                            en
                                    ? "<gray>Streak bonus: <#38bdf8>+" + formatPct(bonus) + "</#38bdf8>"
                                    : "<gray>Hệ số thưởng Streak: <#38bdf8>+" + formatPct(bonus) + "</#38bdf8>",
                            en
                                    ? "<gray>Multiplier: <gold>x" + String.format(Locale.US, "%.2f", 1.0 + bonus) + "</gold>"
                                    : "<gray>Tương đương: <gold>x" + String.format(Locale.US, "%.2f", 1.0 + bonus) + "</gold>",
                            DIVIDER,
                            state
                    ),
                    msg,
                    reached || next
            ));
        }

        inv.setItem(QuestMenuLayout.BACK_SLOT, backButton(msg, en));
        return inv;
    }

    public Inventory buildMultiplierBreakdown(Player player, PlayerSession session, QuestFilterMode filterMode) {
        McQuestConfig config = plugin.ecoConfig();
        MessageService msg = plugin.messageService();
        boolean en = "en".equalsIgnoreCase(config.language());

        QuestMenuHolder holder = new QuestMenuHolder(player.getUniqueId(), QuestMenuView.MULTIPLIER_BREAKDOWN, filterMode, Map.of());
        Inventory inv = Bukkit.createInventory(
                holder,
                QuestMenuLayout.OVERVIEW_SIZE,
                msg.parseRich(en
                        ? "<gradient:#a855f7:#38bdf8><bold>✦ Multiplier Breakdown</bold></gradient>"
                        : "<gradient:#a855f7:#38bdf8><bold>✦ Phân Tích Hệ Số Thưởng</bold></gradient>")
        );
        holder.bindInventory(inv);

        fillBorder(inv, msg, Material.BLACK_STAINED_GLASS_PANE, Material.PURPLE_STAINED_GLASS_PANE);

        double booster = plugin.rewardCalculator().resolvePermissionBooster(config, player::hasPermission);
        double streakMult = plugin.streakService().streakMultiplier(session.profile().streakCount(), config);
        int claims = session.totalClaimsInCurrentCycles();
        double dimFactor = config.diminishingEnabled() && claims > 0
                ? Math.max(config.diminishingMinFactor(), 1.0 - claims * config.diminishingStepPerClaim())
                : 1.0;

        inv.setItem(QuestMenuLayout.DIFF_CARD_SLOT, item(
                Material.DIAMOND_PICKAXE,
                en ? "<#facc15><bold>1. Difficulty Multiplier</bold></#facc15>" : "<#facc15><bold>1. Hệ Số Độ Khó</bold></#facc15>",
                List.of(
                        DIVIDER,
                        (en ? "<green>Easy:</green> " : "<green>Dễ:</green> ") + "<white>x" + fmt2(config.difficultyMultiplier(QuestDifficulty.EASY)) + "</white>",
                        (en ? "<gold>Medium:</gold> " : "<gold>Trung bình:</gold> ") + "<white>x" + fmt2(config.difficultyMultiplier(QuestDifficulty.MEDIUM)) + "</white>",
                        (en ? "<red>Hard:</red> " : "<red>Khó:</red> ") + "<white>x" + fmt2(config.difficultyMultiplier(QuestDifficulty.HARD)) + "</white>",
                        DIVIDER
                ),
                msg,
                false
        ));

        inv.setItem(QuestMenuLayout.STREAK_CARD_SLOT, item(
                Material.BLAZE_POWDER,
                en ? "<#f97316><bold>2. Streak Multiplier</bold></#f97316>" : "<#f97316><bold>2. Hệ Số Streak</bold></#f97316>",
                List.of(
                        DIVIDER,
                        en
                                ? "<gray>Current streak: <yellow>" + session.profile().streakCount() + " day(s)</yellow>"
                                : "<gray>Chuỗi hiện tại: <yellow>" + session.profile().streakCount() + " ngày</yellow>",
                        en
                                ? "<gray>Applied multiplier: <#10b981>x" + fmt2(streakMult) + "</#10b981>"
                                : "<gray>Hệ số áp dụng: <#10b981>x" + fmt2(streakMult) + "</#10b981>",
                        en
                                ? "<gray>Streak bonus cap: <white>+" + formatPct(config.maxStreakBonus()) + "</white>"
                                : "<gray>Trần bonus Streak: <white>+" + formatPct(config.maxStreakBonus()) + "</white>",
                        DIVIDER
                ),
                msg,
                streakMult > 1.0
        ));

        inv.setItem(QuestMenuLayout.BOOST_CARD_SLOT, item(
                Material.AMETHYST_SHARD,
                en ? "<light_purple><bold>3. Permission Booster</bold></light_purple>" : "<light_purple><bold>3. Booster Quyền</bold></light_purple>",
                List.of(
                        DIVIDER,
                        en
                                ? "<gray>Highest active tier: <light_purple>x" + fmt2(booster) + "</light_purple>"
                                : "<gray>Mức cao nhất của bạn: <light_purple>x" + fmt2(booster) + "</light_purple>",
                        en
                                ? "<gray>Permission node: <white>mcquest.boost.&lt;tier&gt;</white>"
                                : "<gray>Quyền hỗ trợ: <white>mcquest.boost.&lt;tier&gt;</white>",
                        DIVIDER
                ),
                msg,
                booster > 1.0
        ));

        inv.setItem(QuestMenuLayout.ANTI_INFLATION_CARD_SLOT, item(
                Material.SHIELD,
                en ? "<#38bdf8><bold>4. Anti-Inflation</bold></#38bdf8>" : "<#38bdf8><bold>4. Chống Lạm Phát</bold></#38bdf8>",
                List.of(
                        DIVIDER,
                        en
                                ? "<gray>Claims this cycle: <white>" + claims + "</white>"
                                : "<gray>Số lần đã nhận chu kỳ: <white>" + claims + "</white>",
                        en
                                ? "<gray>Diminishing factor: <yellow>x" + fmt2(dimFactor) + "</yellow>"
                                : "<gray>Hệ số giảm dần: <yellow>x" + fmt2(dimFactor) + "</yellow>",
                        en
                                ? "<gray>Minimum floor: <white>x" + fmt2(config.diminishingMinFactor()) + "</white>"
                                : "<gray>Sàn tối thiểu: <white>x" + fmt2(config.diminishingMinFactor()) + "</white>",
                        en
                                ? "<gray>Global max cap: <gold>x" + fmt2(config.maxTotalMultiplier()) + "</gold>"
                                : "<gray>Trần tổng tối đa: <gold>x" + fmt2(config.maxTotalMultiplier()) + "</gold>",
                        DIVIDER
                ),
                msg,
                false
        ));

        double easyFinal = plugin.rewardCalculator().computeTotalMultiplier(QuestDifficulty.EASY, session.profile().streakCount(), booster, claims, config);
        double medFinal = plugin.rewardCalculator().computeTotalMultiplier(QuestDifficulty.MEDIUM, session.profile().streakCount(), booster, claims, config);
        double hardFinal = plugin.rewardCalculator().computeTotalMultiplier(QuestDifficulty.HARD, session.profile().streakCount(), booster, claims, config);

        inv.setItem(QuestMenuLayout.SUMMARY_BEACON_SLOT, item(
                Material.BEACON,
                en
                        ? "<gradient:#10b981:#38bdf8><bold>Effective Multiplier Summary</bold></gradient>"
                        : "<gradient:#10b981:#38bdf8><bold>Tổng Hợp Thực Nhận Hiện Tại</bold></gradient>",
                List.of(
                        DIVIDER,
                        (en ? "<green>Easy:</green> " : "<green>Dễ:</green> ") + "<gold>x" + fmt2(easyFinal) + "</gold>",
                        (en ? "<gold>Medium:</gold> " : "<gold>Trung bình:</gold> ") + "<gold>x" + fmt2(medFinal) + "</gold>",
                        (en ? "<red>Hard:</red> " : "<red>Khó:</red> ") + "<gold>x" + fmt2(hardFinal) + "</gold>",
                        DIVIDER
                ),
                msg,
                true
        ));

        inv.setItem(QuestMenuLayout.BACK_SLOT, backButton(msg, en));
        return inv;
    }

    public Inventory buildLeaderboard(
            Player player,
            QuestRepository.LeaderboardMetric metric,
            List<LeaderboardEntry> entries,
            QuestFilterMode filterMode
    ) {
        McQuestConfig config = plugin.ecoConfig();
        MessageService msg = plugin.messageService();
        boolean en = "en".equalsIgnoreCase(config.language());
        QuestRepository.LeaderboardMetric activeMetric = metric == null ? QuestRepository.LeaderboardMetric.STREAK : metric;
        String metricLabel = activeMetric == QuestRepository.LeaderboardMetric.COMPLETED
                ? (en ? "Total Completed" : "Tổng Hoàn Thành")
                : (en ? "Streak" : "Chuỗi Ngày");

        QuestMenuHolder holder = new QuestMenuHolder(
                player.getUniqueId(),
                QuestMenuView.LEADERBOARD,
                filterMode,
                activeMetric,
                Map.of()
        );
        Inventory inv = Bukkit.createInventory(
                holder,
                QuestMenuLayout.OVERVIEW_SIZE,
                msg.parseRich(en
                        ? "<gradient:#facc15:#f97316><bold>♛ Leaderboard</bold></gradient> <dark_gray>┃</dark_gray> <gray>" + metricLabel + "</gray>"
                        : "<gradient:#facc15:#f97316><bold>♛ Bảng Xếp Hạng</bold></gradient> <dark_gray>┃</dark_gray> <gray>" + metricLabel + "</gray>")
        );
        holder.bindInventory(inv);

        fillBorder(inv, msg, Material.BLACK_STAINED_GLASS_PANE, Material.YELLOW_STAINED_GLASS_PANE);

        inv.setItem(4, item(
                Material.GOLDEN_HELMET,
                en
                        ? "<gradient:#facc15:#f97316><bold>Top 10 · " + metricLabel + "</bold></gradient>"
                        : "<gradient:#facc15:#f97316><bold>Top 10 · " + metricLabel + "</bold></gradient>",
                List.of(
                        DIVIDER,
                        en ? "<gray>Sorted by: <yellow>" + metricLabel + "</yellow>" : "<gray>Sắp xếp theo: <yellow>" + metricLabel + "</yellow>",
                        en ? "<gray>Click the hopper below to switch." : "<gray>Nhấn biểu tượng phễu bên dưới để đổi.",
                        DIVIDER
                ),
                msg,
                true
        ));

        for (int i = 0; i < QuestMenuLayout.LEADERBOARD_ENTRY_SLOTS.length; i++) {
            int slot = QuestMenuLayout.LEADERBOARD_ENTRY_SLOTS[i];
            if (entries != null && i < entries.size()) {
                LeaderboardEntry e = entries.get(i);
                Material icon = switch (e.rank()) {
                    case 1 -> Material.GOLD_BLOCK;
                    case 2 -> Material.IRON_BLOCK;
                    case 3 -> Material.COPPER_BLOCK;
                    default -> Material.PAPER;
                };
                String rankColor = switch (e.rank()) {
                    case 1 -> "<#facc15>";
                    case 2 -> "<#e2e8f0>";
                    case 3 -> "<#fb923c>";
                    default -> "<#94a3b8>";
                };
                inv.setItem(slot, item(
                        icon,
                        rankColor + "<bold>#" + e.rank() + "</bold></" + rankColor.substring(1) + " <white>" + esc(e.playerName()) + "</white>",
                        List.of(
                                DIVIDER,
                                (en ? "<gray>Streak: " : "<gray>Chuỗi ngày: ") + "<#facc15>" + e.streakCount() + "</#facc15> <dark_gray>(" + (en ? "Best: " : "Kỷ lục: ") + e.bestStreak() + ")</dark_gray>",
                                (en ? "<gray>Total completed: " : "<gray>Tổng hoàn thành: ") + "<#10b981>" + e.totalCompleted() + "</#10b981>",
                                DIVIDER
                        ),
                        msg,
                        e.rank() <= 3
                ));
            } else {
                inv.setItem(slot, item(
                        Material.LIGHT_GRAY_STAINED_GLASS_PANE,
                        en ? "<dark_gray>#" + (i + 1) + " · Empty</dark_gray>" : "<dark_gray>#" + (i + 1) + " · Trống</dark_gray>",
                        List.of(),
                        msg,
                        false
                ));
            }
        }

        QuestRepository.LeaderboardMetric nextMetric = activeMetric == QuestRepository.LeaderboardMetric.STREAK
                ? QuestRepository.LeaderboardMetric.COMPLETED
                : QuestRepository.LeaderboardMetric.STREAK;
        String nextLabel = nextMetric == QuestRepository.LeaderboardMetric.COMPLETED
                ? (en ? "Total Completed" : "Tổng Hoàn Thành")
                : (en ? "Streak" : "Chuỗi Ngày");
        inv.setItem(QuestMenuLayout.LEADERBOARD_SORT_SLOT, item(
                Material.HOPPER,
                en ? "<yellow><bold>⛃ Sort: " + metricLabel + "</bold></yellow>" : "<yellow><bold>⛃ Xếp Theo: " + metricLabel + "</bold></yellow>",
                List.of(
                        DIVIDER,
                        en ? "<gray>Click to switch to <white>" + nextLabel + "</white>" : "<gray>Nhấn để chuyển sang <white>" + nextLabel + "</white>",
                        DIVIDER
                ),
                msg,
                true
        ));

        inv.setItem(QuestMenuLayout.BACK_SLOT, backButton(msg, en));
        return inv;
    }

    public Inventory buildConfirmReroll(Player player, PlayerSession session, QuestCycleType cycleType, QuestFilterMode filterMode) {
        McQuestConfig config = plugin.ecoConfig();
        MessageService msg = plugin.messageService();
        boolean en = "en".equalsIgnoreCase(config.language());
        QuestMenuView view = cycleType == QuestCycleType.DAILY
                ? QuestMenuView.CONFIRM_REROLL_DAILY
                : QuestMenuView.CONFIRM_REROLL_WEEKLY;
        String cycleLabel = en
                ? (cycleType == QuestCycleType.DAILY ? "Daily" : "Weekly")
                : (cycleType == QuestCycleType.DAILY ? "Hằng ngày" : "Hằng tuần");

        QuestMenuHolder holder = new QuestMenuHolder(player.getUniqueId(), view, filterMode, Map.of());
        Inventory inv = Bukkit.createInventory(
                holder,
                QuestMenuLayout.CONFIRM_SIZE,
                msg.parseRich(en
                        ? "<gradient:#f59e0b:#ef4444><bold>↻ Confirm " + cycleLabel + " Reroll</bold></gradient>"
                        : "<gradient:#f59e0b:#ef4444><bold>↻ Xác Nhận Đổi Mới " + cycleLabel + "</bold></gradient>")
        );
        holder.bindInventory(inv);

        ItemStack filler = pane(Material.BLACK_STAINED_GLASS_PANE, msg);
        for (int i = 0; i < QuestMenuLayout.CONFIRM_SIZE; i++) {
            inv.setItem(i, filler);
        }

        PlayerCycleState state = session.cycleState(cycleType);
        int limit = config.rerollLimit(cycleType);
        int remaining = Math.max(0, limit - state.rerollsUsed());

        inv.setItem(QuestMenuLayout.CONFIRM_YES_SLOT, item(
                Material.LIME_CONCRETE,
                en ? "<#10b981><bold>✔ Confirm Reroll</bold></#10b981>" : "<#10b981><bold>✔ Xác Nhận Đổi Mới</bold></#10b981>",
                List.of(
                        DIVIDER,
                        en
                                ? "<gray>Replaces active <white>" + cycleLabel + "</white> quests."
                                : "<gray>Đổi các nhiệm vụ <white>" + cycleLabel + "</white> đang làm.",
                        en
                                ? "<gray>Uses <yellow>1 reroll</yellow> token."
                                : "<gray>Sẽ tiêu tốn <yellow>1 lượt</yellow> đổi mới.",
                        DIVIDER,
                        en ? "<green>▸ Click to confirm</green>" : "<green>▸ Nhấn để thực hiện</green>"
                ),
                msg,
                true
        ));

        inv.setItem(QuestMenuLayout.CONFIRM_INFO_SLOT, item(
                Material.PAPER,
                en ? "<yellow><bold>Reroll Info</bold></yellow>" : "<yellow><bold>Thông Tin Đổi Mới</bold></yellow>",
                List.of(
                        DIVIDER,
                        en
                                ? "<gray><green>Completed / claimed</green> quests are kept."
                                : "<gray>Nhiệm vụ <green>đã hoàn thành / đã nhận</green> được giữ nguyên.",
                        en
                                ? "<gray>Remaining: <#38bdf8>" + remaining + "/" + limit + "</#38bdf8>"
                                : "<gray>Lượt còn lại: <#38bdf8>" + remaining + "/" + limit + "</#38bdf8>",
                        DIVIDER
                ),
                msg,
                false
        ));

        inv.setItem(QuestMenuLayout.CONFIRM_CANCEL_SLOT, item(
                Material.RED_CONCRETE,
                en ? "<red><bold>✖ Cancel</bold></red>" : "<red><bold>✖ Hủy Bỏ</bold></red>",
                List.of(en ? "<gray>Return to the main quest menu." : "<gray>Quay về màn hình nhiệm vụ chính."),
                msg,
                false
        ));

        return inv;
    }

    private void populateQuestRow(
            Inventory inv,
            int[] slots,
            List<PlayerQuest> quests,
            Player player,
            PlayerSession session,
            double booster,
            McQuestConfig config,
            MessageService msg
    ) {
        boolean en = "en".equalsIgnoreCase(config.language());
        for (int i = 0; i < slots.length; i++) {
            int slot = slots[i];
            if (i < quests.size()) {
                inv.setItem(slot, buildQuestItem(player, session, quests.get(i), booster, config, msg));
            } else {
                inv.setItem(slot, item(Material.LIGHT_GRAY_STAINED_GLASS_PANE,
                        en ? "<dark_gray>· Empty ·</dark_gray>" : "<dark_gray>· Trống ·</dark_gray>",
                        List.of(), msg, false));
            }
        }
    }

    private ItemStack buildQuestItem(
            Player player,
            PlayerSession session,
            PlayerQuest quest,
            double booster,
            McQuestConfig config,
            MessageService msg
    ) {
        QuestDefinition def = plugin.questPool().findById(quest.questId()).orElse(null);
        String name = def != null ? def.name() : quest.questId();
        String desc = def != null ? def.description() : "";

        String matName = QuestIconResolver.resolveMaterialName(quest.objectiveType(), quest.targetKey(), quest.status());
        Material icon = Material.matchMaterial(matName);
        if (icon == null || !icon.isItem()) {
            icon = Material.WRITABLE_BOOK;
        }

        boolean en = "en".equalsIgnoreCase(config.language());
        boolean glint = quest.status() == QuestStatus.COMPLETED;
        String statusLabel = switch (quest.status()) {
            case ACTIVE -> en ? "<#fbbf24>● In Progress</#fbbf24>" : "<#fbbf24>● Đang thực hiện</#fbbf24>";
            case COMPLETED -> en
                    ? "<#10b981><bold>✔ Completed · Click to claim!</bold></#10b981>"
                    : "<#10b981><bold>✔ Hoàn thành · Nhấn để nhận thưởng!</bold></#10b981>";
            case CLAIMING -> en ? "<gold>⚠ Pending admin reconciliation</gold>" : "<gold>⚠ Đang chờ đối soát admin</gold>";
            case CLAIMED -> en ? "<gray>✓ Claimed</gray>" : "<gray>✓ Đã nhận thưởng</gray>";
        };

        double mult = plugin.rewardCalculator().computeTotalMultiplier(
                quest.difficulty(),
                session.profile().streakCount(),
                booster,
                session.totalClaimsInCurrentCycles(),
                config
        );

        List<String> lore = new ArrayList<>();
        lore.add(DIVIDER);
        if (!desc.isEmpty()) {
            lore.add("<gray>" + esc(desc) + "</gray>");
        }
        lore.add((en ? "<gray>Difficulty: " : "<gray>Độ khó: ") + difficultyBadge(quest.difficulty(), en));
        String bar = QuestMenuLayout.progressBarRich(quest.progress(), quest.targetAmount(), 12);
        int pct = QuestMenuLayout.percent(quest.progress(), quest.targetAmount());
        lore.add((en ? "<gray>Progress: " : "<gray>Tiến độ: ") + bar + " <white>" + quest.progress() + "/" + quest.targetAmount() + "</white> <dark_gray>(" + pct + "%)</dark_gray>");

        if (def != null) {
            lore.add("");
            double minEst = def.reward().moneyMin() * mult;
            double maxEst = def.reward().moneyMax() * mult;
            if (maxEst > 0) {
                String moneyText = Math.abs(maxEst - minEst) < 0.01
                        ? plugin.economyBridge().formatMoney(minEst)
                        : plugin.economyBridge().formatMoney(minEst) + " – " + plugin.economyBridge().formatMoney(maxEst);
                lore.add((en ? "<gray>Dynamic reward (" : "<gray>Thưởng động (")
                        + "<#38bdf8>x" + fmt2(mult) + "</#38bdf8>): <gold>" + esc(moneyText) + "</gold>");
            }
            for (RewardItemSpec rItem : def.reward().items()) {
                String itemLabel = rItem.displayName() != null
                        ? PlainTextComponentSerializer.plainText().serialize(msg.parseRich(rItem.displayName()))
                        : rItem.material();
                lore.add("<dark_gray>  ▸</dark_gray> <white>" + rItem.amount() + "x " + esc(itemLabel) + "</white>");
            }
        }
        lore.add(DIVIDER);
        lore.add(statusLabel);

        String title = quest.status() == QuestStatus.COMPLETED
                ? "<gradient:#10b981:#facc15><bold>✦ " + esc(name) + "</bold></gradient>"
                : (quest.status() == QuestStatus.CLAIMED
                        ? "<gray><strikethrough>" + esc(name) + "</strikethrough></gray>"
                        : "<#fde047><bold>" + esc(name) + "</bold></#fde047>");
        return item(icon, title, lore, msg, glint);
    }

    private String formatFilterOption(QuestFilterMode option, QuestFilterMode current, String language) {
        boolean en = "en".equalsIgnoreCase(language);
        return option == current
                ? "<#10b981>▸ " + option.label(language) + (en ? " (selected)</#10b981>" : " (đang chọn)</#10b981>")
                : "<dark_gray>  • " + option.label(language) + "</dark_gray>";
    }

    private String difficultyBadge(QuestDifficulty diff, boolean en) {
        return switch (diff) {
            case EASY -> en ? "<#10b981>[EASY]</#10b981>" : "<#10b981>[DỄ]</#10b981>";
            case MEDIUM -> en ? "<#fbbf24>[MEDIUM]</#fbbf24>" : "<#fbbf24>[TRUNG BÌNH]</#fbbf24>";
            case HARD -> en ? "<#ef4444>[HARD]</#ef4444>" : "<#ef4444>[KHÓ]</#ef4444>";
        };
    }

    private ItemStack backButton(MessageService msg, boolean en) {
        return item(
                Material.ARROW,
                en ? "<yellow><bold>← Back to Overview</bold></yellow>" : "<yellow><bold>← Quay Lại Tổng Quan</bold></yellow>",
                List.of(en ? "<gray>Click to return to the quest menu." : "<gray>Nhấn để quay về menu nhiệm vụ."),
                msg,
                false
        );
    }

    private void fillBorder(Inventory inv, MessageService msg, Material outer, Material inner) {
        ItemStack outerPane = pane(outer, msg);
        ItemStack innerPane = pane(inner, msg);
        for (int i = 0; i < inv.getSize(); i++) {
            int row = i / 9;
            int col = i % 9;
            boolean isEdge = row == 0 || row == (inv.getSize() / 9) - 1 || col == 0 || col == 8;
            inv.setItem(i, isEdge ? outerPane : innerPane);
        }
    }

    private ItemStack pane(Material mat, MessageService msg) {
        return item(mat, "<dark_gray> </dark_gray>", List.of(), msg, false);
    }

    private ItemStack playerHead(Player owner, String nameMm, List<String> loreMm, MessageService msg) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(owner);
            applyMeta(meta, nameMm, loreMm, msg, false);
            head.setItemMeta(meta);
        }
        return head;
    }

    private ItemStack item(Material material, String nameMm, List<String> loreMm, MessageService msg, boolean glint) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            applyMeta(meta, nameMm, loreMm, msg, glint);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private void applyMeta(ItemMeta meta, String nameMm, List<String> loreMm, MessageService msg, boolean glint) {
        meta.displayName(msg.parseRich("<!italic>" + nameMm));
        if (!loreMm.isEmpty()) {
            List<Component> lore = new ArrayList<>(loreMm.size());
            for (String line : loreMm) {
                lore.add(msg.parseRich("<!italic>" + line));
            }
            meta.lore(lore);
        }
        if (glint) {
            meta.setEnchantmentGlintOverride(true);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
    }

    private static String fmt2(double val) {
        return String.format(Locale.US, "%.2f", val);
    }

    private static String formatPct(double ratio) {
        return Math.round(ratio * 100.0) + "%";
    }

    private static String esc(String plain) {
        return plain == null ? "" : MiniMessage.miniMessage().escapeTags(plain);
    }
}
