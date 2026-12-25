package com.mcquest.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Snapshot entry for player streak and completion leaderboards.
 */
public record LeaderboardEntry(
        int rank,
        UUID playerUuid,
        String playerName,
        int streakCount,
        int bestStreak,
        int totalCompleted
) {
    public LeaderboardEntry {
        if (rank <= 0) {
            throw new IllegalArgumentException("rank must be > 0");
        }
        Objects.requireNonNull(playerUuid, "playerUuid");
        playerName = Objects.requireNonNull(playerName, "playerName");
        streakCount = Math.max(0, streakCount);
        bestStreak = Math.max(streakCount, bestStreak);
        totalCompleted = Math.max(0, totalCompleted);
    }
}
