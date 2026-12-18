package com.ecoquest.api.event;

import com.ecoquest.model.PlayerQuest;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Fired when a player completes a quest objective.
 */
public class QuestCompleteEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final PlayerQuest quest;
    private final int streakCount;

    public QuestCompleteEvent(Player player, PlayerQuest quest, int streakCount) {
        this.player = player;
        this.quest = quest;
        this.streakCount = streakCount;
    }

    public Player getPlayer() {
        return player;
    }

    public PlayerQuest getQuest() {
        return quest;
    }

    public int getStreakCount() {
        return streakCount;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
