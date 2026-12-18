package com.ecoquest.bukkit.listener;

import com.ecoquest.bukkit.EcoQuestPlugin;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Loads player quest profiles asynchronously on join and releases cached sessions on quit.
 */
public final class PlayerSessionListener implements Listener {
    private final EcoQuestPlugin plugin;

    public PlayerSessionListener(EcoQuestPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        String name = player.getName();

        plugin.sessionManager()
                .loadAsync(uuid, name, plugin.ecoConfig(), plugin.questPool(), Instant.now())
                .thenAccept(loaded -> {
                    if (loaded.stuckClaimCount() > 0) {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            Player online = Bukkit.getPlayer(uuid);
                            if (online != null && online.isOnline()) {
                                online.sendMessage(plugin.messageService().format(
                                        "pending-reconcile-login",
                                        Map.of("count", String.valueOf(loaded.stuckClaimCount()))
                                ));
                            }
                        });
                    }
                })
                .exceptionally(ex -> {
                    plugin.getLogger().warning("Failed to load quest profile for " + name + ": " + ex.getMessage());
                    return null;
                });
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (plugin.feedback() != null) {
            plugin.feedback().clearPlayer(event.getPlayer().getUniqueId());
        }
        plugin.sessionManager().remove(event.getPlayer().getUniqueId());
    }
}
