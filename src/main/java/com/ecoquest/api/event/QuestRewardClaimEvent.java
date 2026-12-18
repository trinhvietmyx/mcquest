package com.ecoquest.api.event;

import com.ecoquest.model.ComputedReward;
import com.ecoquest.model.PlayerQuest;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Fired right before a player claims a completed quest's dynamically computed reward.
 */
public class QuestRewardClaimEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final PlayerQuest quest;
    private final ComputedReward computedReward;
    private boolean cancelled;

    public QuestRewardClaimEvent(Player player, PlayerQuest quest, ComputedReward computedReward) {
        this.player = player;
        this.quest = quest;
        this.computedReward = computedReward;
    }

    public Player getPlayer() {
        return player;
    }

    public PlayerQuest getQuest() {
        return quest;
    }

    public ComputedReward getComputedReward() {
        return computedReward;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
