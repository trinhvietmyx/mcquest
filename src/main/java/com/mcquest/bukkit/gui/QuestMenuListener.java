package com.mcquest.bukkit.gui;

import com.mcquest.bukkit.McQuestPlugin;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.QuestStatus;
import com.mcquest.storage.QuestRepository;
import java.util.Map;
import java.util.OptionalLong;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/**
 * Protects all MCQuest GUI views from item theft and dispatches multi-view navigation and actions.
 */
public final class QuestMenuListener implements Listener {
    private final McQuestPlugin plugin;

    public QuestMenuListener(McQuestPlugin plugin) {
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
            case LEADERBOARD -> {
                if (slot == QuestMenuLayout.BACK_SLOT) {
                    plugin.feedback().playTabSwitch(player);
                    plugin.openQuestMenu(player, QuestMenuView.OVERVIEW, filter);
                } else if (slot == QuestMenuLayout.LEADERBOARD_SORT_SLOT) {
                    QuestRepository.LeaderboardMetric next = holder.leaderboardMetric() == QuestRepository.LeaderboardMetric.STREAK
                            ? QuestRepository.LeaderboardMetric.COMPLETED
                            : QuestRepository.LeaderboardMetric.STREAK;
                    plugin.feedback().playClick(player);
                    plugin.openLeaderboardMenu(player, next, filter);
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
        if (slot == QuestMenuLayout.SOUND_TOGGLE_SLOT) {
            boolean enabled = plugin.toggleSoundPreference(player.getUniqueId());
            if (enabled) {
                plugin.feedback().playClick(player);
            }
            player.sendMessage(plugin.messageService().format(enabled ? "toggle-sound-on" : "toggle-sound-off", Map.of()));
            plugin.openQuestMenu(player, QuestMenuView.OVERVIEW, filter);
            return;
        }
        if (slot == QuestMenuLayout.BOSSBAR_TOGGLE_SLOT) {
            boolean enabled = plugin.toggleBossbarPreference(player.getUniqueId());
            plugin.feedback().playClick(player);
            player.sendMessage(plugin.messageService().format(enabled ? "toggle-bossbar-on" : "toggle-bossbar-off", Map.of()));
            plugin.openQuestMenu(player, QuestMenuView.OVERVIEW, filter);
            return;
        }
        if (slot == QuestMenuLayout.LEADERBOARD_TAB_SLOT) {
            plugin.feedback().playTabSwitch(player);
            plugin.openLeaderboardMenu(player, QuestRepository.LeaderboardMetric.STREAK, filter);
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
            plugin.claimAllCompletedAsync(player).thenAccept(claimed -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                if (claimed == 0) {
                    plugin.feedback().playDeny(player);
                }
                if (player.getOpenInventory().getTopInventory().getHolder() instanceof QuestMenuHolder) {
                    plugin.openQuestMenu(player, QuestMenuView.OVERVIEW, filter);
                }
            }));
            return;
        }
        if (slot == QuestMenuLayout.REROLL_DAILY_SLOT) {
            if (!player.hasPermission("mcquest.reroll")) {
                plugin.feedback().playDeny(player);
                player.sendMessage(plugin.messageService().format("no-permission", Map.of()));
                return;
            }
            plugin.feedback().playTabSwitch(player);
            plugin.openQuestMenu(player, QuestMenuView.CONFIRM_REROLL_DAILY, filter);
            return;
        }
        if (slot == QuestMenuLayout.REROLL_WEEKLY_SLOT) {
            if (!player.hasPermission("mcquest.reroll")) {
                plugin.feedback().playDeny(player);
                player.sendMessage(plugin.messageService().format("no-permission", Map.of()));
                return;
            }
            plugin.feedback().playTabSwitch(player);
            plugin.openQuestMenu(player, QuestMenuView.CONFIRM_REROLL_WEEKLY, filter);
            return;
        }

        OptionalLong rowId = holder.questRowIdAt(slot);
        if (rowId.isPresent()) {
            long targetRowId = rowId.getAsLong();
            PlayerQuest clickedQuest = plugin.sessionManager().get(player.getUniqueId())
                    .flatMap(s -> s.allCycleQuests().stream().filter(q -> q.id() == targetRowId).findFirst())
                    .orElse(null);
            if (clickedQuest != null && clickedQuest.status() == QuestStatus.ACTIVE) {
                String qName = plugin.questPool().findById(clickedQuest.questId())
                        .map(QuestDefinition::name).orElse(clickedQuest.questId());
                plugin.feedback().playClick(player);
                player.sendMessage(plugin.messageService().format("quest-still-active", Map.of(
                        "name", qName,
                        "progress", String.valueOf(clickedQuest.progress()),
                        "target", String.valueOf(clickedQuest.targetAmount())
                )));
                return;
            }
            if (clickedQuest != null && clickedQuest.status() == QuestStatus.CLAIMED) {
                String qName = plugin.questPool().findById(clickedQuest.questId())
                        .map(QuestDefinition::name).orElse(clickedQuest.questId());
                plugin.feedback().playClick(player);
                player.sendMessage(plugin.messageService().format("quest-already-claimed", Map.of("name", qName)));
                return;
            }
            plugin.claimQuestByRowIdAsync(player, targetRowId).thenAccept(claimed -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                if (!claimed) {
                    plugin.feedback().playDeny(player);
                }
                if (player.getOpenInventory().getTopInventory().getHolder() instanceof QuestMenuHolder) {
                    plugin.openQuestMenu(player, QuestMenuView.OVERVIEW, filter);
                }
            }));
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
