package com.ecoquest.bukkit.hook;

import java.util.Locale;
import java.util.UUID;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Vault Economy bridge loaded only when Vault plugin is enabled.
 */
public final class VaultEconomyBridge implements EconomyBridge {
    private final Economy economy;

    private VaultEconomyBridge(Economy economy) {
        this.economy = economy;
    }

    public static EconomyBridge createIfPresent() {
        if (Bukkit.getServer() == null || !Bukkit.getPluginManager().isPluginEnabled("Vault")) {
            return new NoOpEconomyBridge();
        }
        RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (rsp == null || rsp.getProvider() == null) {
            return new NoOpEconomyBridge();
        }
        return new VaultEconomyBridge(rsp.getProvider());
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public String providerName() {
        return economy.getName();
    }

    @Override
    public boolean deposit(UUID playerUuid, String playerName, double amount) {
        if (amount <= 0) {
            return true;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(playerUuid);
        EconomyResponse resp = economy.depositPlayer(offline, amount);
        return resp.transactionSuccess();
    }

    @Override
    public String formatMoney(double amount) {
        try {
            return economy.format(amount);
        } catch (Exception ex) {
            return String.format(Locale.US, "%.2f", amount);
        }
    }
}
