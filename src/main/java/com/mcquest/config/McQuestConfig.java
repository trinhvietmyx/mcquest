package com.mcquest.config;

import com.mcquest.model.FullInventoryPolicy;
import com.mcquest.model.QuestDifficulty;
import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Validated runtime configuration loaded from config.yml.
 */
public record McQuestConfig(
        String language,
        ZoneId timezone,
        int dailyResetHour,
        DayOfWeek weeklyResetDay,
        int dailyCount,
        int weeklyCount,
        int dailyRerolls,
        int weeklyRerolls,
        boolean streakEnabled,
        int streakRequiredDailyCompletions,
        double streakBonusPerDay,
        double maxStreakBonus,
        double maxTotalMultiplier,
        int roundMoneyDecimals,
        FullInventoryPolicy fullInventoryPolicy,
        Map<QuestDifficulty, Double> difficultyMultipliers,
        boolean diminishingEnabled,
        double diminishingStepPerClaim,
        double diminishingMinFactor,
        Map<String, Double> permissionBoosters,
        boolean ignorePlacedBlocks,
        int placedBlockCacheLimit,
        boolean ignoreSpawnerMobs,
        boolean requireMatureCrops,
        int playtimeCheckIntervalSeconds,
        String guiTitle,
        boolean soundsEnabled,
        boolean bossbarEnabled,
        int bossbarDurationSeconds,
        boolean titleOnComplete,
        boolean ignoreCreativeMode,
        boolean trackPistonMoves,
        boolean ignoreAfkPlaytime,
        int afkTimeoutSeconds,
        int progressFeedbackCooldownMs,
        int maxRetainedBackups
) {
    public McQuestConfig {
        Objects.requireNonNull(language, "language");
        Objects.requireNonNull(timezone, "timezone");
        Objects.requireNonNull(weeklyResetDay, "weeklyResetDay");
        Objects.requireNonNull(fullInventoryPolicy, "fullInventoryPolicy");
        difficultyMultipliers = Collections.unmodifiableMap(new EnumMap<>(difficultyMultipliers));
        permissionBoosters = Collections.unmodifiableMap(new LinkedHashMap<>(permissionBoosters));
        guiTitle = Objects.requireNonNull(guiTitle, "guiTitle");
        bossbarDurationSeconds = Math.max(1, bossbarDurationSeconds);
        afkTimeoutSeconds = Math.max(30, afkTimeoutSeconds);
        progressFeedbackCooldownMs = Math.max(0, progressFeedbackCooldownMs);
        maxRetainedBackups = Math.max(0, maxRetainedBackups);
    }

    /**
     * Backward-compatible constructor with default feedback cooldown & backup retention settings.
     */
    public McQuestConfig(
            String language,
            ZoneId timezone,
            int dailyResetHour,
            DayOfWeek weeklyResetDay,
            int dailyCount,
            int weeklyCount,
            int dailyRerolls,
            int weeklyRerolls,
            boolean streakEnabled,
            int streakRequiredDailyCompletions,
            double streakBonusPerDay,
            double maxStreakBonus,
            double maxTotalMultiplier,
            int roundMoneyDecimals,
            FullInventoryPolicy fullInventoryPolicy,
            Map<QuestDifficulty, Double> difficultyMultipliers,
            boolean diminishingEnabled,
            double diminishingStepPerClaim,
            double diminishingMinFactor,
            Map<String, Double> permissionBoosters,
            boolean ignorePlacedBlocks,
            int placedBlockCacheLimit,
            boolean ignoreSpawnerMobs,
            boolean requireMatureCrops,
            int playtimeCheckIntervalSeconds,
            String guiTitle,
            boolean soundsEnabled,
            boolean bossbarEnabled,
            int bossbarDurationSeconds,
            boolean titleOnComplete,
            boolean ignoreCreativeMode,
            boolean trackPistonMoves,
            boolean ignoreAfkPlaytime,
            int afkTimeoutSeconds
    ) {
        this(
                language, timezone, dailyResetHour, weeklyResetDay, dailyCount, weeklyCount,
                dailyRerolls, weeklyRerolls, streakEnabled, streakRequiredDailyCompletions,
                streakBonusPerDay, maxStreakBonus, maxTotalMultiplier, roundMoneyDecimals,
                fullInventoryPolicy, difficultyMultipliers, diminishingEnabled,
                diminishingStepPerClaim, diminishingMinFactor, permissionBoosters,
                ignorePlacedBlocks, placedBlockCacheLimit, ignoreSpawnerMobs,
                requireMatureCrops, playtimeCheckIntervalSeconds, guiTitle,
                soundsEnabled, bossbarEnabled, bossbarDurationSeconds, titleOnComplete,
                ignoreCreativeMode, trackPistonMoves, ignoreAfkPlaytime, afkTimeoutSeconds,
                750, 10
        );
    }

    /**
     * Backward-compatible constructor with default anti-exploit & AFK settings enabled (v0.2.0).
     */
    public McQuestConfig(
            String language,
            ZoneId timezone,
            int dailyResetHour,
            DayOfWeek weeklyResetDay,
            int dailyCount,
            int weeklyCount,
            int dailyRerolls,
            int weeklyRerolls,
            boolean streakEnabled,
            int streakRequiredDailyCompletions,
            double streakBonusPerDay,
            double maxStreakBonus,
            double maxTotalMultiplier,
            int roundMoneyDecimals,
            FullInventoryPolicy fullInventoryPolicy,
            Map<QuestDifficulty, Double> difficultyMultipliers,
            boolean diminishingEnabled,
            double diminishingStepPerClaim,
            double diminishingMinFactor,
            Map<String, Double> permissionBoosters,
            boolean ignorePlacedBlocks,
            int placedBlockCacheLimit,
            boolean ignoreSpawnerMobs,
            boolean requireMatureCrops,
            int playtimeCheckIntervalSeconds,
            String guiTitle,
            boolean soundsEnabled,
            boolean bossbarEnabled,
            int bossbarDurationSeconds,
            boolean titleOnComplete
    ) {
        this(
                language, timezone, dailyResetHour, weeklyResetDay, dailyCount, weeklyCount,
                dailyRerolls, weeklyRerolls, streakEnabled, streakRequiredDailyCompletions,
                streakBonusPerDay, maxStreakBonus, maxTotalMultiplier, roundMoneyDecimals,
                fullInventoryPolicy, difficultyMultipliers, diminishingEnabled,
                diminishingStepPerClaim, diminishingMinFactor, permissionBoosters,
                ignorePlacedBlocks, placedBlockCacheLimit, ignoreSpawnerMobs,
                requireMatureCrops, playtimeCheckIntervalSeconds, guiTitle,
                soundsEnabled, bossbarEnabled, bossbarDurationSeconds, titleOnComplete,
                true, true, true, 300
        );
    }

    /**
     * Backward-compatible constructor with default UI feedback settings enabled.
     */
    public McQuestConfig(
            String language,
            ZoneId timezone,
            int dailyResetHour,
            DayOfWeek weeklyResetDay,
            int dailyCount,
            int weeklyCount,
            int dailyRerolls,
            int weeklyRerolls,
            boolean streakEnabled,
            int streakRequiredDailyCompletions,
            double streakBonusPerDay,
            double maxStreakBonus,
            double maxTotalMultiplier,
            int roundMoneyDecimals,
            FullInventoryPolicy fullInventoryPolicy,
            Map<QuestDifficulty, Double> difficultyMultipliers,
            boolean diminishingEnabled,
            double diminishingStepPerClaim,
            double diminishingMinFactor,
            Map<String, Double> permissionBoosters,
            boolean ignorePlacedBlocks,
            int placedBlockCacheLimit,
            boolean ignoreSpawnerMobs,
            boolean requireMatureCrops,
            int playtimeCheckIntervalSeconds,
            String guiTitle
    ) {
        this(
                language, timezone, dailyResetHour, weeklyResetDay, dailyCount, weeklyCount,
                dailyRerolls, weeklyRerolls, streakEnabled, streakRequiredDailyCompletions,
                streakBonusPerDay, maxStreakBonus, maxTotalMultiplier, roundMoneyDecimals,
                fullInventoryPolicy, difficultyMultipliers, diminishingEnabled,
                diminishingStepPerClaim, diminishingMinFactor, permissionBoosters,
                ignorePlacedBlocks, placedBlockCacheLimit, ignoreSpawnerMobs,
                requireMatureCrops, playtimeCheckIntervalSeconds, guiTitle,
                true, true, 4, true
        );
    }

    public double difficultyMultiplier(QuestDifficulty difficulty) {
        return difficultyMultipliers.getOrDefault(difficulty, 1.0);
    }

    public int rerollLimit(com.mcquest.model.QuestCycleType cycleType) {
        return cycleType == com.mcquest.model.QuestCycleType.DAILY ? dailyRerolls : weeklyRerolls;
    }

    public int questCount(com.mcquest.model.QuestCycleType cycleType) {
        return cycleType == com.mcquest.model.QuestCycleType.DAILY ? dailyCount : weeklyCount;
    }
}
