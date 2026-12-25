package com.mcquest.bukkit.gui;

import java.time.Duration;

/**
 * Pure constants and formatting helpers for the 54-slot multi-view MCQuest Chest GUI.
 */
public final class QuestMenuLayout {
    public static final int OVERVIEW_SIZE = 54;
    public static final int CONFIRM_SIZE = 27;

    // OVERVIEW (54 slots)
    public static final int SOUND_TOGGLE_SLOT = 1;
    public static final int BOSSBAR_TOGGLE_SLOT = 2;
    public static final int STREAK_TAB_SLOT = 3;
    public static final int PROFILE_SLOT = 4;
    public static final int MULTIPLIER_TAB_SLOT = 5;
    public static final int LEADERBOARD_TAB_SLOT = 6;

    public static final int DAILY_TAG_SLOT = 9;
    public static final int[] DAILY_SLOTS = {10, 11, 12, 13, 14, 15, 16};

    public static final int WEEKLY_TAG_SLOT = 27;
    public static final int[] WEEKLY_SLOTS = {28, 29, 30, 31, 32, 33, 34};

    public static final int FILTER_SLOT = 45;
    public static final int REROLL_DAILY_SLOT = 47;
    public static final int CLAIM_ALL_SLOT = 49;
    public static final int REROLL_WEEKLY_SLOT = 51;
    public static final int CLOSE_SLOT = 53;

    // STREAK_ROADMAP (54 slots)
    public static final int[] STREAK_DAY_SLOTS = {19, 20, 21, 22, 23, 24, 25};

    // MULTIPLIER_BREAKDOWN (54 slots)
    public static final int DIFF_CARD_SLOT = 19;
    public static final int STREAK_CARD_SLOT = 21;
    public static final int BOOST_CARD_SLOT = 23;
    public static final int ANTI_INFLATION_CARD_SLOT = 25;
    public static final int SUMMARY_BEACON_SLOT = 40;

    // LEADERBOARD (54 slots)
    public static final int[] LEADERBOARD_ENTRY_SLOTS = {10, 11, 12, 13, 14, 15, 16, 21, 22, 23};
    public static final int LEADERBOARD_SORT_SLOT = 45;

    // Shared navigation
    public static final int BACK_SLOT = 49;

    // CONFIRM_REROLL_* (27 slots)
    public static final int CONFIRM_YES_SLOT = 11;
    public static final int CONFIRM_INFO_SLOT = 13;
    public static final int CONFIRM_CANCEL_SLOT = 15;

    private QuestMenuLayout() {
    }

    public static String progressBar(int progress, int target, int width) {
        if (target <= 0 || width <= 0) {
            return "";
        }
        int clamped = Math.max(0, Math.min(progress, target));
        int filled = (int) Math.round((clamped / (double) target) * width);
        StringBuilder sb = new StringBuilder(width + 2);
        sb.append('[');
        for (int i = 0; i < width; i++) {
            sb.append(i < filled ? '█' : '░');
        }
        sb.append(']');
        return sb.toString();
    }

    public static String progressBarRich(int progress, int target, int width) {
        if (target <= 0 || width <= 0) {
            return "";
        }
        int clamped = Math.max(0, Math.min(progress, target));
        int filled = (int) Math.round((clamped / (double) target) * width);
        int pct = percent(progress, target);
        String colorTag = pct >= 100 ? "<#10b981>" : (pct >= 50 ? "<#fbbf24>" : "<#60a5fa>");
        StringBuilder sb = new StringBuilder();
        sb.append("<dark_gray>⟦</dark_gray>").append(colorTag);
        for (int i = 0; i < filled; i++) {
            sb.append('■');
        }
        sb.append("</").append(colorTag.substring(1)).append("<dark_gray>");
        for (int i = filled; i < width; i++) {
            sb.append('□');
        }
        sb.append("⟧</dark_gray>");
        return sb.toString();
    }

    public static int percent(int progress, int target) {
        if (target <= 0) return 0;
        return (int) Math.round(Math.max(0, Math.min(progress, target)) * 100.0 / target);
    }

    public static String formatDuration(Duration duration) {
        return formatDuration(duration, "vi");
    }

    public static String formatDuration(Duration duration, String language) {
        long totalSeconds = Math.max(0L, duration.toSeconds());
        long days = totalSeconds / 86400;
        long hours = (totalSeconds % 86400) / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        boolean en = "en".equalsIgnoreCase(language);
        if (days > 0) {
            return en ? days + "d " + hours + "h" : days + " ngày " + hours + " giờ";
        }
        if (hours > 0) {
            return en ? hours + "h " + minutes + "m" : hours + " giờ " + minutes + " phút";
        }
        return en ? Math.max(1, minutes) + "m" : Math.max(1, minutes) + " phút";
    }
}
