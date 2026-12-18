package com.mcquest.service;

import com.mcquest.api.ObjectiveHandler;
import com.mcquest.api.ObjectiveType;
import com.mcquest.config.McQuestConfig;
import com.mcquest.config.QuestPoolConfig;
import com.mcquest.model.PlayerProfile;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.QuestStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure Java progression engine that evaluates objectives, clamps progress, and triggers streak updates.
 */
public final class QuestProgressService {
    private volatile StreakService streakService;
    private final Map<String, ObjectiveHandler> customHandlers = new ConcurrentHashMap<>();

    public QuestProgressService(StreakService streakService) {
        this.streakService = Objects.requireNonNull(streakService, "streakService");
    }

    public void updateStreakService(StreakService streakService) {
        this.streakService = Objects.requireNonNull(streakService, "streakService");
    }

    public void registerCustomHandler(ObjectiveHandler handler) {
        Objects.requireNonNull(handler, "handler");
        customHandlers.put(handler.customKey().trim().toUpperCase(), handler);
    }

    public Optional<ObjectiveHandler> findCustomHandler(String customKey) {
        if (customKey == null) return Optional.empty();
        return Optional.ofNullable(customHandlers.get(customKey.trim().toUpperCase()));
    }

    public ProgressBatchResult applyProgress(
            PlayerSession session,
            ObjectiveType type,
            String customKey,
            String targetKey,
            int amount,
            McQuestConfig config,
            QuestPoolConfig pool,
            Instant now,
            ProgressInterceptor interceptor
    ) {
        if (session == null || amount <= 0) {
            return ProgressBatchResult.empty();
        }
        List<QuestProgressUpdate> updates = new ArrayList<>();
        PlayerProfile updatedProfile = null;
        boolean streakIncremented = false;

        synchronized (session) {
            List<PlayerQuest> snapshot = session.allCycleQuests();
            for (PlayerQuest quest : snapshot) {
                if (quest.status() != QuestStatus.ACTIVE) {
                    continue;
                }
                if (!matches(quest, type, customKey, targetKey, pool)) {
                    continue;
                }
                int prevProgress = quest.progress();
                int candidateProgress = Math.min(quest.targetAmount(), prevProgress + amount);
                if (candidateProgress <= prevProgress) {
                    continue;
                }

                int finalProgress = candidateProgress;
                if (interceptor != null) {
                    InterceptDecision decision = interceptor.intercept(quest, prevProgress, candidateProgress);
                    if (decision.cancelled()) {
                        continue;
                    }
                    finalProgress = Math.max(prevProgress, Math.min(quest.targetAmount(), decision.newProgress()));
                    if (finalProgress <= prevProgress) {
                        continue;
                    }
                }

                boolean completedNow = finalProgress >= quest.targetAmount();
                QuestStatus nextStatus = completedNow ? QuestStatus.COMPLETED : QuestStatus.ACTIVE;
                Instant completedAt = completedNow ? now : null;
                PlayerQuest nextQuest = quest.withProgress(finalProgress, nextStatus, completedAt);
                session.updateQuest(nextQuest);

                if (completedNow) {
                    if (nextQuest.cycleType() == QuestCycleType.DAILY) {
                        int completedDaily = session.countCompletedOrClaimedDaily();
                        StreakService.StreakUpdateResult streakRes = streakService.onDailyQuestCompleted(
                                session.profile(),
                                session.dailyCycleKey(),
                                completedDaily,
                                config,
                                now
                        );
                        session.setProfile(streakRes.profile());
                        updatedProfile = streakRes.profile();
                        if (streakRes.streakIncremented()) {
                            streakIncremented = true;
                        }
                    } else {
                        PlayerProfile cur = session.profile();
                        PlayerProfile bumped = new PlayerProfile(
                                cur.playerUuid(),
                                cur.playerName(),
                                cur.streakCount(),
                                cur.bestStreak(),
                                cur.lastCompletedDailyCycle(),
                                cur.totalCompleted() + 1,
                                now
                        );
                        session.setProfile(bumped);
                        updatedProfile = bumped;
                    }
                }

                updates.add(new QuestProgressUpdate(nextQuest, prevProgress, finalProgress, completedNow));
            }
        }

        return new ProgressBatchResult(updates, updatedProfile, streakIncremented);
    }

    private boolean matches(
            PlayerQuest quest,
            ObjectiveType incomingType,
            String customKey,
            String targetKey,
            QuestPoolConfig pool
    ) {
        if (quest.objectiveType() != incomingType) {
            return false;
        }
        Optional<QuestDefinition> defOpt = pool.findById(quest.questId());
        if (incomingType == ObjectiveType.CUSTOM) {
            if (defOpt.isEmpty()) {
                return false;
            }
            var spec = defOpt.get().objective();
            if (customKey == null || !spec.customKey().equalsIgnoreCase(customKey.trim())) {
                return false;
            }
            ObjectiveHandler handler = customHandlers.get(spec.customKey());
            return handler != null && handler.matches(spec, targetKey);
        }
        if (defOpt.isPresent()) {
            return defOpt.get().objective().matchesTarget(targetKey);
        }
        return "*".equals(quest.targetKey())
                || "ANY".equals(quest.targetKey())
                || quest.targetKey().equalsIgnoreCase(targetKey);
    }

    @FunctionalInterface
    public interface ProgressInterceptor {
        InterceptDecision intercept(PlayerQuest quest, int previousProgress, int candidateProgress);
    }

    public record InterceptDecision(boolean cancelled, int newProgress) {
        public static InterceptDecision allow(int newProgress) {
            return new InterceptDecision(false, newProgress);
        }

        public static InterceptDecision cancel() {
            return new InterceptDecision(true, 0);
        }
    }

    public record QuestProgressUpdate(
            PlayerQuest quest,
            int previousProgress,
            int newProgress,
            boolean completedNow
    ) {
    }

    public record ProgressBatchResult(
            List<QuestProgressUpdate> updates,
            PlayerProfile updatedProfile,
            boolean streakIncremented
    ) {
        public static ProgressBatchResult empty() {
            return new ProgressBatchResult(List.of(), null, false);
        }
    }
}
