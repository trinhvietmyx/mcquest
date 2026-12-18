package com.ecoquest.bukkit.gui;

import com.ecoquest.bukkit.EcoQuestPlugin;
import com.ecoquest.config.EcoQuestConfig;
import com.ecoquest.config.MessageService;
import com.ecoquest.model.PlayerCycleState;
import com.ecoquest.model.PlayerQuest;
import com.ecoquest.model.QuestCycleType;
import com.ecoquest.model.QuestDefinition;
import com.ecoquest.model.QuestDifficulty;
import com.ecoquest.model.QuestStatus;
import com.ecoquest.model.RewardItemSpec;
import com.ecoquest.service.PlayerSession;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Builds and opens the 45-slot Vietnamese EcoQuest Chest GUI.
 */
public final class QuestMenuGui {
    private final EcoQuestPlugin plugin;

    public QuestMenuGui(EcoQuestPlugin plugin) {
        this.plugin = plugin;
    }

    public Inventory build(Player player, PlayerSession session) {
        EcoQuestConfig config = plugin.ecoConfig();
        MessageService msg = plugin.messageService();
        Instant now = Instant.now();

        Map<Integer, Long> slotMap = new HashMap<>();
        List<PlayerQuest> daily = session.dailyQuests();
        List<PlayerQuest> weekly = session.weeklyQuests();

        for (int i = 0; i < Math.min(daily.size(), QuestMenuLayout.DAILY_SLOTS.length); i++) {
            slotMap.put(QuestMenuLayout.DAILY_SLOTS[i], daily.get(i).id());
        }
        for (int i = 0; i < Math.min(weekly.size(), QuestMenuLayout.WEEKLY_SLOTS.length); i++) {
            slotMap.put(QuestMenuLayout.WEEKLY_SLOTS[i], weekly.get(i).id());
        }

        QuestMenuHolder holder = new QuestMenuHolder(player.getUniqueId(), slotMap);
        Inventory inv = Bukkit.createInventory(
                holder,
                QuestMenuLayout.INVENTORY_SIZE,
                msg.parseRich(config.guiTitle())
        );
        holder.bindInventory(inv);

        ItemStack border = simpleItem(Material.GRAY_STAINED_GLASS_PANE, "<dark_gray> </dark_gray>", List.of(), msg);
        for (int i = 0; i < QuestMenuLayout.INVENTORY_SIZE; i++) {
            inv.setItem(i, border);
        }

        // Row 0: Profile card
        double booster = plugin.rewardCalculator().resolvePermissionBooster(config, player::hasPermission);
        double baseMult = plugin.rewardCalculator().computeTotalMultiplier(
                QuestDifficulty.EASY,
                session.profile().streakCount(),
                booster,
                session.totalClaimsInCurrentCycles(),
                config
        );
        String dailyReset = QuestMenuLayout.formatDuration(plugin.cycleClock().timeUntilNextDailyReset(now));
        String weeklyReset = QuestMenuLayout.formatDuration(plugin.cycleClock().timeUntilNextWeeklyReset(now));

        inv.setItem(QuestMenuLayout.PROFILE_SLOT, simpleItem(
                Material.NETHER_STAR,
                "<gold><bold>Hồ Sơ Nhiệm Vụ</bold></gold>",
                List.of(
                        "<gray>Người chơi: <white>" + player.getName() + "</white>",
                        "<gray>Chuỗi ngày (Streak): <yellow>" + session.profile().streakCount() + " ngày</yellow> <dark_gray>(Kỷ lục: " + session.profile().bestStreak() + ")</dark_gray>",
                        "<gray>Hệ số thưởng động: <aqua>x" + String.format(Locale.US, "%.2f", baseMult) + "</aqua>",
                        "<gray>Reset Hằng ngày sau: <green>" + dailyReset + "</green>",
                        "<gray>Reset Hằng tuần sau: <green>" + weeklyReset + "</green>"
                ),
                msg
        ));

        // Row 1: Daily header & quests
        inv.setItem(QuestMenuLayout.DAILY_TAG_SLOT, simpleItem(
                Material.SUNFLOWER,
                "<yellow><bold>Nhiệm Vụ Hằng Ngày</bold></yellow>",
                List.of("<gray>Làm mới lúc <white>" + config.dailyResetHour() + ":00</white> hằng ngày."),
                msg
        ));
        for (int i = 0; i < QuestMenuLayout.DAILY_SLOTS.length; i++) {
            int slot = QuestMenuLayout.DAILY_SLOTS[i];
            if (i < daily.size()) {
                inv.setItem(slot, buildQuestItem(player, session, daily.get(i), booster, config, msg));
            } else {
                inv.setItem(slot, simpleItem(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "<dark_gray>Trống</dark_gray>", List.of(), msg));
            }
        }

        // Row 2: Weekly header & quests
        inv.setItem(QuestMenuLayout.WEEKLY_TAG_SLOT, simpleItem(
                Material.CLOCK,
                "<aqua><bold>Nhiệm Vụ Hằng Tuần</bold></aqua>",
                List.of("<gray>Giữ tiến độ xuyên suốt cả tuần."),
                msg
        ));
        for (int i = 0; i < QuestMenuLayout.WEEKLY_SLOTS.length; i++) {
            int slot = QuestMenuLayout.WEEKLY_SLOTS[i];
            if (i < weekly.size()) {
                inv.setItem(slot, buildQuestItem(player, session, weekly.get(i), booster, config, msg));
            } else {
                inv.setItem(slot, simpleItem(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "<dark_gray>Trống</dark_gray>", List.of(), msg));
            }
        }

        // Row 4: Actions
        PlayerCycleState dState = session.cycleState(QuestCycleType.DAILY);
        int dRem = Math.max(0, config.dailyRerolls() - dState.rerollsUsed());
        inv.setItem(QuestMenuLayout.REROLL_DAILY_SLOT, simpleItem(
                Material.ENDER_EYE,
                "<yellow><bold>Đổi mới Nhiệm vụ Ngày</bold></yellow>",
                List.of(
                        "<gray>Thay thế các nhiệm vụ Ngày đang làm.",
                        "<gray>Lượt còn lại: <aqua>" + dRem + "/" + config.dailyRerolls() + "</aqua>"
                ),
                msg
        ));

        int unclaimed = session.countUnclaimed();
        inv.setItem(QuestMenuLayout.CLAIM_ALL_SLOT, simpleItem(
                unclaimed > 0 ? Material.CHEST_MINECART : Material.MINECART,
                unclaimed > 0 ? "<green><bold>Nhận Tất Cả Thưởng (" + unclaimed + ")</bold></green>" : "<gray>Chưa có thưởng chờ nhận</gray>",
                List.of(unclaimed > 0
                        ? "<yellow>Nhấn để nhận toàn bộ nhiệm vụ đã hoàn thành!</yellow>"
                        : "<dark_gray>Hãy hoàn thành nhiệm vụ để nhận thưởng.</dark_gray>"),
                msg
        ));

        PlayerCycleState wState = session.cycleState(QuestCycleType.WEEKLY);
        int wRem = Math.max(0, config.weeklyRerolls() - wState.rerollsUsed());
        inv.setItem(QuestMenuLayout.REROLL_WEEKLY_SLOT, simpleItem(
                Material.COMPASS,
                "<aqua><bold>Đổi mới Nhiệm vụ Tuần</bold></aqua>",
                List.of(
                        "<gray>Thay thế các nhiệm vụ Tuần đang làm.",
                        "<gray>Lượt còn lại: <aqua>" + wRem + "/" + config.weeklyRerolls() + "</aqua>"
                ),
                msg
        ));

        inv.setItem(QuestMenuLayout.CLOSE_SLOT, simpleItem(
                Material.BARRIER,
                "<red><bold>Đóng Menu</bold></red>",
                List.of("<gray>Nhấn để đóng giao diện."),
                msg
        ));

        return inv;
    }

    public void open(Player player, PlayerSession session) {
        player.openInventory(build(player, session));
    }

    private ItemStack buildQuestItem(
            Player player,
            PlayerSession session,
            PlayerQuest quest,
            double booster,
            EcoQuestConfig config,
            MessageService msg
    ) {
        QuestDefinition def = plugin.questPool().findById(quest.questId()).orElse(null);
        String name = def != null ? def.name() : quest.questId();
        String desc = def != null ? def.description() : "";

        Material icon = switch (quest.status()) {
            case ACTIVE -> Material.WRITABLE_BOOK;
            case COMPLETED -> Material.EMERALD;
            case CLAIMING -> Material.ORANGE_DYE;
            case CLAIMED -> Material.GRAY_DYE;
        };

        String statusLabel = switch (quest.status()) {
            case ACTIVE -> "<yellow>Đang thực hiện</yellow>";
            case COMPLETED -> "<green><bold>Hoàn thành · Nhấn để nhận thưởng!</bold></green>";
            case CLAIMING -> "<gold>Đang chờ đối soát admin</gold>";
            case CLAIMED -> "<gray>Đã nhận thưởng</gray>";
        };

        double mult = plugin.rewardCalculator().computeTotalMultiplier(
                quest.difficulty(),
                session.profile().streakCount(),
                booster,
                session.totalClaimsInCurrentCycles(),
                config
        );

        List<String> lore = new ArrayList<>();
        if (!desc.isEmpty()) {
            lore.add("<gray>" + desc + "</gray>");
        }
        lore.add("<gray>Độ khó: <white>" + difficultyLabel(quest.difficulty()) + "</white>");
        String bar = QuestMenuLayout.progressBar(quest.progress(), quest.targetAmount(), 10);
        int pct = QuestMenuLayout.percent(quest.progress(), quest.targetAmount());
        lore.add("<gray>Tiến độ: <green>" + bar + "</green> <white>" + quest.progress() + "/" + quest.targetAmount() + " (" + pct + "%)</white>");

        if (def != null) {
            double minEst = def.reward().moneyMin() * mult;
            double maxEst = def.reward().moneyMax() * mult;
            if (maxEst > 0) {
                String moneyText = Math.abs(maxEst - minEst) < 0.01
                        ? plugin.economyBridge().formatMoney(minEst)
                        : String.format(Locale.US, "%.0f–%.0f xu", minEst, maxEst);
                lore.add("<gray>Thưởng dự kiến (x" + String.format(Locale.US, "%.2f", mult) + "): <gold>" + moneyText + "</gold>");
            }
            for (RewardItemSpec item : def.reward().items()) {
                lore.add("<gray> · <white>" + item.amount() + "x " + item.material() + "</white>");
            }
        }
        lore.add("");
        lore.add(statusLabel);

        String titlePrefix = quest.status() == QuestStatus.COMPLETED ? "<green><bold>" : "<yellow><bold>";
        String titleClose = quest.status() == QuestStatus.COMPLETED ? "</bold></green>" : "</bold></yellow>";
        return simpleItem(icon, titlePrefix + name + titleClose, lore, msg);
    }

    private String difficultyLabel(QuestDifficulty diff) {
        return switch (diff) {
            case EASY -> "<green>Dễ</green>";
            case MEDIUM -> "<gold>Trung bình</gold>";
            case HARD -> "<red>Khó</red>";
        };
    }

    private ItemStack simpleItem(Material material, String nameMm, List<String> loreMm, MessageService msg) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(msg.parseRich("<!italic>" + nameMm));
            if (!loreMm.isEmpty()) {
                List<Component> lore = new ArrayList<>(loreMm.size());
                for (String line : loreMm) {
                    lore.add(msg.parseRich("<!italic>" + line));
                }
                meta.lore(lore);
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            item.setItemMeta(meta);
        }
        return item;
    }
}
