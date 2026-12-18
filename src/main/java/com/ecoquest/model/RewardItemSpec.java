package com.ecoquest.model;

import java.util.Locale;
import java.util.Objects;

/**
 * Item reward entry configured as MATERIAL:AMOUNT.
 */
public record RewardItemSpec(String material, int amount) {
    public RewardItemSpec {
        material = Objects.requireNonNull(material, "material").trim().toUpperCase(Locale.ROOT);
        if (material.isEmpty()) {
            throw new IllegalArgumentException("Reward item material cannot be blank");
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("Reward item amount must be > 0");
        }
    }
}
