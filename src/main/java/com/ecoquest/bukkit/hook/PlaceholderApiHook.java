package com.ecoquest.bukkit.hook;

import com.ecoquest.bukkit.EcoQuestPlugin;
import com.ecoquest.model.QuestDifficulty;
import com.ecoquest.service.PlayerSession;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

/**
 * PlaceholderAPI expansion for %ecoquest_*% placeholders.
 */
public final class PlaceholderApiHook extends PlaceholderExpansion {
    private final EcoQuestPlugin plugin;

    public PlaceholderApiHook(EcoQuestPlugin plugin) {
        this.plugin = plugin;
    }

    public static void registerIfPresent(EcoQuestPlugin plugin) {
        if (Bukkit.getServer() == null || !Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return;
        }
        new PlaceholderApiHook(plugin).register();
        plugin.getLogger().info("Hooked into PlaceholderAPI (%ecoquest_*%).");
    }

    @Override
    public @NotNull String getIdentifier() {
        return "ecoquest";
    }

    @Override
    public @NotNull String getAuthor() {
        return "EcoQuest";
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
