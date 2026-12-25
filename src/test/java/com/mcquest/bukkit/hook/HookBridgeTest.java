package com.mcquest.bukkit.hook;

import com.mcquest.api.ObjectiveType;
import com.mcquest.model.PlayerCycleState;
import com.mcquest.model.PlayerProfile;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDifficulty;
import com.mcquest.model.QuestStatus;
import com.mcquest.service.PlayerSession;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HookBridgeTest {

    @Test
    void noOpEconomyBridgeFallsBackCleanly() {
        NoOpEconomyBridge bridge = new NoOpEconomyBridge();
        assertFalse(bridge.isAvailable());
        assertEquals("None", bridge.providerName());
        assertFalse(bridge.deposit(UUID.randomUUID(), "Tester", 100.0));
        assertEquals("125.50 xu", bridge.formatMoney(125.5));

        bridge.setCurrencySuffix(NoOpEconomyBridge.defaultSuffixForLanguage("en"));
        assertEquals("125.50 coins", bridge.formatMoney(125.5));
    }

    @Test
    void placeholderFormatterResolvesAllPlaceholders() {
        UUID uuid = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-19T02:00:00Z");

        List<PlayerQuest> daily = List.of(
                new PlayerQuest(1L, uuid, "daily:2026-12-19", QuestCycleType.DAILY, "d1",
                        QuestDifficulty.EASY, ObjectiveType.BREAK_BLOCK, "OAK_LOG", 10, 10,
                        QuestStatus.COMPLETED, null, now, now, null),
                new PlayerQuest(2L, uuid, "daily:2026-12-19", QuestCycleType.DAILY, "d2",
                        QuestDifficulty.EASY, ObjectiveType.BREAK_BLOCK, "STONE", 10, 10,
                        QuestStatus.CLAIMED, "tok", now, now, now),
                new PlayerQuest(3L, uuid, "daily:2026-12-19", QuestCycleType.DAILY, "d3",
                        QuestDifficulty.MEDIUM, ObjectiveType.KILL_MOB, "ZOMBIE", 10, 3,
                        QuestStatus.ACTIVE, null, now, null, null)
        );
        List<PlayerQuest> weekly = List.of(
                new PlayerQuest(4L, uuid, "weekly:2026-W51", QuestCycleType.WEEKLY, "w1",
                        QuestDifficulty.HARD, ObjectiveType.BREAK_BLOCK, "DIAMOND_ORE", 12, 12,
                        QuestStatus.COMPLETED, null, now, now, null),
                new PlayerQuest(5L, uuid, "weekly:2026-W51", QuestCycleType.WEEKLY, "w2",
                        QuestDifficulty.MEDIUM, ObjectiveType.PLAYTIME_MINUTES, "ONLINE", 120, 40,
                        QuestStatus.ACTIVE, null, now, null, null)
        );

        PlayerProfile profile = new PlayerProfile(uuid, "Tester", 4, 7, "daily:2026-12-18", 10, now);
        PlayerSession session = new PlayerSession(
                uuid, profile, "daily:2026-12-19", "weekly:2026-W51",
                daily, weekly,
                PlayerCycleState.empty(uuid, "daily:2026-12-19"),
                PlayerCycleState.empty(uuid, "weekly:2026-W51")
        );

        assertEquals("2", PlaceholderFormatter.resolve("daily_done", session, 1.35));
        assertEquals("3", PlaceholderFormatter.resolve("daily_total", session, 1.35));
        assertEquals("1", PlaceholderFormatter.resolve("weekly_done", session, 1.35));
        assertEquals("2", PlaceholderFormatter.resolve("weekly_total", session, 1.35));
        assertEquals("4", PlaceholderFormatter.resolve("streak", session, 1.35));
        assertEquals("7", PlaceholderFormatter.resolve("best_streak", session, 1.35));
        assertEquals("10", PlaceholderFormatter.resolve("total_completed", session, 1.35));
        assertEquals("1.35", PlaceholderFormatter.resolve("multiplier", session, 1.35));
        assertEquals("2", PlaceholderFormatter.resolve("unclaimed", session, 1.35));
        assertEquals("3h 10m", PlaceholderFormatter.resolve("daily_reset", session, 1.35, "3h 10m", "2d 4h"));
        assertEquals("2d 4h", PlaceholderFormatter.resolve("weekly_reset", session, 1.35, "3h 10m", "2d 4h"));
    }
}
