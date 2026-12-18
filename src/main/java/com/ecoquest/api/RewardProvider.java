package com.ecoquest.api;

import com.ecoquest.model.ComputedReward;
import com.ecoquest.model.PlayerQuest;
import com.ecoquest.model.QuestDefinition;
import org.bukkit.entity.Player;

/**
 * Service Provider Interface (SPI) for external plugins granting additional custom rewards.
 */
public interface RewardProvider {

    /**
     * @return unique provider identifier
     */
    String id();

    /**
     * Grants custom rewards on the Paper main thread when a player claims a quest.
     */
    void grant(Player player, QuestDefinition definition, PlayerQuest quest, ComputedReward computedReward);
}
