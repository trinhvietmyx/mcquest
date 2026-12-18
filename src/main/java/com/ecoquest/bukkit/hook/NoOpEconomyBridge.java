package com.ecoquest.bukkit.hook;

import java.util.Locale;
import java.util.UUID;

/**
 * Safe fallback economy bridge when Vault or an Economy provider is absent.
 */
public final class NoOpEconomyBridge implements EconomyBridge {

    @Override
    public boolean isAvailable() {
        return false;
    }

    @Override
    public String providerName() {
        return "None";
    }

    @Override
    public boolean deposit(UUID playerUuid, String playerName, double amount) {
        return false;
    }

    @Override
    public String formatMoney(double amount) {
        return String.format(Locale.US, "%.2f xu", amount);
    }
}
