package com.ecoquest.model;

import java.util.List;
import java.util.Objects;

/**
 * Reward definition for a quest before dynamic scaling.
 */
public record RewardSpec(
        double moneyMin,
        double moneyMax,
        List<RewardItemSpec> items,
        List<String> commands
) {
    public RewardSpec {
        if (moneyMin < 0 || moneyMax < 0 || moneyMax < moneyMin) {
            throw new IllegalArgumentException("Invalid reward money range: " + moneyMin + ".." + moneyMax);
        }
        items = items == null ? List.of() : List.copyOf(items);
        commands = commands == null ? List.of() : List.copyOf(commands);
    }
}
