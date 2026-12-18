package com.ecoquest.bukkit.hook;

import com.ecoquest.model.PlayerQuest;
import com.ecoquest.model.QuestStatus;
import com.ecoquest.service.PlayerSession;
import java.util.List;
import java.util.Locale;

/**
 * Pure formatter for all 7 EcoQuest PlaceholderAPI identifiers.
 */
public final class PlaceholderFormatter {
    private PlaceholderFormatter() {
    }

    public static String resolve(String identifier, PlayerSession session, double currentMultiplier) {
        if (identifier == null) {
            return "";
        }
        String key = identifier.trim().toLowerCase(Locale.ROOT);
        if (session == null) {
            return switch (key) {
                case "daily_done", "daily_total", "weekly_done", "weekly_total", "streak", "unclaimed" -> "0";
                case "multiplier" -> "1.00";
                default -> null;
            };
        }
        return switch (key) {
            case "daily_done" -> String.valueOf(countDone(session.dailyQuests()));
            case "daily_total" -> String.valueOf(session.dailyQuests().size());
            case "weekly_done" -> String.valueOf(countDone(session.weeklyQuests()));
            case "weekly_total" -> String.valueOf(session.weeklyQuests().size());
            case "streak" -> String.valueOf(session.profile().streakCount());
            case "multiplier" -> String.format(Locale.US, "%.2f", currentMultiplier);
            case "unclaimed" -> String.valueOf(session.countUnclaimed());
            default -> null;
        };
    }

    private static int countDone(List<PlayerQuest> quests) {
        int count = 0;
        for (PlayerQuest q : quests) {
            if (q.status() == QuestStatus.COMPLETED
                    || q.status() == QuestStatus.CLAIMING
                    || q.status() == QuestStatus.CLAIMED) {
                count++;
            }
        }
        return count;
    }
}
