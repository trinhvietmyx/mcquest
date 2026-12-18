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
 * Protects EcoQuest GUI from any item theft/manipulation and dispatches valid slot clicks.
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
        // Cancel every click (including shift-click from bottom inventory, number keys, offhand swap)
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || !event.getClickedInventory().equals(event.getView().getTopInventory())) {
            return;
        }

        int slot = event.getSlot();
        if (slot == QuestMenuLayout.CLOSE_SLOT) {
            player.closeInventory();
            return;
        }
        if (slot == QuestMenuLayout.CLAIM_ALL_SLOT) {
            plugin.claimAllCompleted(player);
            plugin.openQuestMenu(player);
            return;
        }
        if (slot == QuestMenuLayout.REROLL_DAILY_SLOT) {
            plugin.rerollCycle(player, QuestCycleType.DAILY, true);
            return;
        }
        if (slot == QuestMenuLayout.REROLL_WEEKLY_SLOT) {
            plugin.rerollCycle(player, QuestCycleType.WEEKLY, true);
            return;
        }

        OptionalLong rowId = holder.questRowIdAt(slot);
        if (rowId.isPresent()) {
            plugin.claimQuestByRowId(player, rowId.getAsLong());
            plugin.openQuestMenu(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof QuestMenuHolder) {
            event.setCancelled(true);
        }
    }
}
