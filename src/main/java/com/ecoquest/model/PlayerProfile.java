package com.ecoquest.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Persistent player streak and lifetime completion profile.
 */
public record PlayerProfile(
        UUID playerUuid,
        String playerName,
        int streakCount,
        int bestStreak,
        String lastCompletedDailyCycle,
        int totalCompleted,
        Instant updatedAt
) {
    public PlayerProfile {
        Objects.requireNonNull(playerUuid, "playerUuid");
        playerName = Objects.requireNonNull(playerName, "playerName");
        streakCount = Math.max(0, streakCount);
        bestStreak = Math.max(streakCount, bestStreak);
        totalCompleted = Math.max(0, totalCompleted);
        updatedAt = updatedAt == null ? Instant.now() : updatedAt;
    }

    public static PlayerProfile initial(UUID uuid, String name, Instant now) {
        return new PlayerProfile(uuid, name, 0, 0, null, 0, now);
    }
}
