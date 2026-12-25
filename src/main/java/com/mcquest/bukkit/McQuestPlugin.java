package com.mcquest.bukkit;

import com.mcquest.api.McQuestProvider;
import com.mcquest.api.ObjectiveType;
import com.mcquest.api.event.QuestCompleteEvent;
import com.mcquest.api.event.QuestProgressEvent;
import com.mcquest.api.event.QuestRewardClaimEvent;
import com.mcquest.bukkit.command.CommandParser;
import com.mcquest.bukkit.command.McQuestAdminCommand;
import com.mcquest.bukkit.command.QuestCommand;
import com.mcquest.bukkit.gui.QuestFilterMode;
import com.mcquest.bukkit.gui.QuestMenuGui;
import com.mcquest.bukkit.gui.QuestMenuListener;
import com.mcquest.bukkit.gui.QuestMenuView;
import com.mcquest.bukkit.hook.EconomyBridge;
import com.mcquest.bukkit.hook.HookBootstrap;
import com.mcquest.bukkit.hook.NoOpEconomyBridge;
import com.mcquest.bukkit.hud.QuestFeedbackService;
import com.mcquest.bukkit.listener.PlayerSessionListener;
import com.mcquest.bukkit.listener.PlaytimeTrackerTask;
import com.mcquest.bukkit.listener.QuestObjectiveListener;
import com.mcquest.bukkit.reward.BukkitRewardExecutor;
import com.mcquest.config.ConfigLoader;
import com.mcquest.config.ConfigValidationException;
import com.mcquest.config.McQuestConfig;
import com.mcquest.config.MessageService;
import com.mcquest.config.QuestPoolConfig;
import com.mcquest.model.ComputedReward;
import com.mcquest.model.LeaderboardEntry;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.QuestStatus;
import com.mcquest.model.RewardLedgerEntry;
import com.mcquest.storage.QuestRepository;
import com.mcquest.service.AfkActivityTracker;
import com.mcquest.service.CycleClock;
import com.mcquest.service.DynamicRewardCalculator;
import com.mcquest.service.PlacedBlockTracker;
import com.mcquest.service.PlayerSession;
import com.mcquest.service.PlayerSessionManager;
import com.mcquest.service.QuestAssignmentService;
import com.mcquest.service.QuestProgressService;
import com.mcquest.service.RewardClaimService;
import com.mcquest.service.StreakService;
import com.mcquest.storage.DatabaseManager;
import com.mcquest.storage.SqliteQuestRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import org.bukkit.Bukkit;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Main Paper entrypoint for MCQuest.
 */
public class McQuestPlugin extends JavaPlugin {
    private static final DateTimeFormatter BACKUP_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);

    private volatile McQuestConfig ecoConfig;
    private volatile QuestPoolConfig questPool;
    private volatile MessageService messageService;
    private DatabaseManager databaseManager;
    private SqliteQuestRepository repository;
    private volatile CycleClock cycleClock;
    private volatile StreakService streakService;
    private QuestAssignmentService assignmentService;
    private QuestProgressService progressService;
    private PlayerSessionManager sessionManager;
    private PlacedBlockTracker placedBlockTracker;
    private AfkActivityTracker afkTracker;
    private volatile DynamicRewardCalculator rewardCalculator;
    private RewardClaimService claimService;
    private EconomyBridge economyBridge;
    private BukkitRewardExecutor rewardExecutor;
    private QuestFeedbackService feedbackService;
    private QuestMenuGui menuGui;
    private McQuestApiImpl apiImpl;
    private BukkitTask playtimeTask;
    private volatile CachedLeaderboard cachedStreakTop = new CachedLeaderboard(0L, List.of());
    private volatile CachedLeaderboard cachedCompletedTop = new CachedLeaderboard(0L, List.of());
    private static final long LEADERBOARD_CACHE_TTL_MS = 30_000L;

    @Override
    public void onEnable() {
        saveDefaultFiles();
        try {
            loadConfigurations();
        } catch (ConfigValidationException | IOException | InvalidConfigurationException ex) {
            getLogger().severe("Failed to load MCQuest configuration: " + ex.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        Path dbFile = getDataFolder().toPath().resolve("mcquest.db");
        this.databaseManager = new DatabaseManager(dbFile);
        try {
            this.databaseManager.initialize();
        } catch (SQLException ex) {
            getLogger().severe("Failed to initialize MCQuest SQLite storage: " + ex.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.repository = new SqliteQuestRepository(databaseManager);
        this.cycleClock = CycleClock.fromConfig(ecoConfig);
        this.streakService = new StreakService(cycleClock);
        this.assignmentService = new QuestAssignmentService(repository, cycleClock);
        this.progressService = new QuestProgressService(streakService);
        this.sessionManager = new PlayerSessionManager(databaseManager, repository, assignmentService, cycleClock);
        this.placedBlockTracker = new PlacedBlockTracker(ecoConfig.placedBlockCacheLimit());
        this.afkTracker = new AfkActivityTracker();
        this.rewardCalculator = new DynamicRewardCalculator(streakService);
        this.claimService = new RewardClaimService(repository);
        this.economyBridge = HookBootstrap.initEconomy(this);
        this.rewardExecutor = new BukkitRewardExecutor(this, economyBridge);
        this.feedbackService = new QuestFeedbackService(this);
        this.menuGui = new QuestMenuGui(this);

        this.apiImpl = new McQuestApiImpl(
                getPluginMeta().getVersion(),
                sessionManager,
                progressService,
                this::handleObjectiveProgress
        );
        McQuestProvider.register(apiImpl);
        HookBootstrap.initPlaceholderApi(this);

        var pm = getServer().getPluginManager();
        pm.registerEvents(new PlayerSessionListener(this), this);
        pm.registerEvents(new QuestObjectiveListener(this, placedBlockTracker, afkTracker), this);
        pm.registerEvents(new QuestMenuListener(this), this);

        var questCmd = getCommand("quest");
        if (questCmd != null) {
            QuestCommand qc = new QuestCommand(this);
            questCmd.setExecutor(qc);
            questCmd.setTabCompleter(qc);
        }
        var adminCmd = getCommand("mcqadmin");
        if (adminCmd != null) {
            McQuestAdminCommand ac = new McQuestAdminCommand(this);
            adminCmd.setExecutor(ac);
            adminCmd.setTabCompleter(ac);
        }

        startPlaytimeTask();

        for (Player online : Bukkit.getOnlinePlayers()) {
            afkTracker.recordActivity(online.getUniqueId(), Instant.now());
            sessionManager.loadAsync(online.getUniqueId(), online.getName(), ecoConfig, questPool, Instant.now())
                    .exceptionally(ex -> {
                        getLogger().warning("Failed to load online player " + online.getName() + ": " + ex.getMessage());
                        return null;
                    });
        }

        getLogger().info("MCQuest v" + getPluginMeta().getVersion() + " enabled ("
                + questPool.size() + " quests loaded, language=" + ecoConfig.language()
                + ", economy=" + economyBridge.providerName() + ").");
    }

    @Override
    public void onDisable() {
        if (playtimeTask != null) {
            playtimeTask.cancel();
            playtimeTask = null;
        }
        McQuestProvider.unregister();
        if (feedbackService != null) {
            feedbackService.clearAll();
        }
        if (sessionManager != null) {
            sessionManager.clearAll();
        }
        if (afkTracker != null) {
            afkTracker.clear();
        }
        if (databaseManager != null) {
            databaseManager.flushAndClose(Duration.ofSeconds(5));
        }
        getLogger().info("MCQuest disabled cleanly.");
    }

    private void startPlaytimeTask() {
        if (playtimeTask != null) {
            playtimeTask.cancel();
        }
        long periodTicks = ecoConfig.playtimeCheckIntervalSeconds() * 20L;
        this.playtimeTask = Bukkit.getScheduler().runTaskTimer(
                this,
                new PlaytimeTrackerTask(this, ecoConfig.playtimeCheckIntervalSeconds()),
                periodTicks,
                periodTicks
        );
    }

    public synchronized String reloadSafe() {
        try {
            loadConfigurations();
            CycleClock newClock = CycleClock.fromConfig(ecoConfig);
            StreakService newStreak = new StreakService(newClock);
            this.cycleClock = newClock;
            this.streakService = newStreak;
            this.rewardCalculator = new DynamicRewardCalculator(newStreak);
            if (this.assignmentService != null) {
                this.assignmentService.updateCycleClock(newClock);
            }
            if (this.progressService != null) {
                this.progressService.updateStreakService(newStreak);
            }
            if (this.sessionManager != null) {
                this.sessionManager.updateCycleClock(newClock);
            }
            if (this.placedBlockTracker != null) {
                this.placedBlockTracker.setMaxEntries(ecoConfig.placedBlockCacheLimit());
            }
            if (this.economyBridge instanceof NoOpEconomyBridge noOp) {
                noOp.setCurrencySuffix(NoOpEconomyBridge.defaultSuffixForLanguage(ecoConfig.language()));
            }
            startPlaytimeTask();

            if (this.sessionManager != null) {
                Instant now = Instant.now();
                for (Player online : Bukkit.getOnlinePlayers()) {
                    sessionManager.refreshIfCycleChangedAsync(online.getUniqueId(), online.getName(), ecoConfig, questPool, now)
                            .exceptionally(ex -> {
                                getLogger().warning("Failed to refresh cycle after reload for " + online.getName() + ": " + ex.getMessage());
                                return false;
                            });
                }
            }
            return null;
        } catch (Exception ex) {
            return ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
        }
    }

    public void openQuestMenu(Player player) {
        openQuestMenu(player, QuestMenuView.OVERVIEW, QuestFilterMode.ALL);
    }

    public void openQuestMenu(Player player, QuestMenuView view, QuestFilterMode filterMode) {
        Optional<PlayerSession> sessionOpt = sessionManager.get(player.getUniqueId());
        if (sessionOpt.isEmpty()) {
            player.sendMessage(messageService.format("loading-profile", Map.of()));
            return;
        }
        PlayerSession session = sessionOpt.get();
        Instant now = Instant.now();
        if (sessionManager.needsCycleRollover(session, now)) {
            sessionManager.refreshIfCycleChangedAsync(player.getUniqueId(), player.getName(), ecoConfig, questPool, now)
                    .thenRun(() -> Bukkit.getScheduler().runTask(this, () -> {
                        if (!player.isOnline()) {
                            return;
                        }
                        sessionManager.get(player.getUniqueId())
                                .ifPresent(refreshed -> menuGui.open(player, refreshed, view, filterMode));
                    }))
                    .exceptionally(ex -> {
                        getLogger().warning("Failed to rollover cycle when opening menu for " + player.getName() + ": " + ex.getMessage());
                        return null;
                    });
            return;
        }
        menuGui.open(player, session, view, filterMode);
    }

    public void openLeaderboardMenu(Player player, QuestRepository.LeaderboardMetric metric, QuestFilterMode filterMode) {
        QuestRepository.LeaderboardMetric targetMetric = metric == null ? QuestRepository.LeaderboardMetric.STREAK : metric;
        fetchLeaderboardAsync(targetMetric, 10)
                .thenAccept(entries -> runOnMainThread(() -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    sessionManager.get(player.getUniqueId()).ifPresent(session ->
                            menuGui.open(player, session, QuestMenuView.LEADERBOARD, filterMode, targetMetric, entries));
                }))
                .exceptionally(ex -> {
                    getLogger().warning("Failed to load leaderboard for " + player.getName() + ": " + ex.getMessage());
                    return null;
                });
    }

    public CompletableFuture<List<LeaderboardEntry>> fetchLeaderboardAsync(QuestRepository.LeaderboardMetric metric, int limit) {
        QuestRepository.LeaderboardMetric targetMetric = metric == null ? QuestRepository.LeaderboardMetric.STREAK : metric;
        long nowMs = System.currentTimeMillis();
        CachedLeaderboard cached = targetMetric == QuestRepository.LeaderboardMetric.COMPLETED
                ? cachedCompletedTop
                : cachedStreakTop;
        if (cached.entries().size() >= Math.min(limit, 10) && !cached.entries().isEmpty()
                && (nowMs - cached.loadedAtMs()) < LEADERBOARD_CACHE_TTL_MS) {
            return CompletableFuture.completedFuture(cached.entries().subList(0, Math.min(limit, cached.entries().size())));
        }
        return databaseManager.supplyAsync(() -> {
            List<LeaderboardEntry> loaded = repository.findTopPlayers(targetMetric, Math.max(10, limit));
            CachedLeaderboard updated = new CachedLeaderboard(System.currentTimeMillis(), loaded);
            if (targetMetric == QuestRepository.LeaderboardMetric.COMPLETED) {
                cachedCompletedTop = updated;
            } else {
                cachedStreakTop = updated;
            }
            return loaded.subList(0, Math.min(limit, loaded.size()));
        });
    }

    public boolean toggleSoundPreference(UUID uuid) {
        boolean enabled = feedbackService.toggleSound(uuid);
        sessionManager.savePreferencesAsync(feedbackService.snapshotPreferences(uuid))
                .exceptionally(ex -> {
                    getLogger().warning("Failed to persist sound preference for " + uuid + ": " + ex.getMessage());
                    return null;
                });
        return enabled;
    }

    public boolean toggleBossbarPreference(UUID uuid) {
        boolean enabled = feedbackService.toggleBossbar(uuid);
        sessionManager.savePreferencesAsync(feedbackService.snapshotPreferences(uuid))
                .exceptionally(ex -> {
                    getLogger().warning("Failed to persist bossbar preference for " + uuid + ": " + ex.getMessage());
                    return null;
                });
        return enabled;
    }

    private record CachedLeaderboard(long loadedAtMs, List<LeaderboardEntry> entries) {
    }

    public CompletableFuture<Boolean> claimQuestByRowIdAsync(Player player, long questRowId) {
        Optional<PlayerSession> sessionOpt = sessionManager.get(player.getUniqueId());
        if (sessionOpt.isEmpty()) {
            player.sendMessage(messageService.format("loading-profile", Map.of()));
            return CompletableFuture.completedFuture(false);
        }
        PlayerSession session = sessionOpt.get();
        PlayerQuest target = session.allCycleQuests().stream()
                .filter(q -> q.id() == questRowId)
                .findFirst()
                .orElse(null);
        if (target == null) {
            player.sendMessage(messageService.format("quest-claim-not-found", Map.of()));
            return CompletableFuture.completedFuture(false);
        }
        return executeClaimAsync(player, session, target);
    }

    public CompletableFuture<Boolean> claimQuestByIdAsync(Player player, String questId) {
        Optional<PlayerSession> sessionOpt = sessionManager.get(player.getUniqueId());
        if (sessionOpt.isEmpty()) {
            player.sendMessage(messageService.format("loading-profile", Map.of()));
            return CompletableFuture.completedFuture(false);
        }
        PlayerSession session = sessionOpt.get();
        PlayerQuest target = session.allCycleQuests().stream()
                .filter(q -> q.questId().equalsIgnoreCase(questId))
                .findFirst()
                .orElse(null);
        if (target == null) {
            player.sendMessage(messageService.format("quest-claim-not-found", Map.of()));
            return CompletableFuture.completedFuture(false);
        }
        return executeClaimAsync(player, session, target);
    }

    public CompletableFuture<Integer> claimAllCompletedAsync(Player player) {
        Optional<PlayerSession> sessionOpt = sessionManager.get(player.getUniqueId());
        if (sessionOpt.isEmpty()) {
            player.sendMessage(messageService.format("loading-profile", Map.of()));
            return CompletableFuture.completedFuture(0);
        }
        PlayerSession session = sessionOpt.get();
        List<PlayerQuest> completed = session.allCycleQuests().stream()
                .filter(q -> q.status() == QuestStatus.COMPLETED)
                .toList();
        if (completed.isEmpty()) {
            player.sendMessage(messageService.format("quest-claim-none", Map.of()));
            return CompletableFuture.completedFuture(0);
        }
        CompletableFuture<Integer> chain = CompletableFuture.completedFuture(0);
        for (PlayerQuest q : completed) {
            chain = chain.thenCompose(acc -> {
                if (!player.isOnline()) {
                    return CompletableFuture.completedFuture(acc);
                }
                CompletableFuture<Boolean> step = new CompletableFuture<>();
                runOnMainThread(() -> {
                    if (!player.isOnline()) {
                        step.complete(false);
                        return;
                    }
                    executeClaimAsync(player, session, q).whenComplete((ok, ex) -> {
                        if (ex != null) {
                            step.completeExceptionally(ex);
                        } else {
                            step.complete(Boolean.TRUE.equals(ok));
                        }
                    });
                });
                return step.thenApply(ok -> ok ? acc + 1 : acc);
            });
        }
        return chain;
    }

    private CompletableFuture<Boolean> executeClaimAsync(Player player, PlayerSession session, PlayerQuest quest) {
        if (quest.status() == QuestStatus.CLAIMING) {
            player.sendMessage(messageService.format("quest-claim-stuck", Map.of(
                    "token", quest.claimToken() == null ? "unknown" : quest.claimToken()
            )));
            return CompletableFuture.completedFuture(false);
        }
        if (quest.status() != QuestStatus.COMPLETED) {
            player.sendMessage(messageService.format("quest-claim-not-found", Map.of()));
            return CompletableFuture.completedFuture(false);
        }
        QuestDefinition def = questPool.findById(quest.questId()).orElse(null);
        if (def == null) {
            player.sendMessage(messageService.format("quest-claim-not-found", Map.of()));
            return CompletableFuture.completedFuture(false);
        }

        double boost = rewardCalculator.resolvePermissionBooster(ecoConfig, player::hasPermission);
        ComputedReward reward = rewardCalculator.calculate(
                def,
                session.profile().streakCount(),
                boost,
                session.totalClaimsInCurrentCycles(),
                ecoConfig
        );

        QuestRewardClaimEvent claimEvent = new QuestRewardClaimEvent(player, quest, reward);
        Bukkit.getPluginManager().callEvent(claimEvent);
        if (claimEvent.isCancelled()) {
            return CompletableFuture.completedFuture(false);
        }

        Executor dbExecutor = cmd -> databaseManager.runAsync(cmd);
        Executor mainExecutor = this::runOnMainThread;

        return claimService.claimAsync(
                session,
                quest,
                def,
                player.getName(),
                reward,
                (d, q, r) -> rewardExecutor.deliverOnMainThread(player, d, q, r),
                r -> rewardExecutor.checkInventorySpaceIfRequired(player, r),
                player::isOnline,
                dbExecutor,
                mainExecutor,
                Instant.now()
        ).thenApply(result -> {
            runOnMainThread(() -> {
                if (!player.isOnline()) {
                    return;
                }
                switch (result.status()) {
                    case SUCCESS -> {
                        feedbackService.playClaim(player);
                        player.sendMessage(messageService.format("quest-claimed", Map.of(
                                "name", def.name(),
                                "reward", rewardExecutor.describeReward(reward)
                        )));
                    }
                    case IN_FLIGHT -> player.sendMessage(messageService.format("quest-claim-in-progress", Map.of()));
                    case STUCK_CLAIMING -> player.sendMessage(messageService.format("quest-claim-stuck",
                            Map.of("token", result.claimToken() == null ? "unknown" : result.claimToken())));
                    case PRECHECK_FAILED -> player.sendMessage(messageService.format("quest-claim-full-inventory",
                            Map.of("slots", result.detail() == null ? "1" : result.detail())));
                    case NOT_CLAIMABLE -> player.sendMessage(messageService.format("quest-claim-not-found", Map.of()));
                    case UNSAFE_PLAYER_NAME, DELIVERY_FAILED -> player.sendMessage(messageService.format("quest-claim-stuck",
                            Map.of("token", result.claimToken() == null ? "unsafe" : result.claimToken())));
                }
            });
            return result.status() == RewardClaimService.ClaimOutcomeStatus.SUCCESS;
        }).exceptionally(ex -> {
            getLogger().warning("Unexpected error while claiming quest " + quest.questId() + " for " + player.getName() + ": " + ex.getMessage());
            runOnMainThread(() -> {
                if (player.isOnline()) {
                    player.sendMessage(messageService.format("quest-claim-stuck", Map.of("token", "error")));
                }
            });
            return false;
        });
    }

    private void runOnMainThread(Runnable task) {
        if (Bukkit.isPrimaryThread()) {
            task.run();
        } else {
            Bukkit.getScheduler().runTask(this, task);
        }
    }

    public void rerollCycle(Player player, QuestCycleType cycleType, boolean reopenMenu) {
        if (!player.hasPermission("mcquest.reroll")) {
            feedbackService.playDeny(player);
            player.sendMessage(messageService.format("no-permission", Map.of()));
            return;
        }
        sessionManager.rerollAsync(player.getUniqueId(), cycleType, ecoConfig, questPool, Instant.now())
                .thenAccept(outcome -> Bukkit.getScheduler().runTask(this, () -> {
                    if (!player.isOnline()) return;
                    boolean en = "en".equalsIgnoreCase(ecoConfig.language());
                    String cycleLabel = en
                            ? (cycleType == QuestCycleType.DAILY ? "Daily" : "Weekly")
                            : (cycleType == QuestCycleType.DAILY ? "Hằng ngày" : "Hằng tuần");
                    switch (outcome.status()) {
                        case SUCCESS -> {
                            feedbackService.playReroll(player);
                            player.sendMessage(messageService.format("reroll-success", Map.of(
                                    "cycle", cycleLabel,
                                    "remaining", String.valueOf(outcome.remainingRerolls())
                            )));
                        }
                        case NO_REROLLS_LEFT -> {
                            feedbackService.playDeny(player);
                            player.sendMessage(messageService.format("reroll-no-turns",
                                    Map.of("cycle", cycleLabel)));
                        }
                        case NO_ACTIVE_QUESTS -> {
                            feedbackService.playDeny(player);
                            player.sendMessage(messageService.format("reroll-no-active", Map.of()));
                        }
                    }
                    if (reopenMenu) {
                        openQuestMenu(player);
                    }
                }));
    }

    public boolean addAdminProgress(Player target, String questId, int amount) {
        Optional<PlayerSession> sessionOpt = sessionManager.get(target.getUniqueId());
        if (sessionOpt.isEmpty()) {
            return false;
        }
        PlayerSession session = sessionOpt.get();
        PlayerQuest match = session.allCycleQuests().stream()
                .filter(q -> q.questId().equalsIgnoreCase(questId) && q.status() == QuestStatus.ACTIVE)
                .findFirst()
                .orElse(null);
        if (match == null) {
            return false;
        }
        return handleObjectiveProgress(target, match.objectiveType(), "", match.targetKey(), amount) > 0;
    }

    public CompletableFuture<Void> resetPlayerQuestsAsync(UUID uuid, String playerName, CommandParser.ResetScope scope) {
        Instant now = Instant.now();
        return databaseManager.runAsync(() -> {
            if (scope == CommandParser.ResetScope.ALL) {
                repository.deleteAllQuests(uuid);
            } else if (scope == CommandParser.ResetScope.DAILY) {
                String key = cycleClock.dailyCycleKey(now);
                repository.deleteQuestsForCycle(uuid, key);
                repository.resetCycleState(uuid, key);
            } else if (scope == CommandParser.ResetScope.WEEKLY) {
                String key = cycleClock.weeklyCycleKey(now);
                repository.deleteQuestsForCycle(uuid, key);
                repository.resetCycleState(uuid, key);
            }
        }).thenCompose(v -> {
            if (Bukkit.getPlayer(uuid) != null) {
                return sessionManager.loadAsync(uuid, playerName, ecoConfig, questPool, now).thenApply(ignored -> null);
            }
            return CompletableFuture.completedFuture(null);
        });
    }

    public CompletableFuture<Path> backupDatabaseAsync() {
        Path backupPath = getDataFolder().toPath()
                .resolve("backups")
                .resolve("mcquest-backup-" + BACKUP_TS.format(Instant.now()) + ".db");
        return databaseManager.supplyAsync(() -> {
            repository.backupTo(backupPath);
            try {
                int pruned = DatabaseManager.pruneOldBackups(backupPath.getParent(), ecoConfig.maxRetainedBackups());
                if (pruned > 0) {
                    getLogger().info("Pruned " + pruned + " old backup file(s) (max-retained-files="
                            + ecoConfig.maxRetainedBackups() + ").");
                }
            } catch (IOException ex) {
                getLogger().warning("Failed to prune old backups: " + ex.getMessage());
            }
            return backupPath;
        });
    }

    public CompletableFuture<Boolean> reconcileAsync(String action, String token) {
        Instant now = Instant.now();
        return databaseManager.supplyAsync(() -> {
            Optional<RewardLedgerEntry> entry = repository.findLedgerEntry(token);
            boolean ok = "mark-delivered".equals(action)
                    ? claimService.reconcileMarkDelivered(token, now)
                    : claimService.reconcileRetry(token, now);
            return new ReconcileStep(ok, entry.map(RewardLedgerEntry::playerUuid).orElse(null));
        }).thenCompose(step -> {
            if (!step.ok() || step.playerUuid() == null) {
                return CompletableFuture.completedFuture(step.ok());
            }
            Player online = Bukkit.getServer() != null ? Bukkit.getPlayer(step.playerUuid()) : null;
            if (online == null) {
                return CompletableFuture.completedFuture(true);
            }
            return sessionManager.loadAsync(step.playerUuid(), online.getName(), ecoConfig, questPool, now)
                    .thenApply(ignored -> true);
        });
    }

    private record ReconcileStep(boolean ok, UUID playerUuid) {
    }

    public int handleObjectiveProgress(Player player, ObjectiveType type, String customKey, String targetKey, int amount) {
        if (player == null || amount <= 0 || sessionManager == null) {
            return 0;
        }
        Optional<PlayerSession> sessionOpt = sessionManager.get(player.getUniqueId());
        if (sessionOpt.isEmpty()) {
            return 0;
        }
        Instant now = Instant.now();
        PlayerSession session = sessionOpt.get();
        if (sessionManager.needsCycleRollover(session, now)) {
            sessionManager.refreshIfCycleChangedAsync(player.getUniqueId(), player.getName(), ecoConfig, questPool, now)
                    .exceptionally(ex -> {
                        getLogger().warning("Failed to rollover quest cycle for " + player.getName() + ": " + ex.getMessage());
                        return false;
                    });
            return 0;
        }

        QuestProgressService.ProgressBatchResult batch = progressService.applyProgress(
                session,
                type,
                customKey,
                targetKey,
                amount,
                ecoConfig,
                questPool,
                now,
                (quest, prev, next) -> {
                    QuestProgressEvent event = new QuestProgressEvent(player, quest, prev, next);
                    Bukkit.getPluginManager().callEvent(event);
                    return event.isCancelled()
                            ? QuestProgressService.InterceptDecision.cancel()
                            : QuestProgressService.InterceptDecision.allow(event.getNewProgress());
                }
        );

        if (batch.updates().isEmpty()) {
            return 0;
        }

        sessionManager.persistProgressUpdates(batch).exceptionally(ex -> {
            getLogger().warning("Failed to persist quest progress for " + player.getName() + ": " + ex.getMessage());
            return null;
        });

        for (QuestProgressService.QuestProgressUpdate update : batch.updates()) {
            String displayName = questPool.findById(update.quest().questId())
                    .map(QuestDefinition::name)
                    .orElse(update.quest().questId());
            player.sendActionBar(messageService.format("progress-actionbar", false, Map.of(
                    "name", displayName,
                    "progress", String.valueOf(update.newProgress()),
                    "target", String.valueOf(update.quest().targetAmount())
            )));
            if (update.completedNow()) {
                player.sendMessage(messageService.format("quest-completed", Map.of("name", displayName)));
                Bukkit.getPluginManager().callEvent(new QuestCompleteEvent(
                        player, update.quest(), session.profile().streakCount()
                ));
            }
            if (feedbackService != null) {
                feedbackService.onProgress(player, displayName, update.newProgress(), update.quest().targetAmount(), update.completedNow());
            }
        }
        if (batch.streakIncremented()) {
            double mult = streakService.streakMultiplier(session.profile().streakCount(), ecoConfig);
            player.sendMessage(messageService.format("streak-updated", Map.of(
                    "streak", String.valueOf(session.profile().streakCount()),
                    "multiplier", String.format(Locale.US, "%.2f", mult)
            )));
        }
        return batch.updates().size();
    }

    public void saveDefaultFiles() {
        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }
        saveIfMissing("config.yml");
        saveIfMissing("quests.yml");
        saveIfMissing("messages_vi.yml");
        saveIfMissing("messages_en.yml");
    }

    private void saveIfMissing(String resourceName) {
        Path target = getDataFolder().toPath().resolve(resourceName);
        if (!Files.exists(target)) {
            saveResource(resourceName, false);
        }
    }

    private void loadConfigurations() throws IOException, InvalidConfigurationException {
        Path dataDir = getDataFolder().toPath();
        ConfigLoader loader = new ConfigLoader();
        ConfigLoader.LoadedBundle bundle = loader.load(
                dataDir.resolve("config.yml"),
                dataDir.resolve("quests.yml")
        );
        for (String warning : bundle.warnings()) {
            getLogger().warning(warning);
        }
        Path langFile = dataDir.resolve("messages_" + bundle.config().language() + ".yml");
        if (!Files.exists(langFile)) {
            langFile = dataDir.resolve("messages_vi.yml");
        }
        MessageService msgs = MessageService.load(langFile);
        this.ecoConfig = bundle.config();
        this.questPool = bundle.pool();
        this.messageService = msgs;
    }

    public McQuestConfig ecoConfig() {
        return ecoConfig;
    }

    public QuestPoolConfig questPool() {
        return questPool;
    }

    public MessageService messageService() {
        return messageService;
    }

    public DatabaseManager databaseManager() {
        return databaseManager;
    }

    public SqliteQuestRepository repository() {
        return repository;
    }

    public CycleClock cycleClock() {
        return cycleClock;
    }

    public StreakService streakService() {
        return streakService;
    }

    public QuestAssignmentService assignmentService() {
        return assignmentService;
    }

    public QuestProgressService progressService() {
        return progressService;
    }

    public PlayerSessionManager sessionManager() {
        return sessionManager;
    }

    public PlacedBlockTracker placedBlockTracker() {
        return placedBlockTracker;
    }

    public AfkActivityTracker afkTracker() {
        return afkTracker;
    }

    public DynamicRewardCalculator rewardCalculator() {
        return rewardCalculator;
    }

    public RewardClaimService claimService() {
        return claimService;
    }

    public EconomyBridge economyBridge() {
        return economyBridge;
    }

    public BukkitRewardExecutor rewardExecutor() {
        return rewardExecutor;
    }

    public QuestFeedbackService feedback() {
        return feedbackService;
    }

    public McQuestApiImpl api() {
        return apiImpl;
    }
}
