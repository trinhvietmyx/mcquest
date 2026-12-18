package com.mcquest.bukkit.hook;

import com.mcquest.bukkit.McQuestPlugin;
import com.mcquest.model.QuestDifficulty;
import com.mcquest.service.PlayerSession;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

/**
 * PlaceholderAPI expansion for %mcquest_*% placeholders.
 */
public final class PlaceholderApiHook extends PlaceholderExpansion {
    private final McQuestPlugin plugin;

    public PlaceholderApiHook(McQuestPlugin plugin) {
        this.plugin = plugin;
    }

    public static void registerIfPresent(McQuestPlugin plugin) {
        if (Bukkit.getServer() == null || !Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return;
        }
        new PlaceholderApiHook(plugin).register();
        plugin.getLogger().info("Hooked into PlaceholderAPI (%mcquest_*%).");
    }

    @Override
    public @NotNull String getIdentifier() {
        return "mcquest";
    }

    @Override
    public @NotNull String getAuthor() {
        return "MCQuest";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer offlinePlayer, @NotNull String params) {
        if (offlinePlayer == null) {
            return PlaceholderFormatter.resolve(params, null, 1.0);
        }
        PlayerSession session = plugin.sessionManager().get(offlinePlayer.getUniqueId()).orElse(null);
        double multiplier = 1.0;
        if (session != null && offlinePlayer.isOnline() && offlinePlayer.getPlayer() != null) {
            var player = offlinePlayer.getPlayer();
            double booster = plugin.rewardCalculator().resolvePermissionBooster(plugin.ecoConfig(), player::hasPermission);
            multiplier = plugin.rewardCalculator().computeTotalMultiplier(
                    QuestDifficulty.EASY,
                    session.profile().streakCount(),
                    booster,
                    session.totalClaimsInCurrentCycles(),
                    plugin.ecoConfig()
            );
        }
        return PlaceholderFormatter.resolve(params, session, multiplier);
    }
}
