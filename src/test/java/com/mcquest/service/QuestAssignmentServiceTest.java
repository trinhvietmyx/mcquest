package com.mcquest.service;

import com.mcquest.api.ObjectiveType;
import com.mcquest.config.McQuestConfig;
import com.mcquest.config.QuestPoolConfig;
import com.mcquest.model.FullInventoryPolicy;
import com.mcquest.model.ObjectiveSpec;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.QuestDifficulty;
import com.mcquest.model.QuestStatus;
import com.mcquest.model.RewardSpec;
import com.mcquest.storage.DatabaseManager;
import com.mcquest.storage.SqliteQuestRepository;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class QuestAssignmentServiceTest {

    @Test
    void assignsNonDuplicateQuestsAndEnforcesRerollLimits(@TempDir Path dir) throws Exception {
        try (DatabaseManager db = new DatabaseManager(dir.resolve("test.db"))) {
            db.initialize();
            SqliteQuestRepository repo = new SqliteQuestRepository(db);
            CycleClock clock = new CycleClock(ZoneId.of("Asia/Ho_Chi_Minh"), 0, DayOfWeek.MONDAY);
            QuestAssignmentService service = new QuestAssignmentService(repo, clock, new Random(42L));

            McQuestConfig config = defaultConfig();
            QuestPoolConfig pool = samplePool();
            UUID uuid = UUID.randomUUID();
            Instant now = Instant.parse("2026-12-19T02:00:00Z");

            List<PlayerQuest> assigned = service.ensureCycleAssigned(uuid, QuestCycleType.DAILY, config, pool, now);
            assertEquals(3, assigned.size());
            Set<String> ids = new HashSet<>();
            assigned.forEach(q -> ids.add(q.questId()));
            assertEquals(3, ids.size());

            // Complete first quest, keep 2 active
            PlayerQuest first = assigned.get(0);
            repo.updateQuestProgress(first.id(), first.targetAmount(), QuestStatus.COMPLETED, now);

            // Reroll 1: succeeds, preserves COMPLETED quest, replaces 2 ACTIVE quests without duplicates
            QuestAssignmentService.RerollOutcome r1 = service.reroll(uuid, QuestCycleType.DAILY, config, pool, now);
            assertEquals(QuestAssignmentService.RerollStatus.SUCCESS, r1.status());
            assertEquals(0, r1.remainingRerolls());
            assertEquals(3, r1.quests().size());
            assertTrue(r1.quests().stream().anyMatch(q -> q.questId().equals(first.questId()) && q.status() == QuestStatus.COMPLETED));

            // Reroll 2: blocked because daily-rerolls = 1
            QuestAssignmentService.RerollOutcome r2 = service.reroll(uuid, QuestCycleType.DAILY, config, pool, now);
            assertEquals(QuestAssignmentService.RerollStatus.NO_REROLLS_LEFT, r2.status());
        }
    }

    @Test
    void rerollTransactionRollsBackOnDuplicateConstraintAndUpdateCycleClockApplies(@TempDir Path dir) throws Exception {
        try (DatabaseManager db = new DatabaseManager(dir.resolve("reroll-atomic.db"))) {
            db.initialize();
            SqliteQuestRepository repo = new SqliteQuestRepository(db);
            CycleClock vnClock = new CycleClock(ZoneId.of("Asia/Ho_Chi_Minh"), 0, DayOfWeek.MONDAY);
            QuestAssignmentService service = new QuestAssignmentService(repo, vnClock, new Random(7L));

            McQuestConfig config = defaultConfig();
            QuestPoolConfig pool = samplePool();
            UUID uuid = UUID.randomUUID();
            Instant now = Instant.parse("2026-12-19T18:00:00Z"); // 2026-12-20 01:00 in Asia/Ho_Chi_Minh

            List<PlayerQuest> assigned = service.ensureCycleAssigned(uuid, QuestCycleType.DAILY, config, pool, now);
            assertEquals("daily:2026-12-20", assigned.get(0).cycleKey());
            String cycleKey = assigned.get(0).cycleKey();

            // Attempt atomic reroll with duplicate quest_id to trigger SQLite UNIQUE constraint failure
            PlayerQuest dup = new PlayerQuest(
                    0L, uuid, cycleKey, QuestCycleType.DAILY, "dup_id",
                    QuestDifficulty.EASY, ObjectiveType.BREAK_BLOCK, "STONE", 10, 0,
                    QuestStatus.ACTIVE, null, now, null, null
            );
            assertThrows(IllegalStateException.class, () ->
                    repo.replaceActiveQuestsAndIncrementReroll(uuid, cycleKey, List.of(dup, dup))
            );

            // Original active quests and rerolls_used must be completely intact
            List<PlayerQuest> afterRollback = repo.findQuests(uuid, cycleKey);
            assertEquals(3, afterRollback.size());
            assertEquals(0, repo.getOrCreateCycleState(uuid, cycleKey).rerollsUsed());

            // Switching clock to UTC should change the resolved cycle key for the same instant
            CycleClock utcClock = new CycleClock(ZoneId.of("UTC"), 0, DayOfWeek.MONDAY);
            service.updateCycleClock(utcClock);
            List<PlayerQuest> utcAssigned = service.ensureCycleAssigned(uuid, QuestCycleType.DAILY, config, pool, now);
            assertEquals("daily:2026-12-19", utcAssigned.get(0).cycleKey());
        }
    }

    private McQuestConfig defaultConfig() {
        return new McQuestConfig(
                "vi", ZoneId.of("Asia/Ho_Chi_Minh"), 0, DayOfWeek.MONDAY,
                3, 2, 1, 1, true, 1, 0.05, 0.50, 3.0, 2, FullInventoryPolicy.DROP,
                Map.of(QuestDifficulty.EASY, 1.0, QuestDifficulty.MEDIUM, 1.35, QuestDifficulty.HARD, 1.85),
                false, 0.05, 0.7, Map.of(), true, 1024, true, true, 60, "Title"
        );
    }

    private QuestPoolConfig samplePool() {
        Map<String, QuestDefinition> map = new LinkedHashMap<>();
        for (int i = 1; i <= 6; i++) {
            String id = "daily_q" + i;
            map.put(id, new QuestDefinition(
                    id, "Quest " + i, "Desc", QuestCycleType.DAILY, QuestDifficulty.EASY, 10,
                    new ObjectiveSpec(ObjectiveType.BREAK_BLOCK, "", "STONE", 10),
                    new RewardSpec(100, 100, List.of(), List.of())
            ));
        }
        return new QuestPoolConfig(map);
    }
}
