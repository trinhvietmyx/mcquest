package com.ecoquest.model;

import com.ecoquest.api.ObjectiveType;
import java.util.Locale;
import java.util.Objects;

/**
 * Objective specification configured for a quest definition.
 */
public record ObjectiveSpec(
        ObjectiveType type,
        String customKey,
        String target,
        int amount
) {
    public ObjectiveSpec {
        Objects.requireNonNull(type, "type");
        customKey = customKey == null ? "" : customKey.trim().toUpperCase(Locale.ROOT);
        target = Objects.requireNonNull(target, "target").trim().toUpperCase(Locale.ROOT);
        if (target.isEmpty()) {
            throw new IllegalArgumentException("Objective target cannot be empty");
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("Objective amount must be > 0");
        }
    }

    public boolean matchesTarget(String candidate) {
        if (candidate == null || candidate.isBlank()) {
            return false;
        }
        if ("ANY".equals(target) || "*".equals(target)) {
            return true;
        }
        String normalized = candidate.trim().toUpperCase(Locale.ROOT);
        if (target.equals(normalized)) {
            return true;
        }
        // Support deepslate ore variants when configured as base ore name
        if (type == ObjectiveType.BREAK_BLOCK && normalized.equals("DEEPSLATE_" + target)) {
            return true;
        }
        return false;
    }
}
