package com.mcquest.bukkit.listener;

import com.mcquest.api.ObjectiveType;
import com.mcquest.bukkit.McQuestPlugin;
import com.mcquest.service.PlayerSession;
import java.time.Instant;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

/**
 * Periodically credits PLAYTIME_MINUTES progress for online players.
 */
public final class PlaytimeTrackerTask implements Runnable {
    private final McQuestPlugin plugin;
    private final int intervalSeconds;

    public PlaytimeTrackerTask(McQuestPlugin plugin, int intervalSeconds) {
        this.plugin = plugin;
        this.intervalSeconds = Math.max(5, intervalSeconds);
    }

    @Override
    public void run() {
        Instant now = Instant.now();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Optional<PlayerSession> sessionOpt = plugin.sessionManager().get(player.getUniqueId());
            if (sessionOpt.isEmpty()) {
                continue;
            }
            PlayerSession session = sessionOpt.get();
            if (plugin.sessionManager().needsCycleRollover(session, now)) {
                plugin.sessionManager()
                        .refreshIfCycleChangedAsync(player.getUniqueId(), player.getName(), plugin.ecoConfig(), plugin.questPool(), now)
                        .exceptionally(ex -> {
                            plugin.getLogger().warning("Failed to rollover quest cycle for " + player.getName() + ": " + ex.getMessage());
                            return false;
                        });
                continue;
            }
            if (plugin.ecoConfig().ignoreCreativeMode()
                    && (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR)) {
                continue;
            }
            if (plugin.ecoConfig().ignoreAfkPlaytime()
                    && plugin.afkTracker() != null
                    && plugin.afkTracker().isAfk(player.getUniqueId(), plugin.ecoConfig().afkTimeoutSeconds(), now)) {
                continue;
            }
            int minutes = session.addPlaytimeSecondsAndDrainMinutes(intervalSeconds);
            if (minutes > 0) {
                plugin.handleObjectiveProgress(player, ObjectiveType.PLAYTIME_MINUTES, "", "ONLINE", minutes);
            }
        }
    }
}
