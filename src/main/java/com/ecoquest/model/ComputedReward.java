package com.ecoquest.model;

import java.util.List;

/**
 * Resolved reward amounts after applying dynamic multipliers and inflation caps.
 */
public record ComputedReward(
        double moneyAmount,
        double totalMultiplier,
        List<RewardItemSpec> items,
        List<String> commands
) {
    public ComputedReward {
        moneyAmount = Math.max(0.0, moneyAmount);
        totalMultiplier = Math.max(0.0, totalMultiplier);
        items = items == null ? List.of() : List.copyOf(items);
        commands = commands == null ? List.of() : List.copyOf(commands);
    }
}
