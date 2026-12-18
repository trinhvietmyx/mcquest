package com.ecoquest.service;

import com.ecoquest.api.ObjectiveType;
import com.ecoquest.config.EcoQuestConfig;
import com.ecoquest.config.QuestPoolConfig;
import com.ecoquest.model.FullInventoryPolicy;
import com.ecoquest.model.ObjectiveSpec;
import com.ecoquest.model.PlayerQuest;
import com.ecoquest.model.QuestCycleType;
import com.ecoquest.model.QuestDefinition;
import com.ecoquest.model.QuestDifficulty;
import com.ecoquest.model.QuestStatus;
import com.ecoquest.model.RewardSpec;
import com.ecoquest.storage.DatabaseManager;
import com.ecoquest.storage.SqliteQuestRepository;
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

            EcoQuestConfig config = defaultConfig();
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

    private EcoQuestConfig defaultConfig() {
        return new EcoQuestConfig(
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
