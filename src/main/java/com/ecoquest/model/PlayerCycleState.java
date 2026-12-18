package com.ecoquest.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Per-player counters scoped to a specific cycle key (daily:YYYY-MM-DD or weekly:YYYY-Www).
 */
public record PlayerCycleState(
        UUID playerUuid,
        String cycleKey,
        int rerollsUsed,
        int claimsCount
) {
    public PlayerCycleState {
        Objects.requireNonNull(playerUuid, "playerUuid");
        Objects.requireNonNull(cycleKey, "cycleKey");
        rerollsUsed = Math.max(0, rerollsUsed);
        claimsCount = Math.max(0, claimsCount);
    }

    public static PlayerCycleState empty(UUID playerUuid, String cycleKey) {
        return new PlayerCycleState(playerUuid, cycleKey, 0, 0);
    }
}
