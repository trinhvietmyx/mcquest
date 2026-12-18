package com.mcquest.api;

import com.mcquest.model.ComputedReward;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestDefinition;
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
