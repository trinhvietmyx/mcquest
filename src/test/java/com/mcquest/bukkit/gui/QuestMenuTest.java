package com.mcquest.bukkit.gui;

import com.mcquest.bukkit.hud.QuestFeedbackService;
import com.mcquest.model.QuestStatus;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QuestMenuTest {

    @Test
    void verifiesPremiumMultiViewLayoutAndProgressBars() {
        assertEquals(54, QuestMenuLayout.OVERVIEW_SIZE);
        assertEquals(27, QuestMenuLayout.CONFIRM_SIZE);
        assertEquals(1, QuestMenuLayout.SOUND_TOGGLE_SLOT);
        assertEquals(2, QuestMenuLayout.BOSSBAR_TOGGLE_SLOT);
        assertEquals(3, QuestMenuLayout.STREAK_TAB_SLOT);
        assertEquals(4, QuestMenuLayout.PROFILE_SLOT);
        assertEquals(5, QuestMenuLayout.MULTIPLIER_TAB_SLOT);
        assertEquals(6, QuestMenuLayout.LEADERBOARD_TAB_SLOT);
        assertEquals(10, QuestMenuLayout.LEADERBOARD_ENTRY_SLOTS.length);
        assertEquals(45, QuestMenuLayout.LEADERBOARD_SORT_SLOT);
        assertEquals(7, QuestMenuLayout.DAILY_SLOTS.length);
        assertEquals(7, QuestMenuLayout.WEEKLY_SLOTS.length);
        assertEquals(7, QuestMenuLayout.STREAK_DAY_SLOTS.length);
        assertEquals(45, QuestMenuLayout.FILTER_SLOT);
        assertEquals(47, QuestMenuLayout.REROLL_DAILY_SLOT);
        assertEquals(49, QuestMenuLayout.CLAIM_ALL_SLOT);
        assertEquals(51, QuestMenuLayout.REROLL_WEEKLY_SLOT);
        assertEquals(53, QuestMenuLayout.CLOSE_SLOT);
        assertEquals(11, QuestMenuLayout.CONFIRM_YES_SLOT);
        assertEquals(15, QuestMenuLayout.CONFIRM_CANCEL_SLOT);

        assertEquals("[████░░░░░░]", QuestMenuLayout.progressBar(4, 10, 10));
        assertEquals(40, QuestMenuLayout.percent(4, 10));
        assertTrue(QuestMenuLayout.progressBarRich(2, 10, 12).contains("<#60a5fa>"));
        assertTrue(QuestMenuLayout.progressBarRich(6, 10, 12).contains("<#fbbf24>"));
        assertTrue(QuestMenuLayout.progressBarRich(10, 10, 12).contains("<#10b981>"));
        assertEquals("2 giờ 15 phút", QuestMenuLayout.formatDuration(Duration.ofMinutes(135)));
        assertEquals("2h 15m", QuestMenuLayout.formatDuration(Duration.ofMinutes(135), "en"));
        assertEquals("1d 3h", QuestMenuLayout.formatDuration(Duration.ofHours(27), "en"));
        assertEquals("All", QuestFilterMode.ALL.label("en"));
        assertEquals("Active", QuestFilterMode.ACTIVE.label("en"));
        assertEquals("Ready", QuestFilterMode.COMPLETED.label("en"));
        assertEquals("Tất cả", QuestFilterMode.ALL.label("vi"));

        // Filter cycling & status matching
        assertEquals(QuestFilterMode.ACTIVE, QuestFilterMode.ALL.next());
        assertEquals(QuestFilterMode.COMPLETED, QuestFilterMode.ACTIVE.next());
        assertEquals(QuestFilterMode.ALL, QuestFilterMode.COMPLETED.next());
        assertTrue(QuestFilterMode.ALL.matches(QuestStatus.CLAIMED));
        assertTrue(QuestFilterMode.ACTIVE.matches(QuestStatus.ACTIVE));
        assertFalse(QuestFilterMode.ACTIVE.matches(QuestStatus.COMPLETED));
        assertTrue(QuestFilterMode.COMPLETED.matches(QuestStatus.COMPLETED));
        assertTrue(QuestFilterMode.COMPLETED.matches(QuestStatus.CLAIMING));
        assertFalse(QuestFilterMode.COMPLETED.matches(QuestStatus.ACTIVE));

        UUID uuid = UUID.randomUUID();
        QuestMenuHolder holder = new QuestMenuHolder(
                uuid,
                QuestMenuView.OVERVIEW,
                QuestFilterMode.ACTIVE,
                Map.of(10, 42L, 28, 99L)
        );
        assertEquals(uuid, holder.playerUuid());
        assertEquals(QuestMenuView.OVERVIEW, holder.view());
        assertEquals(QuestFilterMode.ACTIVE, holder.filterMode());
        assertEquals(42L, holder.questRowIdAt(10).orElseThrow());
        assertEquals(99L, holder.questRowIdAt(28).orElseThrow());
        assertTrue(holder.questRowIdAt(4).isEmpty());

        // Feedback toggle & cooldown pure helpers
        QuestFeedbackService feedback = new QuestFeedbackService(null);
        assertTrue(feedback.isSoundEnabledFor(uuid));
        assertTrue(feedback.isBossbarEnabledFor(uuid));
        assertFalse(feedback.toggleSound(uuid));
        assertFalse(feedback.isSoundEnabledFor(uuid));
        assertTrue(feedback.toggleSound(uuid));
        assertFalse(feedback.toggleBossbar(uuid));
        assertFalse(feedback.isBossbarEnabledFor(uuid));
        assertTrue(feedback.shouldEmitProgressFeedback(uuid, 1000L, 750, false));
        assertFalse(feedback.shouldEmitProgressFeedback(uuid, 1500L, 750, false));
        assertTrue(feedback.shouldEmitProgressFeedback(uuid, 1600L, 750, true)); // completion bypasses cooldown
        assertTrue(feedback.shouldEmitProgressFeedback(uuid, 2400L, 750, false));
        feedback.onPlayerQuit(uuid);
        assertTrue(feedback.isBossbarEnabledFor(uuid));
    }
}
