package com.ecoquest.service;

import com.ecoquest.config.EcoQuestConfig;
import com.ecoquest.model.PlayerProfile;
import java.time.Instant;
import java.util.Objects;

/**
 * Computes consecutive daily quest completion streaks and streak reward multipliers.
 */
public final class StreakService {
    private final CycleClock cycleClock;

    public StreakService(CycleClock cycleClock) {
        this.cycleClock = Objects.requireNonNull(cycleClock, "cycleClock");
    }

    public StreakUpdateResult onDailyQuestCompleted(
            PlayerProfile profile,
            String dailyCycleKey,
            int completedDailyCountInCycle,
            EcoQuestConfig config,
            Instant now
    ) {
        PlayerProfile incrementedTotal = new PlayerProfile(
                profile.playerUuid(),
                profile.playerName(),
                profile.streakCount(),
                profile.bestStreak(),
                profile.lastCompletedDailyCycle(),
                profile.totalCompleted() + 1,
                now
        );

        if (!config.streakEnabled() || completedDailyCountInCycle < config.streakRequiredDailyCompletions()) {
            return new StreakUpdateResult(incrementedTotal, false);
        }

        if (dailyCycleKey.equals(profile.lastCompletedDailyCycle())) {
            return new StreakUpdateResult(incrementedTotal, false);
        }

        String previousCycle = cycleClock.previousDailyCycle(dailyCycleKey);
        int nextStreak = previousCycle.equals(profile.lastCompletedDailyCycle())
                ? profile.streakCount() + 1
                : 1;
        int nextBest = Math.max(profile.bestStreak(), nextStreak);

        PlayerProfile updated = new PlayerProfile(
                profile.playerUuid(),
                profile.playerName(),
                nextStreak,
                nextBest,
                dailyCycleKey,
                incrementedTotal.totalCompleted(),
                now
        );
        return new StreakUpdateResult(updated, true);
    }

    public double streakMultiplier(int streakCount, EcoQuestConfig config) {
        if (!config.streakEnabled() || streakCount <= 0) {
            return 1.0;
        }
        double bonus = Math.min(streakCount * config.streakBonusPerDay(), config.maxStreakBonus());
        return 1.0 + Math.max(0.0, bonus);
    }

    public record StreakUpdateResult(PlayerProfile profile, boolean streakIncremented) {
    }
}
