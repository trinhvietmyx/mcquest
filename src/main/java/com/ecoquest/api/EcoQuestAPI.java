package com.ecoquest.api;

import com.ecoquest.model.PlayerProfile;
import com.ecoquest.model.PlayerQuest;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Public API exposed by EcoQuest for third-party integrations and commercial extensions.
 */
public interface EcoQuestAPI {

    String getApiVersion();

    List<PlayerQuest> getActiveCycleQuests(UUID playerUuid);

    Optional<PlayerProfile> getPlayerProfile(UUID playerUuid);

    void registerObjectiveHandler(ObjectiveHandler handler);

    Optional<ObjectiveHandler> getObjectiveHandler(String customKey);

    void registerRewardProvider(RewardProvider provider);

    Collection<RewardProvider> getRewardProviders();

    /**
     * Triggers progress for a custom objective registered via {@link ObjectiveHandler}.
     *
     * @return number of quests updated
     */
    int triggerCustomObjective(UUID playerUuid, String customKey, String targetKey, int amount);
}
