package com.ecoquest.bukkit;

import com.ecoquest.api.EcoQuestProvider;
import com.ecoquest.api.ObjectiveType;
import com.ecoquest.api.event.QuestCompleteEvent;
import com.ecoquest.api.event.QuestProgressEvent;
import com.ecoquest.api.event.QuestRewardClaimEvent;
import com.ecoquest.bukkit.command.CommandParser;
import com.ecoquest.bukkit.command.EcoQuestAdminCommand;
import com.ecoquest.bukkit.command.QuestCommand;
import com.ecoquest.bukkit.gui.QuestFilterMode;
import com.ecoquest.bukkit.gui.QuestMenuGui;
import com.ecoquest.bukkit.gui.QuestMenuListener;
import com.ecoquest.bukkit.gui.QuestMenuView;
import com.ecoquest.bukkit.hook.EconomyBridge;
import com.ecoquest.bukkit.hook.HookBootstrap;
import com.ecoquest.bukkit.hud.QuestFeedbackService;
import com.ecoquest.bukkit.listener.PlayerSessionListener;
import com.ecoquest.bukkit.listener.PlaytimeTrackerTask;
import com.ecoquest.bukkit.listener.QuestObjectiveListener;
import com.ecoquest.bukkit.reward.BukkitRewardExecutor;
import com.ecoquest.config.ConfigLoader;
import com.ecoquest.config.ConfigValidationException;
import com.ecoquest.config.EcoQuestConfig;
import com.ecoquest.config.MessageService;
import com.ecoquest.config.QuestPoolConfig;
import com.ecoquest.model.ComputedReward;
import com.ecoquest.model.PlayerQuest;
import com.ecoquest.model.QuestCycleType;
import com.ecoquest.model.QuestDefinition;
import com.ecoquest.model.QuestStatus;
import com.ecoquest.model.RewardLedgerEntry;
import com.ecoquest.service.CycleClock;
import com.ecoquest.service.DynamicRewardCalculator;
import com.ecoquest.service.PlacedBlockTracker;
import com.ecoquest.service.PlayerSession;
import com.ecoquest.service.PlayerSessionManager;
import com.ecoquest.service.QuestAssignmentService;
import com.ecoquest.service.QuestProgressService;
import com.ecoquest.service.RewardClaimService;
import com.ecoquest.service.StreakService;
import com.ecoquest.storage.DatabaseManager;
import com.ecoquest.storage.SqliteQuestRepository;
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
import org.bukkit.Bukkit;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Main Paper entrypoint for EcoQuest.
 */
public class EcoQuestPlugin extends JavaPlugin {
    private static final DateTimeFormatter BACKUP_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);

    private volatile EcoQuestConfig ecoConfig;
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
    private volatile DynamicRewardCalculator rewardCalculator;
    private RewardClaimService claimService;
    private EconomyBridge economyBridge;
    private BukkitRewardExecutor rewardExecutor;
    private QuestFeedbackService feedbackService;
    private QuestMenuGui menuGui;
    private EcoQuestApiImpl apiImpl;
    private BukkitTask playtimeTask;

    @Override
    public void onEnable() {
        saveDefaultFiles();
        try {
            loadConfigurations();
        } catch (ConfigValidationException | IOException | InvalidConfigurationException ex) {
            getLogger().severe("Failed to load EcoQuest configuration: " + ex.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        Path dbFile = getDataFolder().toPath().resolve("ecoquest.db");
        this.databaseManager = new DatabaseManager(dbFile);
        try {
            this.databaseManager.initialize();
        } catch (SQLException ex) {
            getLogger().severe("Failed to initialize EcoQuest SQLite storage: " + ex.getMessage());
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
        this.rewardCalculator = new DynamicRewardCalculator(streakService);
        this.claimService = new RewardClaimService(repository);
        this.economyBridge = HookBootstrap.initEconomy(this);
        this.rewardExecutor = new BukkitRewardExecutor(this, economyBridge);
        this.feedbackService = new QuestFeedbackService(this);
        this.menuGui = new QuestMenuGui(this);

        this.apiImpl = new EcoQuestApiImpl(
                getPluginMeta().getVersion(),
                sessionManager,
                progressService,
                this::handleObjectiveProgress
        );
        EcoQuestProvider.register(apiImpl);
        HookBootstrap.initPlaceholderApi(this);

        var pm = getServer().getPluginManager();
        pm.registerEvents(new PlayerSessionListener(this), this);
        pm.registerEvents(new QuestObjectiveListener(this, placedBlockTracker), this);
        pm.registerEvents(new QuestMenuListener(this), this);

        var questCmd = getCommand("quest");
        if (questCmd != null) {
            QuestCommand qc = new QuestCommand(this);
            questCmd.setExecutor(qc);
            questCmd.setTabCompleter(qc);
        }
        var adminCmd = getCommand("eqadmin");
        if (adminCmd != null) {
            EcoQuestAdminCommand ac = new EcoQuestAdminCommand(this);
            adminCmd.setExecutor(ac);
            adminCmd.setTabCompleter(ac);
        }

        startPlaytimeTask();

        getLogger().info("EcoQuest v" + getPluginMeta().getVersion() + " enabled ("
                + questPool.size() + " quests loaded, language=" + ecoConfig.language()
                + ", economy=" + economyBridge.providerName() + ").");
    }

    @Override
    public void onDisable() {
        if (playtimeTask != null) {
            playtimeTask.cancel();
            playtimeTask = null;
        }
        EcoQuestProvider.unregister();
        if (feedbackService != null) {
            feedbackService.clearAll();
        }
        if (sessionManager != null) {
            sessionManager.clearAll();
        }
        if (databaseManager != null) {
            databaseManager.flushAndClose(Duration.ofSeconds(5));
        }
        getLogger().info("EcoQuest disabled cleanly.");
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
            this.cycleClock = CycleClock.fromConfig(ecoConfig);
            this.streakService = new StreakService(cycleClock);
            this.rewardCalculator = new DynamicRewardCalculator(streakService);
            startPlaytimeTask();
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
        menuGui.open(player, sessionOpt.get(), view, filterMode);
    }

    public boolean claimQuestByRowId(Player player, long questRowId) {
        Optional<PlayerSession> sessionOpt = sessionManager.get(player.getUniqueId());
        if (sessionOpt.isEmpty()) {
            player.sendMessage(messageService.format("loading-profile", Map.of()));
            return false;
        }
        PlayerSession session = sessionOpt.get();
        PlayerQuest target = session.allCycleQuests().stream()
                .filter(q -> q.id() == questRowId)
                .findFirst()
                .orElse(null);
        if (target == null) {
            player.sendMessage(messageService.format("quest-claim-not-found", Map.of()));
            return false;
        }
        return executeClaim(player, session, target);
    }

    public boolean claimQuestById(Player player, String questId) {
        Optional<PlayerSession> sessionOpt = sessionManager.get(player.getUniqueId());
        if (sessionOpt.isEmpty()) {
            player.sendMessage(messageService.format("loading-profile", Map.of()));
            return false;
        }
        PlayerSession session = sessionOpt.get();
        PlayerQuest target = session.allCycleQuests().stream()
                .filter(q -> q.questId().equalsIgnoreCase(questId))
                .findFirst()
                .orElse(null);
        if (target == null) {
            player.sendMessage(messageService.format("quest-claim-not-found", Map.of()));
            return false;
        }
        return executeClaim(player, session, target);
    }

    public int claimAllCompleted(Player player) {
        Optional<PlayerSession> sessionOpt = sessionManager.get(player.getUniqueId());
        if (sessionOpt.isEmpty()) {
            player.sendMessage(messageService.format("loading-profile", Map.of()));
            return 0;
        }
        PlayerSession session = sessionOpt.get();
        List<PlayerQuest> completed = session.allCycleQuests().stream()
                .filter(q -> q.status() == QuestStatus.COMPLETED)
                .toList();
        if (completed.isEmpty()) {
            player.sendMessage(messageService.format("quest-claim-none", Map.of()));
            return 0;
        }
        int claimed = 0;
        for (PlayerQuest q : completed) {
            if (executeClaim(player, session, q)) {
                claimed++;
            }
        }
        return claimed;
    }

    private boolean executeClaim(Player player, PlayerSession session, PlayerQuest quest) {
        if (quest.status() == QuestStatus.CLAIMING) {
            player.sendMessage(messageService.format("quest-claim-stuck", Map.of(
                    "token", quest.claimToken() == null ? "unknown" : quest.claimToken()
            )));
            return false;
        }
        if (quest.status() != QuestStatus.COMPLETED) {
            player.sendMessage(messageService.format("quest-claim-not-found", Map.of()));
            return false;
        }
        QuestDefinition def = questPool.findById(quest.questId()).orElse(null);
        if (def == null) {
            player.sendMessage(messageService.format("quest-claim-not-found", Map.of()));
            return false;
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
            return false;
        }

        RewardClaimService.ClaimResult result = claimService.claim(
                session,
                quest,
                def,
                player.getName(),
                reward,
                (d, q, r) -> rewardExecutor.deliverOnMainThread(player, d, q, r),
                r -> rewardExecutor.checkInventorySpaceIfRequired(player, r),
                Instant.now()
        );

        switch (result.status()) {
            case SUCCESS -> {
                feedbackService.playClaim(player);
                player.sendMessage(messageService.format("quest-claimed", Map.of(
                        "name", def.name(),
                        "reward", rewardExecutor.describeReward(reward)
                )));
                return true;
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
        return false;
    }

    public void rerollCycle(Player player, QuestCycleType cycleType, boolean reopenMenu) {
        sessionManager.rerollAsync(player.getUniqueId(), cycleType, ecoConfig, questPool, Instant.now())
                .thenAccept(outcome -> Bukkit.getScheduler().runTask(this, () -> {
                    if (!player.isOnline()) return;
                    String cycleLabel = cycleType == QuestCycleType.DAILY ? "Hằng ngày" : "Hằng tuần";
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
                .resolve("ecoquest-backup-" + BACKUP_TS.format(Instant.now()) + ".db");
        return databaseManager.supplyAsync(() -> {
            repository.backupTo(backupPath);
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
            if (ok && entry.isPresent()) {
                UUID uuid = entry.get().playerUuid();
                Player online = Bukkit.getServer() != null ? Bukkit.getPlayer(uuid) : null;
                if (online != null) {
                    sessionManager.loadAsync(uuid, online.getName(), ecoConfig, questPool, now);
                }
            }
            return ok;
        });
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

    public EcoQuestConfig ecoConfig() {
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

    public EcoQuestApiImpl api() {
        return apiImpl;
    }
}
