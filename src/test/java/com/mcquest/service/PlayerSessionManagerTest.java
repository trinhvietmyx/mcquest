package com.mcquest.service;

import com.mcquest.api.ObjectiveType;
import com.mcquest.config.McQuestConfig;
import com.mcquest.config.QuestPoolConfig;
import com.mcquest.model.FullInventoryPolicy;
import com.mcquest.model.ObjectiveSpec;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.QuestDifficulty;
import com.mcquest.model.RewardSpec;
import com.mcquest.storage.DatabaseManager;
import com.mcquest.storage.SqliteQuestRepository;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class PlayerSessionManagerTest {

    @Test
    void detectsAndRefreshesOnlineCycleRolloverAndClockReload(@TempDir Path dir) throws Exception {
        try (DatabaseManager db = new DatabaseManager(dir.resolve("session-rollover.db"))) {
            db.initialize();
            SqliteQuestRepository repo = new SqliteQuestRepository(db);
            CycleClock utcClock = new CycleClock(ZoneId.of("UTC"), 0, DayOfWeek.MONDAY);
            QuestAssignmentService assignmentService = new QuestAssignmentService(repo, utcClock, new Random(1L));
            PlayerSessionManager manager = new PlayerSessionManager(db, repo, assignmentService, utcClock);

            McQuestConfig config = defaultConfig();
            QuestPoolConfig pool = samplePool();
            UUID uuid = UUID.randomUUID();
            Instant day1 = Instant.parse("2026-12-19T23:55:00Z");
            Instant day2 = Instant.parse("2026-12-20T00:05:00Z");

            var loaded = manager.loadAsync(uuid, "NightOwl", config, pool, day1).get();
            assertEquals("daily:2026-12-19", loaded.session().dailyCycleKey());
            assertFalse(manager.needsCycleRollover(loaded.session(), day1));
            assertFalse(manager.refreshIfCycleChangedAsync(uuid, "NightOwl", config, pool, day1).get());

            // Cross midnight while online -> rollover detected and refreshed
            assertTrue(manager.needsCycleRollover(loaded.session(), day2));
            assertTrue(manager.refreshIfCycleChangedAsync(uuid, "NightOwl", config, pool, day2).get());
            assertEquals("daily:2026-12-20", manager.get(uuid).orElseThrow().dailyCycleKey());

            // Simulate reload changing timezone from UTC to Asia/Ho_Chi_Minh (+07:00)
            CycleClock vnClock = new CycleClock(ZoneId.of("Asia/Ho_Chi_Minh"), 0, DayOfWeek.MONDAY);
            assignmentService.updateCycleClock(vnClock);
            manager.updateCycleClock(vnClock);
            Instant eveningUtc = Instant.parse("2026-12-20T18:00:00Z"); // 2026-12-21 01:00 in VN
            assertTrue(manager.needsCycleRollover(manager.get(uuid).orElseThrow(), eveningUtc));
            assertTrue(manager.refreshIfCycleChangedAsync(uuid, "NightOwl", config, pool, eveningUtc).get());
            assertEquals("daily:2026-12-21", manager.get(uuid).orElseThrow().dailyCycleKey());
        }
    }

    private McQuestConfig defaultConfig() {
        return new McQuestConfig(
                "vi", ZoneId.of("UTC"), 0, DayOfWeek.MONDAY,
                2, 1, 1, 1, true, 1, 0.05, 0.50, 3.0, 2, FullInventoryPolicy.DROP,
                Map.of(QuestDifficulty.EASY, 1.0, QuestDifficulty.MEDIUM, 1.35, QuestDifficulty.HARD, 1.85),
                false, 0.05, 0.7, Map.of(), true, 1024, true, true, 60, "Title"
        );
    }

    private QuestPoolConfig samplePool() {
        Map<String, QuestDefinition> map = new LinkedHashMap<>();
        for (int i = 1; i <= 4; i++) {
            String id = "daily_q" + i;
            map.put(id, new QuestDefinition(
                    id, "Daily " + i, "Desc", QuestCycleType.DAILY, QuestDifficulty.EASY, 10,
                    new ObjectiveSpec(ObjectiveType.BREAK_BLOCK, "", "STONE", 10),
                    new RewardSpec(100, 100, List.of(), List.of())
            ));
        }
        map.put("weekly_q1", new QuestDefinition(
                "weekly_q1", "Weekly 1", "Desc", QuestCycleType.WEEKLY, QuestDifficulty.MEDIUM, 10,
                new ObjectiveSpec(ObjectiveType.KILL_MOB, "", "ZOMBIE", 20),
                new RewardSpec(500, 500, List.of(), List.of())
        ));
        return new QuestPoolConfig(map);
    }
}
