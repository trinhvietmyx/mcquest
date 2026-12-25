package com.mcquest.bukkit.gui;

import com.mcquest.storage.QuestRepository;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

/**
 * Custom InventoryHolder tagging MCQuest GUI screens, active filter, leaderboard metric, and quest slot mappings.
 */
public final class QuestMenuHolder implements InventoryHolder {
    private final UUID playerUuid;
    private final QuestMenuView view;
    private final QuestFilterMode filterMode;
    private final QuestRepository.LeaderboardMetric leaderboardMetric;
    private final Map<Integer, Long> slotToQuestRowId;
    private Inventory inventory;

    public QuestMenuHolder(UUID playerUuid, Map<Integer, Long> slotToQuestRowId) {
        this(playerUuid, QuestMenuView.OVERVIEW, QuestFilterMode.ALL, QuestRepository.LeaderboardMetric.STREAK, slotToQuestRowId);
    }

    public QuestMenuHolder(
            UUID playerUuid,
            QuestMenuView view,
            QuestFilterMode filterMode,
            Map<Integer, Long> slotToQuestRowId
    ) {
        this(playerUuid, view, filterMode, QuestRepository.LeaderboardMetric.STREAK, slotToQuestRowId);
    }

    public QuestMenuHolder(
            UUID playerUuid,
            QuestMenuView view,
            QuestFilterMode filterMode,
            QuestRepository.LeaderboardMetric leaderboardMetric,
            Map<Integer, Long> slotToQuestRowId
    ) {
        this.playerUuid = playerUuid;
        this.view = view == null ? QuestMenuView.OVERVIEW : view;
        this.filterMode = filterMode == null ? QuestFilterMode.ALL : filterMode;
        this.leaderboardMetric = leaderboardMetric == null ? QuestRepository.LeaderboardMetric.STREAK : leaderboardMetric;
        this.slotToQuestRowId = Collections.unmodifiableMap(new HashMap<>(slotToQuestRowId));
    }

    public UUID playerUuid() {
        return playerUuid;
    }

    public QuestMenuView view() {
        return view;
    }

    public QuestFilterMode filterMode() {
        return filterMode;
    }

    public QuestRepository.LeaderboardMetric leaderboardMetric() {
        return leaderboardMetric;
    }

    public OptionalLong questRowIdAt(int slot) {
        Long rowId = slotToQuestRowId.get(slot);
        return rowId == null ? OptionalLong.empty() : OptionalLong.of(rowId);
    }

    void bindInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
