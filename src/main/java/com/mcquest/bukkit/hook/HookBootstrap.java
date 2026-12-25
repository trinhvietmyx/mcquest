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
        String defaultSuffix = NoOpEconomyBridge.defaultSuffixForLanguage(
                plugin.ecoConfig() != null ? plugin.ecoConfig().language() : "vi"
        );
        if (Bukkit.getServer() == null || !Bukkit.getPluginManager().isPluginEnabled("Vault")) {
            return new NoOpEconomyBridge(defaultSuffix);
        }
        try {
            Class<?> vaultClass = Class.forName("com.mcquest.bukkit.hook.VaultEconomyBridge");
            EconomyBridge bridge = (EconomyBridge) vaultClass.getMethod("createIfPresent").invoke(null);
            if (bridge instanceof NoOpEconomyBridge noOp) {
                noOp.setCurrencySuffix(defaultSuffix);
            }
            return bridge;
        } catch (Throwable ex) {
            plugin.getLogger().warning("Vault detected but failed to hook Economy: " + ex.getMessage());
            return new NoOpEconomyBridge(defaultSuffix);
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
