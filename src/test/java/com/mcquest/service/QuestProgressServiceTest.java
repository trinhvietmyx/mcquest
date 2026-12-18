package com.mcquest.service;

import com.mcquest.api.ObjectiveType;
import com.mcquest.config.McQuestConfig;
import com.mcquest.config.QuestPoolConfig;
import com.mcquest.model.FullInventoryPolicy;
import com.mcquest.model.ObjectiveSpec;
import com.mcquest.model.PlayerCycleState;
import com.mcquest.model.PlayerProfile;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.QuestDifficulty;
import com.mcquest.model.QuestStatus;
import com.mcquest.model.RewardSpec;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QuestProgressServiceTest {

    @Test
    void tracksAllSevenObjectiveTypesAndClampsAtTarget() {
        CycleClock clock = new CycleClock(ZoneId.of("Asia/Ho_Chi_Minh"), 0, DayOfWeek.MONDAY);
        QuestProgressService progressService = new QuestProgressService(new StreakService(clock));
        McQuestConfig config = new McQuestConfig(
                "vi", ZoneId.of("Asia/Ho_Chi_Minh"), 0, DayOfWeek.MONDAY,
                3, 2, 1, 1, true, 1, 0.05, 0.50, 3.0, 2, FullInventoryPolicy.DROP,
                Map.of(QuestDifficulty.EASY, 1.0, QuestDifficulty.MEDIUM, 1.35, QuestDifficulty.HARD, 1.85),
                false, 0.05, 0.7, Map.of(), true, 1024, true, true, 60, "Title"
        );

        UUID uuid = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-19T02:00:00Z");

        ObjectiveType[] types = {
                ObjectiveType.BREAK_BLOCK,
                ObjectiveType.PLACE_BLOCK,
                ObjectiveType.KILL_MOB,
                ObjectiveType.FISH_ITEM,
                ObjectiveType.CRAFT_ITEM,
                ObjectiveType.HARVEST_CROP,
                ObjectiveType.PLAYTIME_MINUTES
        };
        String[] targets = {"OAK_LOG", "COBBLESTONE", "ZOMBIE", "ANY", "BREAD", "WHEAT", "ONLINE"};

        Map<String, QuestDefinition> defs = new LinkedHashMap<>();
        List<PlayerQuest> quests = new java.util.ArrayList<>();
        for (int i = 0; i < types.length; i++) {
            String qId = "q_" + types[i].name();
            defs.put(qId, new QuestDefinition(
                    qId, qId, "Desc", QuestCycleType.DAILY, QuestDifficulty.EASY, 10,
                    new ObjectiveSpec(types[i], "", targets[i], 5),
                    new RewardSpec(50, 50, List.of(), List.of())
            ));
            quests.add(new PlayerQuest(
                    i + 1L, uuid, "daily:2026-12-19", QuestCycleType.DAILY, qId,
                    QuestDifficulty.EASY, types[i], targets[i], 5, 0, QuestStatus.ACTIVE,
                    null, now, null, null
            ));
        }

        QuestPoolConfig pool = new QuestPoolConfig(defs);
        PlayerSession session = new PlayerSession(
                uuid,
                PlayerProfile.initial(uuid, "Tester", now),
                "daily:2026-12-19",
                "weekly:2026-W51",
                quests,
                List.of(),
                PlayerCycleState.empty(uuid, "daily:2026-12-19"),
                PlayerCycleState.empty(uuid, "weekly:2026-W51")
        );

        for (int i = 0; i < types.length; i++) {
            String incomingTarget = types[i] == ObjectiveType.FISH_ITEM ? "COD" : targets[i];
            var res = progressService.applyProgress(
                    session, types[i], "", incomingTarget, 10, config, pool, now, null
            );
            assertEquals(1, res.updates().size());
            assertEquals(5, res.updates().get(0).newProgress());
            assertEquals(QuestStatus.COMPLETED, res.updates().get(0).quest().status());
        }

        // Subsequent progress must not exceed or double-complete
        var extra = progressService.applyProgress(
                session, ObjectiveType.BREAK_BLOCK, "", "OAK_LOG", 3, config, pool, now, null
        );
        assertTrue(extra.updates().isEmpty());
        assertEquals(7, session.profile().totalCompleted());
    }
}
