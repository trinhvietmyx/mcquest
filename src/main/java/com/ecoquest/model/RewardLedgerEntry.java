package com.ecoquest.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Persistent audit record for atomic reward claiming and crash reconciliation.
 */
public record RewardLedgerEntry(
        String claimToken,
        UUID playerUuid,
        String playerName,
        long questRowId,
        String questId,
        String cycleKey,
        double moneyAmount,
        String itemsSummary,
        String commandsSummary,
        String status,
        String errorMessage,
        Instant createdAt,
        Instant updatedAt
) {
    public RewardLedgerEntry {
        Objects.requireNonNull(claimToken, "claimToken");
        Objects.requireNonNull(playerUuid, "playerUuid");
        Objects.requireNonNull(playerName, "playerName");
        Objects.requireNonNull(questId, "questId");
        Objects.requireNonNull(cycleKey, "cycleKey");
        itemsSummary = itemsSummary == null ? "" : itemsSummary;
        commandsSummary = commandsSummary == null ? "" : commandsSummary;
        status = Objects.requireNonNull(status, "status");
        createdAt = createdAt == null ? Instant.now() : createdAt;
        updatedAt = updatedAt == null ? createdAt : updatedAt;
    }
}
