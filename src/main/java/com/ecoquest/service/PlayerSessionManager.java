package com.ecoquest.service;

import com.ecoquest.config.EcoQuestConfig;
import com.ecoquest.config.QuestPoolConfig;
import com.ecoquest.model.PlayerCycleState;
import com.ecoquest.model.PlayerProfile;
import com.ecoquest.model.PlayerQuest;
import com.ecoquest.model.QuestCycleType;
import com.ecoquest.model.QuestStatus;
import com.ecoquest.storage.DatabaseManager;
import com.ecoquest.storage.QuestRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Coordinates in-memory player quest sessions and asynchronous SQLite persistence.
 */
public final class PlayerSessionManager {
    private final DatabaseManager databaseManager;
    private final QuestRepository repository;
    private final QuestAssignmentService assignmentService;
    private final CycleClock cycleClock;
    private final Map<UUID, PlayerSession> sessions = new ConcurrentHashMap<>();
    private final Set<UUID> loadingPlayers = ConcurrentHashMap.newKeySet();

    public PlayerSessionManager(
            DatabaseManager databaseManager,
            QuestRepository repository,
            QuestAssignmentService assignmentService,
            CycleClock cycleClock
    ) {
        this.databaseManager = databaseManager;
        this.repository = repository;
        this.assignmentService = assignmentService;
        this.cycleClock = cycleClock;
    }

    public CompletableFuture<LoadedSessionInfo> loadAsync(
            UUID playerUuid,
            String playerName,
            EcoQuestConfig config,
            QuestPoolConfig pool,
            Instant now
    ) {
        loadingPlayers.add(playerUuid);
        return databaseManager.supplyAsync(() -> {
            PlayerProfile profile = repository.loadOrCreateProfile(playerUuid, playerName, now);
            String dailyKey = cycleClock.dailyCycleKey(now);
            String weeklyKey = cycleClock.weeklyCycleKey(now);
            List<PlayerQuest> daily = assignmentService.ensureCycleAssigned(playerUuid, QuestCycleType.DAILY, config, pool, now);
            List<PlayerQuest> weekly = assignmentService.ensureCycleAssigned(playerUuid, QuestCycleType.WEEKLY, config, pool, now);
            PlayerCycleState dailyState = repository.getOrCreateCycleState(playerUuid, dailyKey);
            PlayerCycleState weeklyState = repository.getOrCreateCycleState(playerUuid, weeklyKey);
            List<PlayerQuest> stuckClaims = repository.findQuestsByStatus(playerUuid, QuestStatus.CLAIMING);

            PlayerSession session = new PlayerSession(
                    playerUuid, profile, dailyKey, weeklyKey, daily, weekly, dailyState, weeklyState
            );
            sessions.put(playerUuid, session);
            return new LoadedSessionInfo(session, stuckClaims.size());
        }).whenComplete((res, err) -> loadingPlayers.remove(playerUuid));
    }

    public Optional<PlayerSession> get(UUID playerUuid) {
        return Optional.ofNullable(sessions.get(playerUuid));
    }

    public boolean isLoading(UUID playerUuid) {
        return loadingPlayers.contains(playerUuid);
    }

    public void remove(UUID playerUuid) {
        sessions.remove(playerUuid);
    }

    public void clearAll() {
        sessions.clear();
    }

    public CompletableFuture<Void> persistProgressUpdates(QuestProgressService.ProgressBatchResult batch) {
        if (batch.updates().isEmpty() && batch.updatedProfile() == null) {
            return CompletableFuture.completedFuture(null);
        }
        return databaseManager.runAsync(() -> {
            for (QuestProgressService.QuestProgressUpdate update : batch.updates()) {
                PlayerQuest q = update.quest();
                repository.updateQuestProgress(q.id(), q.progress(), q.status(), q.completedAt());
            }
            if (batch.updatedProfile() != null) {
                repository.saveProfile(batch.updatedProfile());
            }
        });
    }

    public CompletableFuture<QuestAssignmentService.RerollOutcome> rerollAsync(
            UUID playerUuid,
            QuestCycleType cycleType,
            EcoQuestConfig config,
            QuestPoolConfig pool,
            Instant now
    ) {
        return databaseManager.supplyAsync(() -> {
            QuestAssignmentService.RerollOutcome outcome = assignmentService.reroll(playerUuid, cycleType, config, pool, now);
            PlayerSession session = sessions.get(playerUuid);
            if (session != null && outcome.status() == QuestAssignmentService.RerollStatus.SUCCESS) {
                String cycleKey = cycleClock.cycleKey(cycleType, now);
                PlayerCycleState state = repository.getOrCreateCycleState(playerUuid, cycleKey);
                session.replaceCycle(cycleType, cycleKey, outcome.quests(), state);
            }
            return outcome;
        });
    }

    public record LoadedSessionInfo(PlayerSession session, int stuckClaimCount) {
    }
}
