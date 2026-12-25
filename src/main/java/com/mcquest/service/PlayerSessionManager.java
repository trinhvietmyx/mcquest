package com.mcquest.service;

import com.mcquest.config.McQuestConfig;
import com.mcquest.config.QuestPoolConfig;
import com.mcquest.model.PlayerCycleState;
import com.mcquest.model.PlayerPreferences;
import com.mcquest.model.PlayerProfile;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestStatus;
import com.mcquest.storage.DatabaseManager;
import com.mcquest.storage.QuestRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Coordinates in-memory player quest sessions and asynchronous SQLite persistence.
 */
public final class PlayerSessionManager {
    private final DatabaseManager databaseManager;
    private final QuestRepository repository;
    private final QuestAssignmentService assignmentService;
    private volatile CycleClock cycleClock;
    private final Map<UUID, PlayerSession> sessions = new ConcurrentHashMap<>();
    private final Set<UUID> loadingPlayers = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> sessionGenerations = new ConcurrentHashMap<>();
    private final AtomicLong generationSeq = new AtomicLong();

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

    public void updateCycleClock(CycleClock cycleClock) {
        this.cycleClock = Objects.requireNonNull(cycleClock, "cycleClock");
    }

    public boolean needsCycleRollover(PlayerSession session, Instant now) {
        if (session == null || now == null) {
            return false;
        }
        CycleClock clock = this.cycleClock;
        return !clock.dailyCycleKey(now).equals(session.dailyCycleKey())
                || !clock.weeklyCycleKey(now).equals(session.weeklyCycleKey());
    }

    public CompletableFuture<Boolean> refreshIfCycleChangedAsync(
            UUID playerUuid,
            String playerName,
            McQuestConfig config,
            QuestPoolConfig pool,
            Instant now
    ) {
        PlayerSession session = sessions.get(playerUuid);
        if (session == null || !needsCycleRollover(session, now) || isLoading(playerUuid)) {
            return CompletableFuture.completedFuture(false);
        }
        return loadAsync(playerUuid, playerName, config, pool, now).thenApply(ignored -> true);
    }

    public CompletableFuture<LoadedSessionInfo> loadAsync(
            UUID playerUuid,
            String playerName,
            McQuestConfig config,
            QuestPoolConfig pool,
            Instant now
    ) {
        long gen = generationSeq.incrementAndGet();
        sessionGenerations.put(playerUuid, gen);
        loadingPlayers.add(playerUuid);
        return databaseManager.supplyAsync(() -> {
            PlayerProfile profile = repository.loadOrCreateProfile(playerUuid, playerName, now);
            PlayerPreferences preferences = repository.loadOrCreatePreferences(playerUuid, now);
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
            // Guard against overwriting or re-inserting if player quit or a newer load started while DB ran
            if (Objects.equals(sessionGenerations.get(playerUuid), gen)) {
                sessions.put(playerUuid, session);
            }
            return new LoadedSessionInfo(session, preferences, stuckClaims.size());
        }).whenComplete((res, err) -> {
            if (Objects.equals(sessionGenerations.get(playerUuid), gen)) {
                loadingPlayers.remove(playerUuid);
            }
        });
    }

    public CompletableFuture<Void> savePreferencesAsync(PlayerPreferences preferences) {
        if (preferences == null) {
            return CompletableFuture.completedFuture(null);
        }
        return databaseManager.runAsync(() -> repository.savePreferences(preferences));
    }

    public Optional<PlayerSession> get(UUID playerUuid) {
        return Optional.ofNullable(sessions.get(playerUuid));
    }

    public boolean isLoading(UUID playerUuid) {
        return loadingPlayers.contains(playerUuid);
    }

    public void remove(UUID playerUuid) {
        sessionGenerations.remove(playerUuid);
        loadingPlayers.remove(playerUuid);
        sessions.remove(playerUuid);
    }

    public void clearAll() {
        sessionGenerations.clear();
        loadingPlayers.clear();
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
            McQuestConfig config,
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

    public record LoadedSessionInfo(PlayerSession session, PlayerPreferences preferences, int stuckClaimCount) {
    }
}
