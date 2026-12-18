package com.ecoquest.config;

import com.ecoquest.model.FullInventoryPolicy;
import com.ecoquest.model.QuestDifficulty;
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
public record EcoQuestConfig(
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
    public EcoQuestConfig {
        Objects.requireNonNull(language, "language");
        Objects.requireNonNull(timezone, "timezone");
        Objects.requireNonNull(weeklyResetDay, "weeklyResetDay");
        Objects.requireNonNull(fullInventoryPolicy, "fullInventoryPolicy");
        difficultyMultipliers = Collections.unmodifiableMap(new EnumMap<>(difficultyMultipliers));
        permissionBoosters = Collections.unmodifiableMap(new LinkedHashMap<>(permissionBoosters));
        guiTitle = Objects.requireNonNull(guiTitle, "guiTitle");
    }

    public double difficultyMultiplier(QuestDifficulty difficulty) {
        return difficultyMultipliers.getOrDefault(difficulty, 1.0);
    }

    public int rerollLimit(com.ecoquest.model.QuestCycleType cycleType) {
        return cycleType == com.ecoquest.model.QuestCycleType.DAILY ? dailyRerolls : weeklyRerolls;
    }

    public int questCount(com.ecoquest.model.QuestCycleType cycleType) {
        return cycleType == com.ecoquest.model.QuestCycleType.DAILY ? dailyCount : weeklyCount;
    }
}
