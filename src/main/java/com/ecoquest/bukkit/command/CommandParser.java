package com.ecoquest.bukkit.command;

import com.ecoquest.model.QuestCycleType;
import java.util.Locale;
import java.util.Optional;

/**
 * Pure argument parser for /quest and /eqadmin commands.
 */
public final class CommandParser {
    private CommandParser() {
    }

    public static Optional<QuestCycleType> parseCycleType(String raw) {
        if (raw == null) return Optional.empty();
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "DAILY", "NGAY" -> Optional.of(QuestCycleType.DAILY);
            case "WEEKLY", "TUAN" -> Optional.of(QuestCycleType.WEEKLY);
            default -> Optional.empty();
        };
    }

    public static Optional<Integer> parsePositiveAmount(String raw) {
        try {
            int val = Integer.parseInt(raw.trim());
            return val > 0 ? Optional.of(val) : Optional.empty();
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    public static ResetScope parseResetScope(String raw) {
        if (raw == null) return null;
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "DAILY" -> ResetScope.DAILY;
            case "WEEKLY" -> ResetScope.WEEKLY;
            case "ALL" -> ResetScope.ALL;
            default -> null;
        };
    }

    public enum ResetScope {
        DAILY,
        WEEKLY,
        ALL
    }
}
