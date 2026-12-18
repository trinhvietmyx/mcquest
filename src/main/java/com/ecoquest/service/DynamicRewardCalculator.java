package com.ecoquest.service;

import com.ecoquest.config.EcoQuestConfig;
import com.ecoquest.model.ComputedReward;
import com.ecoquest.model.QuestDefinition;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;

/**
 * Computes dynamically scaled rewards with streak, permission boosters, diminishing returns, and inflation cap.
 */
public final class DynamicRewardCalculator {
    private final StreakService streakService;
    private final DoubleSupplier random01;

    public DynamicRewardCalculator(StreakService streakService) {
        this(streakService, () -> ThreadLocalRandom.current().nextDouble());
    }

    public DynamicRewardCalculator(StreakService streakService, DoubleSupplier random01) {
        this.streakService = Objects.requireNonNull(streakService, "streakService");
        this.random01 = Objects.requireNonNull(random01, "random01");
    }

    public double resolvePermissionBooster(EcoQuestConfig config, Predicate<String> hasPermission) {
        double best = 1.0;
        if (hasPermission == null) {
            return best;
        }
        for (Map.Entry<String, Double> entry : config.permissionBoosters().entrySet()) {
            String perm = "ecoquest.boost." + entry.getKey();
            if (hasPermission.test(perm) && entry.getValue() > best) {
                best = entry.getValue();
            }
        }
        return best;
    }

    public double computeTotalMultiplier(
            com.ecoquest.model.QuestDifficulty difficulty,
            int streakCount,
            double permissionBooster,
            int claimsInCycle,
            EcoQuestConfig config
    ) {
        double diffMult = config.difficultyMultiplier(difficulty);
        double streakMult = streakService.streakMultiplier(streakCount, config);
        double permMult = Math.max(1.0, permissionBooster);
        double dimFactor = 1.0;
        if (config.diminishingEnabled() && claimsInCycle > 0) {
            dimFactor = Math.max(
                    config.diminishingMinFactor(),
                    1.0 - (claimsInCycle * config.diminishingStepPerClaim())
            );
        }
        double raw = diffMult * streakMult * permMult * dimFactor;
        return round(Math.min(config.maxTotalMultiplier(), Math.max(0.0, raw)), 4);
    }

    public ComputedReward calculate(
            QuestDefinition definition,
            int streakCount,
            double permissionBooster,
            int claimsInCycle,
            EcoQuestConfig config
    ) {
        double totalMultiplier = computeTotalMultiplier(
                definition.difficulty(),
                streakCount,
                permissionBooster,
                claimsInCycle,
                config
        );
        double min = definition.reward().moneyMin();
        double max = definition.reward().moneyMax();
        double roll = Math.max(0.0, Math.min(1.0, random01.getAsDouble()));
        double baseMoney = min + (max - min) * roll;
        double finalMoney = round(baseMoney * totalMultiplier, config.roundMoneyDecimals());

        return new ComputedReward(
                finalMoney,
                totalMultiplier,
                definition.reward().items(),
                definition.reward().commands()
        );
    }

    private static double round(double value, int decimals) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0;
        }
        return BigDecimal.valueOf(value)
                .setScale(Math.max(0, decimals), RoundingMode.HALF_UP)
                .doubleValue();
    }
}
