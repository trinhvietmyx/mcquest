package com.mcquest.bukkit.hook;

import java.util.Locale;
import java.util.UUID;

/**
 * Safe fallback economy bridge when Vault or an Economy provider is absent.
 */
public final class NoOpEconomyBridge implements EconomyBridge {
    private volatile String currencySuffix;

    public NoOpEconomyBridge() {
        this("xu");
    }

    public NoOpEconomyBridge(String currencySuffix) {
        this.currencySuffix = (currencySuffix == null || currencySuffix.isBlank()) ? "xu" : currencySuffix.trim();
    }

    public static String defaultSuffixForLanguage(String language) {
        return "en".equalsIgnoreCase(language) ? "coins" : "xu";
    }

    public void setCurrencySuffix(String currencySuffix) {
        this.currencySuffix = (currencySuffix == null || currencySuffix.isBlank()) ? "xu" : currencySuffix.trim();
    }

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
        return String.format(Locale.US, "%.2f %s", amount, currencySuffix);
    }
}
