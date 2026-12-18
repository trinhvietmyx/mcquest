package com.ecoquest.service;

import com.ecoquest.config.EcoQuestConfig;
import com.ecoquest.model.FullInventoryPolicy;
import com.ecoquest.model.PlayerProfile;
import com.ecoquest.model.QuestDifficulty;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StreakServiceTest {

    @Test
    void incrementsOncePerConsecutiveDayAndResetsWhenSkipped() {
        CycleClock clock = new CycleClock(ZoneId.of("Asia/Ho_Chi_Minh"), 0, DayOfWeek.MONDAY);
        StreakService service = new StreakService(clock);
        EcoQuestConfig config = new EcoQuestConfig(
                "vi", ZoneId.of("Asia/Ho_Chi_Minh"), 0, DayOfWeek.MONDAY,
                3, 2, 1, 1, true, 1, 0.10, 0.50, 3.0, 2, FullInventoryPolicy.DROP,
                Map.of(QuestDifficulty.EASY, 1.0, QuestDifficulty.MEDIUM, 1.35, QuestDifficulty.HARD, 1.85),
                false, 0.05, 0.7, Map.of(), true, 1024, true, true, 60, "Title"
        );

        UUID uuid = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-19T02:00:00Z");
        PlayerProfile profile = PlayerProfile.initial(uuid, "Player1", now);

        // Day 1 completion -> streak = 1
        var d1 = service.onDailyQuestCompleted(profile, "daily:2026-12-19", 1, config, now);
        assertTrue(d1.streakIncremented());
        assertEquals(1, d1.profile().streakCount());

        // Second quest same day -> streak stays 1
        var d1b = service.onDailyQuestCompleted(d1.profile(), "daily:2026-12-19", 2, config, now);
        assertFalse(d1b.streakIncremented());
        assertEquals(1, d1b.profile().streakCount());

        // Day 2 consecutive -> streak = 2
        var d2 = service.onDailyQuestCompleted(d1b.profile(), "daily:2026-12-20", 1, config, now);
        assertTrue(d2.streakIncremented());
        assertEquals(2, d2.profile().streakCount());

        // Skipped Dec 21, completes Dec 22 -> streak resets to 1, bestStreak remains 2
        var d4 = service.onDailyQuestCompleted(d2.profile(), "daily:2026-12-22", 1, config, now);
        assertTrue(d4.streakIncremented());
        assertEquals(1, d4.profile().streakCount());
        assertEquals(2, d4.profile().bestStreak());
        assertEquals(1.10, service.streakMultiplier(1, config), 0.0001);
        assertEquals(1.50, service.streakMultiplier(10, config), 0.0001); // capped at +0.50
    }
}
