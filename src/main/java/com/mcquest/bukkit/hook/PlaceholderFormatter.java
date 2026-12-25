package com.mcquest.bukkit.hook;

import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestStatus;
import com.mcquest.service.PlayerSession;
import java.util.List;
import java.util.Locale;

/**
 * Pure formatter for all MCQuest PlaceholderAPI identifiers.
 */
public final class PlaceholderFormatter {
    private PlaceholderFormatter() {
    }

    public static String resolve(String identifier, PlayerSession session, double currentMultiplier) {
        return resolve(identifier, session, currentMultiplier, "", "");
    }

    public static String resolve(
            String identifier,
            PlayerSession session,
            double currentMultiplier,
            String dailyResetText,
            String weeklyResetText
    ) {
        if (identifier == null) {
            return "";
        }
        String key = identifier.trim().toLowerCase(Locale.ROOT);
        if (session == null) {
            return switch (key) {
                case "daily_done", "daily_total", "weekly_done", "weekly_total",
                        "streak", "best_streak", "total_completed", "unclaimed" -> "0";
                case "multiplier" -> "1.00";
                case "daily_reset" -> dailyResetText == null ? "" : dailyResetText;
                case "weekly_reset" -> weeklyResetText == null ? "" : weeklyResetText;
                default -> null;
            };
        }
        return switch (key) {
            case "daily_done" -> String.valueOf(countDone(session.dailyQuests()));
            case "daily_total" -> String.valueOf(session.dailyQuests().size());
            case "weekly_done" -> String.valueOf(countDone(session.weeklyQuests()));
            case "weekly_total" -> String.valueOf(session.weeklyQuests().size());
            case "streak" -> String.valueOf(session.profile().streakCount());
            case "best_streak" -> String.valueOf(session.profile().bestStreak());
            case "total_completed" -> String.valueOf(session.profile().totalCompleted());
            case "multiplier" -> String.format(Locale.US, "%.2f", currentMultiplier);
            case "unclaimed" -> String.valueOf(session.countUnclaimed());
            case "daily_reset" -> dailyResetText == null ? "" : dailyResetText;
            case "weekly_reset" -> weeklyResetText == null ? "" : weeklyResetText;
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
