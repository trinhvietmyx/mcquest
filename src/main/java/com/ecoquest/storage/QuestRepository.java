package com.ecoquest.storage;

import com.ecoquest.model.PlayerCycleState;
import com.ecoquest.model.PlayerProfile;
import com.ecoquest.model.PlayerQuest;
import com.ecoquest.model.QuestCycleType;
import com.ecoquest.model.QuestStatus;
import com.ecoquest.model.RewardLedgerEntry;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence contract decoupling EcoQuest business logic from SQLite (enables future MySQL/MariaDB support).
 */
public interface QuestRepository {

    PlayerProfile loadOrCreateProfile(UUID playerUuid, String playerName, Instant now);

    Optional<PlayerProfile> findProfile(UUID playerUuid);

    void saveProfile(PlayerProfile profile);

    List<PlayerQuest> findQuests(UUID playerUuid, String cycleKey);

    List<PlayerQuest> findQuestsByStatus(UUID playerUuid, QuestStatus status);

    List<PlayerQuest> insertQuests(List<PlayerQuest> quests);

    void deleteActiveQuests(UUID playerUuid, String cycleKey);

    void deleteQuestsForCycle(UUID playerUuid, String cycleKey);

    void deleteAllQuests(UUID playerUuid);

    void updateQuestProgress(long questRowId, int progress, QuestStatus status, Instant completedAt);

    PlayerCycleState getOrCreateCycleState(UUID playerUuid, String cycleKey);

    void incrementRerollsUsed(UUID playerUuid, String cycleKey);

    void resetCycleState(UUID playerUuid, String cycleKey);

    /**
     * Atomically transitions a COMPLETED quest row to CLAIMING and records a PENDING ledger entry.
     */
    ClaimStartOutcome tryBeginClaim(
            long questRowId,
            UUID playerUuid,
            String playerName,
            String claimToken,
            double moneyAmount,
            String itemsSummary,
            String commandsSummary,
            Instant now
    );

    void completeClaimSuccess(long questRowId, String claimToken, UUID playerUuid, String cycleKey, Instant now);

    void recordClaimFailure(String claimToken, String errorMessage, Instant now);

    List<RewardLedgerEntry> listPendingClaims();

    Optional<RewardLedgerEntry> findLedgerEntry(String claimToken);

    boolean reconcileMarkDelivered(String claimToken, Instant now);

    boolean reconcileRetry(String claimToken, Instant now);

    void backupTo(Path destination);

    void restoreFrom(Path source);

    enum ClaimStartStatus {
        STARTED,
        ALREADY_IN_PROGRESS_OR_CLAIMED,
        STUCK_CLAIMING
    }

    record ClaimStartOutcome(ClaimStartStatus status, String existingClaimToken) {
    }
}
