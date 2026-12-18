package com.ecoquest.bukkit.gui;

import com.ecoquest.bukkit.EcoQuestPlugin;
import com.ecoquest.model.QuestCycleType;
import java.util.OptionalLong;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/**
 * Protects all EcoQuest GUI views from item theft and dispatches multi-view navigation and actions.
 */
public final class QuestMenuListener implements Listener {
    private final EcoQuestPlugin plugin;

    public QuestMenuListener(EcoQuestPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof QuestMenuHolder holder)) {
            return;
        }
        // Cancel every click (normal, shift-click from bottom inventory, number keys, offhand swap)
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || !event.getClickedInventory().equals(event.getView().getTopInventory())) {
            return;
        }

        int slot = event.getSlot();
        QuestFilterMode filter = holder.filterMode();
        switch (holder.view()) {
            case OVERVIEW -> handleOverviewClick(player, holder, slot, filter);
            case STREAK_ROADMAP, MULTIPLIER_BREAKDOWN -> {
                if (slot == QuestMenuLayout.BACK_SLOT) {
                    plugin.feedback().playTabSwitch(player);
                    plugin.openQuestMenu(player, QuestMenuView.OVERVIEW, filter);
                }
            }
            case CONFIRM_REROLL_DAILY -> handleConfirmRerollClick(player, slot, QuestCycleType.DAILY, filter);
            case CONFIRM_REROLL_WEEKLY -> handleConfirmRerollClick(player, slot, QuestCycleType.WEEKLY, filter);
        }
    }

    private void handleOverviewClick(Player player, QuestMenuHolder holder, int slot, QuestFilterMode filter) {
        if (slot == QuestMenuLayout.CLOSE_SLOT) {
            plugin.feedback().playClose(player);
            player.closeInventory();
            return;
        }
        if (slot == QuestMenuLayout.STREAK_TAB_SLOT) {
            plugin.feedback().playTabSwitch(player);
            plugin.openQuestMenu(player, QuestMenuView.STREAK_ROADMAP, filter);
            return;
        }
        if (slot == QuestMenuLayout.MULTIPLIER_TAB_SLOT) {
            plugin.feedback().playTabSwitch(player);
            plugin.openQuestMenu(player, QuestMenuView.MULTIPLIER_BREAKDOWN, filter);
            return;
        }
        if (slot == QuestMenuLayout.FILTER_SLOT) {
            QuestFilterMode next = filter.next();
            plugin.feedback().playClick(player);
            plugin.openQuestMenu(player, QuestMenuView.OVERVIEW, next);
            return;
        }
        if (slot == QuestMenuLayout.CLAIM_ALL_SLOT) {
            int claimed = plugin.claimAllCompleted(player);
            if (claimed == 0) {
                plugin.feedback().playDeny(player);
            }
            plugin.openQuestMenu(player, QuestMenuView.OVERVIEW, filter);
            return;
        }
        if (slot == QuestMenuLayout.REROLL_DAILY_SLOT) {
            plugin.feedback().playTabSwitch(player);
            plugin.openQuestMenu(player, QuestMenuView.CONFIRM_REROLL_DAILY, filter);
            return;
        }
        if (slot == QuestMenuLayout.REROLL_WEEKLY_SLOT) {
            plugin.feedback().playTabSwitch(player);
            plugin.openQuestMenu(player, QuestMenuView.CONFIRM_REROLL_WEEKLY, filter);
            return;
        }

        OptionalLong rowId = holder.questRowIdAt(slot);
        if (rowId.isPresent()) {
            boolean claimed = plugin.claimQuestByRowId(player, rowId.getAsLong());
            if (!claimed) {
                plugin.feedback().playDeny(player);
            }
            plugin.openQuestMenu(player, QuestMenuView.OVERVIEW, filter);
        }
    }

    private void handleConfirmRerollClick(Player player, int slot, QuestCycleType cycleType, QuestFilterMode filter) {
        if (slot == QuestMenuLayout.CONFIRM_CANCEL_SLOT) {
            plugin.feedback().playClick(player);
            plugin.openQuestMenu(player, QuestMenuView.OVERVIEW, filter);
            return;
        }
        if (slot == QuestMenuLayout.CONFIRM_YES_SLOT) {
            plugin.rerollCycle(player, cycleType, true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof QuestMenuHolder) {
            event.setCancelled(true);
        }
    }
}
