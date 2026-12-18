package com.ecoquest.api.event;

import com.ecoquest.model.PlayerQuest;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Fired when a player is about to gain progress on an active quest.
 */
public class QuestProgressEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final PlayerQuest quest;
    private final int previousProgress;
    private int newProgress;
    private boolean cancelled;

    public QuestProgressEvent(Player player, PlayerQuest quest, int previousProgress, int newProgress) {
        this.player = player;
        this.quest = quest;
        this.previousProgress = previousProgress;
        this.newProgress = newProgress;
    }

    public Player getPlayer() {
        return player;
    }

    public PlayerQuest getQuest() {
        return quest;
    }

    public int getPreviousProgress() {
        return previousProgress;
    }

    public int getNewProgress() {
        return newProgress;
    }

    public void setNewProgress(int newProgress) {
        this.newProgress = newProgress;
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
