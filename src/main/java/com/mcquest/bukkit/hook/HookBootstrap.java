package com.mcquest.bukkit.hook;

import com.mcquest.bukkit.McQuestPlugin;
import org.bukkit.Bukkit;

/**
 * Safely bootstraps optional Vault and PlaceholderAPI hooks without loading external classes when absent.
 */
public final class HookBootstrap {
    private HookBootstrap() {
    }

    public static EconomyBridge initEconomy(McQuestPlugin plugin) {
        if (Bukkit.getServer() == null || !Bukkit.getPluginManager().isPluginEnabled("Vault")) {
            return new NoOpEconomyBridge();
        }
        try {
            Class<?> vaultClass = Class.forName("com.mcquest.bukkit.hook.VaultEconomyBridge");
            return (EconomyBridge) vaultClass.getMethod("createIfPresent").invoke(null);
        } catch (Throwable ex) {
            plugin.getLogger().warning("Vault detected but failed to hook Economy: " + ex.getMessage());
            return new NoOpEconomyBridge();
        }
    }

    public static void initPlaceholderApi(McQuestPlugin plugin) {
        if (Bukkit.getServer() == null || !Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return;
        }
        try {
            Class<?> hookClass = Class.forName("com.mcquest.bukkit.hook.PlaceholderApiHook");
            hookClass.getMethod("registerIfPresent", McQuestPlugin.class).invoke(null, plugin);
        } catch (Throwable ex) {
            plugin.getLogger().warning("PlaceholderAPI detected but failed to register expansion: " + ex.getMessage());
        }
    }
}
