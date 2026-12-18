package com.ecoquest.bukkit.hook;

import java.util.UUID;

/**
 * Abstraction over server economy providers (Vault or no-op fallback).
 */
public interface EconomyBridge {

    boolean isAvailable();

    String providerName();

    boolean deposit(UUID playerUuid, String playerName, double amount);

    String formatMoney(double amount);
}
