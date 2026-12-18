package com.ecoquest.bukkit;

import com.ecoquest.api.EcoQuestAPI;
import com.ecoquest.api.ObjectiveHandler;
import com.ecoquest.api.ObjectiveType;
import com.ecoquest.api.RewardProvider;
import com.ecoquest.model.PlayerProfile;
import com.ecoquest.model.PlayerQuest;
import com.ecoquest.service.PlayerSession;
import com.ecoquest.service.PlayerSessionManager;
import com.ecoquest.service.QuestProgressService;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Default implementation of {@link EcoQuestAPI}.
 */
public final class EcoQuestApiImpl implements EcoQuestAPI {
    private final String apiVersion;
    private final PlayerSessionManager sessionManager;
    private final QuestProgressService progressService;
    private final ProgressDispatcher progressDispatcher;
    private final Map<String, RewardProvider> rewardProviders = new ConcurrentHashMap<>();

    public EcoQuestApiImpl(
            String apiVersion,
            PlayerSessionManager sessionManager,
            QuestProgressService progressService,
            ProgressDispatcher progressDispatcher
    ) {
        this.apiVersion = apiVersion;
        this.sessionManager = sessionManager;
        this.progressService = progressService;
        this.progressDispatcher = progressDispatcher;
    }

    @Override
    public String getApiVersion() {
        return apiVersion;
    }

    @Override
    public List<PlayerQuest> getActiveCycleQuests(UUID playerUuid) {
        return sessionManager.get(playerUuid)
                .map(PlayerSession::allCycleQuests)
                .orElse(List.of());
    }

    @Override
    public Optional<PlayerProfile> getPlayerProfile(UUID playerUuid) {
        return sessionManager.get(playerUuid).map(PlayerSession::profile);
    }

    @Override
    public void registerObjectiveHandler(ObjectiveHandler handler) {
        progressService.registerCustomHandler(handler);
    }

    @Override
    public Optional<ObjectiveHandler> getObjectiveHandler(String customKey) {
        return progressService.findCustomHandler(customKey);
    }

    @Override
    public void registerRewardProvider(RewardProvider provider) {
        Objects.requireNonNull(provider, "provider");
        rewardProviders.put(provider.id(), provider);
    }

    @Override
    public Collection<RewardProvider> getRewardProviders() {
        return Collections.unmodifiableCollection(rewardProviders.values());
    }

    @Override
    public int triggerCustomObjective(UUID playerUuid, String customKey, String targetKey, int amount) {
        if (progressDispatcher == null) {
            return 0;
        }
        Player player = Bukkit.getServer() != null ? Bukkit.getPlayer(playerUuid) : null;
        if (player == null) {
            return 0;
        }
        return progressDispatcher.dispatch(player, ObjectiveType.CUSTOM, customKey, targetKey, amount);
    }

    @FunctionalInterface
    public interface ProgressDispatcher {
        int dispatch(Player player, ObjectiveType type, String customKey, String targetKey, int amount);
    }
}
