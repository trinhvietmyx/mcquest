package com.ecoquest.bukkit;

import com.ecoquest.api.EcoQuestProvider;
import com.ecoquest.api.ObjectiveType;
import com.ecoquest.api.event.QuestCompleteEvent;
import com.ecoquest.api.event.QuestProgressEvent;
import com.ecoquest.bukkit.hook.EconomyBridge;
import com.ecoquest.bukkit.hook.PlaceholderApiHook;
import com.ecoquest.bukkit.hook.VaultEconomyBridge;
import com.ecoquest.bukkit.listener.PlayerSessionListener;
import com.ecoquest.bukkit.listener.PlaytimeTrackerTask;
import com.ecoquest.bukkit.listener.QuestObjectiveListener;
import com.ecoquest.bukkit.reward.BukkitRewardExecutor;
import com.ecoquest.config.ConfigLoader;
import com.ecoquest.config.ConfigValidationException;
import com.ecoquest.config.EcoQuestConfig;
import com.ecoquest.config.MessageService;
import com.ecoquest.config.QuestPoolConfig;
import com.ecoquest.model.QuestDefinition;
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
import java.util.Map;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Main Paper entrypoint for EcoQuest.
 */
public class EcoQuestPlugin extends JavaPlugin {
    private EcoQuestConfig ecoConfig;
    private QuestPoolConfig questPool;
    private MessageService messageService;
    private DatabaseManager databaseManager;
    private SqliteQuestRepository repository;
    private CycleClock cycleClock;
    private StreakService streakService;
    private QuestAssignmentService assignmentService;
    private QuestProgressService progressService;
    private PlayerSessionManager sessionManager;
    private PlacedBlockTracker placedBlockTracker;
    private DynamicRewardCalculator rewardCalculator;
    private RewardClaimService claimService;
    private EconomyBridge economyBridge;
    private BukkitRewardExecutor rewardExecutor;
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
        this.economyBridge = VaultEconomyBridge.createIfPresent();
        this.rewardExecutor = new BukkitRewardExecutor(this, economyBridge);

        this.apiImpl = new EcoQuestApiImpl(
                getPluginMeta().getVersion(),
                sessionManager,
                progressService,
                this::handleObjectiveProgress
        );
        EcoQuestProvider.register(apiImpl);
        PlaceholderApiHook.registerIfPresent(this);

        var pm = getServer().getPluginManager();
        pm.registerEvents(new PlayerSessionListener(this), this);
        pm.registerEvents(new QuestObjectiveListener(this, placedBlockTracker), this);

        long periodTicks = ecoConfig.playtimeCheckIntervalSeconds() * 20L;
        this.playtimeTask = Bukkit.getScheduler().runTaskTimer(
                this,
                new PlaytimeTrackerTask(this, ecoConfig.playtimeCheckIntervalSeconds()),
                periodTicks,
                periodTicks
        );

        getLogger().info("EcoQuest v" + getPluginMeta().getVersion() + " enabled ("
                + questPool.size() + " quests loaded, language=" + ecoConfig.language() + ").");
    }

    @Override
    public void onDisable() {
        if (playtimeTask != null) {
            playtimeTask.cancel();
            playtimeTask = null;
        }
        EcoQuestProvider.unregister();
        if (sessionManager != null) {
            sessionManager.clearAll();
        }
        if (databaseManager != null) {
            databaseManager.flushAndClose(Duration.ofSeconds(5));
        }
        getLogger().info("EcoQuest disabled cleanly.");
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
        }
        if (batch.streakIncremented()) {
            double mult = streakService.streakMultiplier(session.profile().streakCount(), ecoConfig);
            player.sendMessage(messageService.format("streak-updated", Map.of(
                    "streak", String.valueOf(session.profile().streakCount()),
                    "multiplier", String.format("%.2f", mult)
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

    public EcoQuestApiImpl api() {
        return apiImpl;
    }
}
