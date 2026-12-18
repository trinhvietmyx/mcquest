package com.ecoquest.bukkit.listener;

import com.ecoquest.api.ObjectiveType;
import com.ecoquest.bukkit.EcoQuestPlugin;
import com.ecoquest.service.PlayerSession;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Periodically credits PLAYTIME_MINUTES progress for online players.
 */
public final class PlaytimeTrackerTask implements Runnable {
    private final EcoQuestPlugin plugin;
    private final int intervalSeconds;

    public PlaytimeTrackerTask(EcoQuestPlugin plugin, int intervalSeconds) {
        this.plugin = plugin;
        this.intervalSeconds = Math.max(5, intervalSeconds);
    }

    @Override
    public void run() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            Optional<PlayerSession> sessionOpt = plugin.sessionManager().get(player.getUniqueId());
            if (sessionOpt.isEmpty()) {
                continue;
            }
            int minutes = sessionOpt.get().addPlaytimeSecondsAndDrainMinutes(intervalSeconds);
            if (minutes > 0) {
                plugin.handleObjectiveProgress(player, ObjectiveType.PLAYTIME_MINUTES, "", "ONLINE", minutes);
            }
        }
    }
}
