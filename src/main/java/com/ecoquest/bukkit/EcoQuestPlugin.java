package com.ecoquest.bukkit;

import com.ecoquest.config.ConfigLoader;
import com.ecoquest.config.ConfigValidationException;
import com.ecoquest.config.EcoQuestConfig;
import com.ecoquest.config.MessageService;
import com.ecoquest.config.QuestPoolConfig;
import com.ecoquest.storage.DatabaseManager;
import com.ecoquest.storage.SqliteQuestRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Duration;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Main Paper entrypoint for EcoQuest.
 */
public class EcoQuestPlugin extends JavaPlugin {
    private EcoQuestConfig ecoConfig;
    private QuestPoolConfig questPool;
    private MessageService messageService;
    private DatabaseManager databaseManager;
    private SqliteQuestRepository repository;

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
        getLogger().info("EcoQuest v" + getPluginMeta().getVersion() + " enabled ("
                + questPool.size() + " quests loaded, language=" + ecoConfig.language() + ").");
    }

    @Override
    public void onDisable() {
        if (databaseManager != null) {
            databaseManager.flushAndClose(Duration.ofSeconds(5));
        }
        getLogger().info("EcoQuest disabled cleanly.");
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
}
