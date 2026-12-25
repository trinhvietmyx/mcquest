package com.mcquest.bukkit.command;

import com.mcquest.api.ObjectiveType;
import com.mcquest.bukkit.McQuestPlugin;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.RewardLedgerEntry;
import com.mcquest.service.PlayerSession;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Administrative /mcqadmin command handler and tab completer.
 */
public final class McQuestAdminCommand implements CommandExecutor, TabCompleter {
    private final McQuestPlugin plugin;

    public McQuestAdminCommand(McQuestPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("mcquest.admin")) {
            sender.sendMessage(plugin.messageService().format("no-permission", Map.of()));
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(plugin.messageService().format("admin-invalid-usage",
                    Map.of("usage", "/mcqadmin <reload|reset|progress|debug|pool|backup|reconcile>")));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> {
                String error = plugin.reloadSafe();
                if (error == null) {
                    sender.sendMessage(plugin.messageService().format("admin-reload-ok",
                            Map.of("count", String.valueOf(plugin.questPool().size()))));
                } else {
                    sender.sendMessage(plugin.messageService().format("admin-reload-fail",
                            Map.of("error", error)));
                }
                return true;
            }
            case "reset" -> {
                if (args.length < 3) {
                    sender.sendMessage(plugin.messageService().format("admin-invalid-usage",
                            Map.of("usage", "/mcqadmin reset <player> <daily|weekly|all>")));
                    return true;
                }
                CommandParser.ResetScope scope = CommandParser.parseResetScope(args[2]);
                if (scope == null) {
                    sender.sendMessage(plugin.messageService().format("admin-invalid-usage",
                            Map.of("usage", "/mcqadmin reset <player> <daily|weekly|all>")));
                    return true;
                }
                OfflinePlayer target = resolvePlayer(args[1]);
                if (target == null) {
                    sender.sendMessage(plugin.messageService().format("admin-player-not-found", Map.of("player", args[1])));
                    return true;
                }
                plugin.resetPlayerQuestsAsync(target.getUniqueId(), args[1], scope)
                        .thenRun(() -> Bukkit.getScheduler().runTask(plugin, () ->
                                sender.sendMessage(plugin.messageService().format("admin-reset-ok",
                                        Map.of("player", args[1], "cycle", scope.name())))));
                return true;
            }
            case "progress" -> {
                if (args.length < 4) {
                    sender.sendMessage(plugin.messageService().format("admin-invalid-usage",
                            Map.of("usage", "/mcqadmin progress <player> <questId> <amount>")));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(plugin.messageService().format("admin-player-not-found", Map.of("player", args[1])));
                    return true;
                }
                Optional<Integer> amount = CommandParser.parsePositiveAmount(args[3]);
                if (amount.isEmpty()) {
                    sender.sendMessage(plugin.messageService().format("admin-invalid-usage",
                            Map.of("usage", "/mcqadmin progress <player> <questId> <amount>")));
                    return true;
                }
                boolean updated = plugin.addAdminProgress(target, args[2], amount.get());
                if (!updated) {
                    sender.sendMessage(plugin.messageService().format("quest-claim-not-found", Map.of()));
                } else {
                    sender.sendMessage(plugin.messageService().format("admin-progress-ok", Map.of(
                            "player", target.getName(),
                            "quest", args[2],
                            "amount", String.valueOf(amount.get())
                    )));
                }
                return true;
            }
            case "debug" -> {
                if (args.length < 2) {
                    sender.sendMessage(plugin.messageService().format("admin-invalid-usage",
                            Map.of("usage", "/mcqadmin debug <player>")));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(plugin.messageService().format("admin-player-not-found", Map.of("player", args[1])));
                    return true;
                }
                Optional<PlayerSession> sOpt = plugin.sessionManager().get(target.getUniqueId());
                if (sOpt.isEmpty()) {
                    sender.sendMessage(plugin.messageService().format("loading-profile", Map.of()));
                    return true;
                }
                PlayerSession s = sOpt.get();
                sender.sendMessage("[MCQuest Debug] player=" + target.getName()
                        + " streak=" + s.profile().streakCount()
                        + " best=" + s.profile().bestStreak()
                        + " dailyKey=" + s.dailyCycleKey()
                        + " weeklyKey=" + s.weeklyCycleKey());
                for (PlayerQuest q : s.allCycleQuests()) {
                    sender.sendMessage(" - row=" + q.id() + " quest=" + q.questId()
                            + " status=" + q.status() + " progress=" + q.progress() + "/" + q.targetAmount()
                            + (q.claimToken() != null ? " token=" + q.claimToken() : ""));
                }
                return true;
            }
            case "pool" -> {
                var pool = plugin.questPool();
                int daily = pool.byCycle(QuestCycleType.DAILY).size();
                int weekly = pool.byCycle(QuestCycleType.WEEKLY).size();
                Map<ObjectiveType, Integer> byType = new EnumMap<>(ObjectiveType.class);
                for (QuestDefinition def : pool.all().values()) {
                    byType.merge(def.objective().type(), 1, Integer::sum);
                }
                sender.sendMessage("[MCQuest Pool] total=" + pool.size() + " daily=" + daily + " weekly=" + weekly
                        + " types=" + byType);
                return true;
            }
            case "backup" -> {
                plugin.backupDatabaseAsync().whenComplete((path, ex) -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (ex != null) {
                        sender.sendMessage(plugin.messageService().format("admin-backup-fail",
                                Map.of("error", ex.getMessage() == null ? "unknown" : ex.getMessage())));
                    } else {
                        sender.sendMessage(plugin.messageService().format("admin-backup-ok",
                                Map.of("path", path.toString())));
                    }
                }));
                return true;
            }
            case "reconcile" -> {
                if (args.length < 2) {
                    sender.sendMessage(plugin.messageService().format("admin-invalid-usage",
                            Map.of("usage", "/mcqadmin reconcile <list|mark-delivered|retry> [claimToken]")));
                    return true;
                }
                handleReconcile(sender, args);
                return true;
            }
            default -> {
                sender.sendMessage(plugin.messageService().format("admin-invalid-usage",
                        Map.of("usage", "/mcqadmin <reload|reset|progress|debug|pool|backup|reconcile>")));
                return true;
            }
        }
    }

    private void handleReconcile(CommandSender sender, String[] args) {
        String action = args[1].toLowerCase(Locale.ROOT);
        if ("list".equals(action)) {
            plugin.databaseManager().supplyAsync(() -> plugin.claimService().listPendingReconciliations())
                    .thenAccept(entries -> Bukkit.getScheduler().runTask(plugin, () -> {
                        if (entries.isEmpty()) {
                            sender.sendMessage(plugin.messageService().format("admin-reconcile-empty", Map.of()));
                            return;
                        }
                        sender.sendMessage("[MCQuest Reconcile] Pending CLAIMING entries (" + entries.size() + "):");
                        for (RewardLedgerEntry e : entries) {
                            sender.sendMessage(" - token=" + e.claimToken() + " player=" + e.playerName()
                                    + " quest=" + e.questId() + " money=" + e.moneyAmount() + " status=" + e.status());
                        }
                    }));
            return;
        }
        if (args.length < 3 || (!"mark-delivered".equals(action) && !"retry".equals(action))) {
            sender.sendMessage(plugin.messageService().format("admin-invalid-usage",
                    Map.of("usage", "/mcqadmin reconcile <list|mark-delivered|retry> <claimToken>")));
            return;
        }
        String token = args[2];
        plugin.reconcileAsync(action, token).thenAccept(ok -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (ok) {
                sender.sendMessage(plugin.messageService().format("admin-reconcile-done",
                        Map.of("token", token, "action", action)));
            } else {
                sender.sendMessage(plugin.messageService().format("quest-claim-not-found", Map.of()));
            }
        }));
    }

    private OfflinePlayer resolvePlayer(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online;
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        if (cached != null) {
            return cached;
        }
        return null;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("mcquest.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return filterPrefix(List.of("reload", "reset", "progress", "debug", "pool", "backup", "reconcile"), args[0]);
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (List.of("reset", "progress", "debug").contains(sub)) {
                List<String> names = Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
                return filterPrefix(names, args[1]);
            }
            if ("reconcile".equals(sub)) {
                return filterPrefix(List.of("list", "mark-delivered", "retry"), args[1]);
            }
        }
        if (args.length == 3 && "reset".equalsIgnoreCase(args[0])) {
            return filterPrefix(List.of("daily", "weekly", "all"), args[2]);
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
