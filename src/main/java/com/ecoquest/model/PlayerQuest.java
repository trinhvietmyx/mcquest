package com.ecoquest.model;

import com.ecoquest.api.ObjectiveType;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Assigned quest instance tracked for a player within a specific cycle.
 */
public record PlayerQuest(
        long id,
        UUID playerUuid,
        String cycleKey,
        QuestCycleType cycleType,
        String questId,
        QuestDifficulty difficulty,
        ObjectiveType objectiveType,
        String targetKey,
        int targetAmount,
        int progress,
        QuestStatus status,
        String claimToken,
        Instant assignedAt,
        Instant completedAt,
        Instant claimedAt
) {
    public PlayerQuest {
        Objects.requireNonNull(playerUuid, "playerUuid");
        Objects.requireNonNull(cycleKey, "cycleKey");
        Objects.requireNonNull(cycleType, "cycleType");
        Objects.requireNonNull(questId, "questId");
        Objects.requireNonNull(difficulty, "difficulty");
        Objects.requireNonNull(objectiveType, "objectiveType");
        Objects.requireNonNull(targetKey, "targetKey");
        Objects.requireNonNull(status, "status");
        if (targetAmount <= 0) {
            throw new IllegalArgumentException("targetAmount must be > 0");
        }
        progress = Math.max(0, Math.min(progress, targetAmount));
        assignedAt = assignedAt == null ? Instant.now() : assignedAt;
    }

    public PlayerQuest withProgress(int nextProgress, QuestStatus nextStatus, Instant nextCompletedAt) {
        return new PlayerQuest(
                id,
                playerUuid,
                cycleKey,
                cycleType,
                questId,
                difficulty,
                objectiveType,
                targetKey,
                targetAmount,
                nextProgress,
                nextStatus,
                claimToken,
                assignedAt,
                nextCompletedAt,
                claimedAt
        );
    }

    public PlayerQuest withStatus(QuestStatus nextStatus, String nextClaimToken, Instant nextClaimedAt) {
        return new PlayerQuest(
                id,
                playerUuid,
                cycleKey,
                cycleType,
                questId,
                difficulty,
                objectiveType,
                targetKey,
                targetAmount,
                progress,
                nextStatus,
                nextClaimToken,
                assignedAt,
                completedAt,
                nextClaimedAt
        );
    }
}
