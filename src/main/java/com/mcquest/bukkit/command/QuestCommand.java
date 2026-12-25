package com.mcquest.bukkit.command;

import com.mcquest.bukkit.McQuestPlugin;
import com.mcquest.model.LeaderboardEntry;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.QuestDifficulty;
import com.mcquest.service.PlayerSession;
import com.mcquest.storage.QuestRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Player-facing /quest command handler and tab completer.
 */
public final class QuestCommand implements CommandExecutor, TabCompleter {
    private final McQuestPlugin plugin;

    public QuestCommand(McQuestPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("mcquest.use")) {
            sender.sendMessage(plugin.messageService().format("no-permission", Map.of()));
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.messageService().format("player-only", Map.of()));
            return true;
        }

        if (args.length > 0 && "toggle".equalsIgnoreCase(args[0])) {
            handleToggle(player, args);
            return true;
        }
        if (args.length > 0 && "top".equalsIgnoreCase(args[0])) {
            handleTop(player, args);
            return true;
        }

        Optional<PlayerSession> sessionOpt = plugin.sessionManager().get(player.getUniqueId());
        if (sessionOpt.isEmpty()) {
            player.sendMessage(plugin.messageService().format("loading-profile", Map.of()));
            return true;
        }
        PlayerSession session = sessionOpt.get();

        if (args.length == 0) {
            plugin.openQuestMenu(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "claim" -> {
                if (args.length >= 2) {
                    plugin.claimQuestByIdAsync(player, args[1]);
                } else {
                    plugin.claimAllCompletedAsync(player);
                }
                return true;
            }
            case "info" -> {
                sendInfo(player, session);
                return true;
            }
            case "streak" -> {
                double boost = plugin.rewardCalculator().resolvePermissionBooster(plugin.ecoConfig(), player::hasPermission);
                double mult = plugin.rewardCalculator().computeTotalMultiplier(
                        QuestDifficulty.EASY,
                        session.profile().streakCount(),
                        boost,
                        session.totalClaimsInCurrentCycles(),
                        plugin.ecoConfig()
                );
                player.sendMessage(plugin.messageService().format("streak-info", Map.of(
                        "streak", String.valueOf(session.profile().streakCount()),
                        "best", String.valueOf(session.profile().bestStreak()),
                        "multiplier", String.format(Locale.US, "%.2f", mult)
                )));
                return true;
            }
            case "reroll" -> {
                if (!player.hasPermission("mcquest.reroll")) {
                    player.sendMessage(plugin.messageService().format("no-permission", Map.of()));
                    return true;
                }
                if (args.length < 2) {
                    player.sendMessage(plugin.messageService().format("admin-invalid-usage", Map.of("usage", "/quest reroll <daily|weekly>")));
                    return true;
                }
                Optional<QuestCycleType> cycle = CommandParser.parseCycleType(args[1]);
                if (cycle.isEmpty()) {
                    player.sendMessage(plugin.messageService().format("admin-invalid-usage", Map.of("usage", "/quest reroll <daily|weekly>")));
                    return true;
                }
                plugin.rerollCycle(player, cycle.get(), false);
                return true;
            }
            default -> {
                player.sendMessage(plugin.messageService().format("admin-invalid-usage",
                        Map.of("usage", "/quest [claim [id]|info|streak|top [streak|completed]|reroll <daily|weekly>|toggle <sound|bossbar>]")));
                return true;
            }
        }
    }

    private void handleToggle(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(plugin.messageService().format("admin-invalid-usage",
                    Map.of("usage", "/quest toggle <sound|bossbar>")));
            return;
        }
        String opt = args[1].toLowerCase(Locale.ROOT);
        if (opt.equals("sound") || opt.equals("sounds") || opt.equals("amthanh")) {
            boolean enabled = plugin.toggleSoundPreference(player.getUniqueId());
            player.sendMessage(plugin.messageService().format(
                    enabled ? "toggle-sound-on" : "toggle-sound-off", Map.of()));
            return;
        }
        if (opt.equals("bossbar") || opt.equals("bar") || opt.equals("hud")) {
            boolean enabled = plugin.toggleBossbarPreference(player.getUniqueId());
            player.sendMessage(plugin.messageService().format(
                    enabled ? "toggle-bossbar-on" : "toggle-bossbar-off", Map.of()));
            return;
        }
        player.sendMessage(plugin.messageService().format("admin-invalid-usage",
                Map.of("usage", "/quest toggle <sound|bossbar>")));
    }

    private void handleTop(Player player, String[] args) {
        QuestRepository.LeaderboardMetric metric = QuestRepository.LeaderboardMetric.STREAK;
        if (args.length >= 2) {
            String raw = args[1].toLowerCase(Locale.ROOT);
            if (raw.equals("completed") || raw.equals("total") || raw.equals("hoanthanh")) {
                metric = QuestRepository.LeaderboardMetric.COMPLETED;
            } else if (!raw.equals("streak") && !raw.equals("chuoi")) {
                player.sendMessage(plugin.messageService().format("admin-invalid-usage",
                        Map.of("usage", "/quest top [streak|completed]")));
                return;
            }
        }
        QuestRepository.LeaderboardMetric finalMetric = metric;
        boolean en = "en".equalsIgnoreCase(plugin.ecoConfig().language());
        String metricLabel = finalMetric == QuestRepository.LeaderboardMetric.COMPLETED
                ? (en ? "Total Completed" : "Tổng Hoàn Thành")
                : (en ? "Streak" : "Chuỗi Ngày");
        plugin.fetchLeaderboardAsync(finalMetric, 10).thenAccept(entries -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (entries.isEmpty()) {
                player.sendMessage(plugin.messageService().format("top-empty", Map.of()));
                return;
            }
            player.sendMessage(plugin.messageService().format("top-header", false, Map.of("metric", metricLabel)));
            for (LeaderboardEntry e : entries) {
                player.sendMessage(plugin.messageService().format("top-line", false, Map.of(
                        "rank", String.valueOf(e.rank()),
                        "player", e.playerName(),
                        "streak", String.valueOf(e.streakCount()),
                        "completed", String.valueOf(e.totalCompleted())
                )));
            }
        }));
    }

    private void sendInfo(Player player, PlayerSession session) {
        player.sendMessage(plugin.messageService().format("info-header", false, Map.of("cycle", session.dailyCycleKey())));
        for (PlayerQuest q : session.dailyQuests()) {
            sendQuestLine(player, q);
        }
        player.sendMessage(plugin.messageService().format("info-header", false, Map.of("cycle", session.weeklyCycleKey())));
        for (PlayerQuest q : session.weeklyQuests()) {
            sendQuestLine(player, q);
        }
    }

    private void sendQuestLine(Player player, PlayerQuest q) {
        String name = plugin.questPool().findById(q.questId()).map(QuestDefinition::name).orElse(q.questId());
        String statusKey = switch (q.status()) {
            case ACTIVE -> "status-active";
            case COMPLETED -> "status-completed";
            case CLAIMING -> "status-claiming";
            case CLAIMED -> "status-claimed";
        };
        player.sendMessage(plugin.messageService().format("info-line", false, Map.of(
                "name", name,
                "status", plugin.messageService().raw(statusKey, q.status().name()),
                "progress", String.valueOf(q.progress()),
                "target", String.valueOf(q.targetAmount())
        )));
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("mcquest.use")) {
            return List.of();
        }
        if (args.length == 1) {
            return filterPrefix(List.of("claim", "info", "streak", "top", "reroll", "toggle"), args[0]);
        }
        if (args.length == 2 && "top".equalsIgnoreCase(args[0])) {
            return filterPrefix(List.of("streak", "completed"), args[1]);
        }
        if (args.length == 2 && "reroll".equalsIgnoreCase(args[0])) {
            return filterPrefix(List.of("daily", "weekly"), args[1]);
        }
        if (args.length == 2 && "toggle".equalsIgnoreCase(args[0])) {
            return filterPrefix(List.of("sound", "bossbar"), args[1]);
        }
        if (args.length == 2 && "claim".equalsIgnoreCase(args[0]) && sender instanceof Player player) {
            Optional<PlayerSession> sessionOpt = plugin.sessionManager().get(player.getUniqueId());
            if (sessionOpt.isPresent()) {
                List<String> ids = sessionOpt.get().allCycleQuests().stream().map(PlayerQuest::questId).toList();
                return filterPrefix(ids, args[1]);
            }
        }
        return List.of();
    }

    private List<String> filterPrefix(List<String> candidates, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String c : candidates) {
            if (c.toLowerCase(Locale.ROOT).startsWith(lower)) {
                result.add(c);
            }
        }
        return result;
    }
}
