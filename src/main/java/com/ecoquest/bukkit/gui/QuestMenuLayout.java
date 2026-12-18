package com.ecoquest.bukkit.gui;

import java.time.Duration;

/**
 * Pure constants and formatting helpers for the 45-slot EcoQuest Chest GUI.
 */
public final class QuestMenuLayout {
    public static final int INVENTORY_SIZE = 45;
    public static final int PROFILE_SLOT = 4;
    public static final int DAILY_TAG_SLOT = 9;
    public static final int[] DAILY_SLOTS = {10, 11, 12, 13, 14, 15, 16};
    public static final int WEEKLY_TAG_SLOT = 18;
    public static final int[] WEEKLY_SLOTS = {19, 20, 21, 22, 23, 24, 25};
    public static final int REROLL_DAILY_SLOT = 38;
    public static final int CLAIM_ALL_SLOT = 40;
    public static final int REROLL_WEEKLY_SLOT = 42;
    public static final int CLOSE_SLOT = 44;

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

    public static int percent(int progress, int target) {
        if (target <= 0) return 0;
        return (int) Math.round(Math.max(0, Math.min(progress, target)) * 100.0 / target);
    }

    public static String formatDuration(Duration duration) {
        long totalSeconds = Math.max(0L, duration.toSeconds());
        long days = totalSeconds / 86400;
        long hours = (totalSeconds % 86400) / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        if (days > 0) {
            return days + " ngày " + hours + " giờ";
        }
        if (hours > 0) {
            return hours + " giờ " + minutes + " phút";
        }
        return Math.max(1, minutes) + " phút";
    }
}
