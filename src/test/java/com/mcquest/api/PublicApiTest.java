package com.mcquest.api;

import com.mcquest.bukkit.McQuestApiImpl;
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
import com.mcquest.service.CycleClock;
import com.mcquest.service.PlayerSession;
import com.mcquest.service.QuestProgressService;
import com.mcquest.service.StreakService;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PublicApiTest {

    @AfterEach
    void tearDown() {
        McQuestProvider.unregister();
    }

    @Test
    void registersPublicApiAndCustomObjectiveHandler() {
        CycleClock clock = new CycleClock(ZoneId.of("Asia/Ho_Chi_Minh"), 0, DayOfWeek.MONDAY);
        QuestProgressService progressService = new QuestProgressService(new StreakService(clock));
        McQuestApiImpl api = new McQuestApiImpl("0.1.0", null, progressService, null);
        McQuestProvider.register(api);

        assertTrue(McQuestProvider.isRegistered());
        assertEquals("0.1.0", McQuestProvider.get().getApiVersion());

        ObjectiveHandler handler = new ObjectiveHandler() {
            @Override
            public String customKey() {
                return "BOSS_KILL";
            }

            @Override
            public boolean matches(ObjectiveSpec spec, String targetKey) {
                return spec.target().equalsIgnoreCase(targetKey);
            }
        };
        McQuestProvider.get().registerObjectiveHandler(handler);
        assertTrue(McQuestProvider.get().getObjectiveHandler("boss_kill").isPresent());

        UUID uuid = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-19T02:00:00Z");
        QuestDefinition customDef = new QuestDefinition(
                "daily_boss", "Hạ Boss", "Hạ Boss", QuestCycleType.DAILY, QuestDifficulty.HARD, 5,
                new ObjectiveSpec(ObjectiveType.CUSTOM, "BOSS_KILL", "WARDEN_KING", 1),
                new RewardSpec(100, 100, List.of(), List.of())
        );
        QuestPoolConfig pool = new QuestPoolConfig(Map.of("daily_boss", customDef));
        McQuestConfig cfg = new McQuestConfig(
                "vi", ZoneId.of("Asia/Ho_Chi_Minh"), 0, DayOfWeek.MONDAY,
                3, 2, 1, 1, true, 1, 0.05, 0.50, 3.0, 2, FullInventoryPolicy.DROP,
                Map.of(QuestDifficulty.EASY, 1.0, QuestDifficulty.MEDIUM, 1.35, QuestDifficulty.HARD, 1.85),
                false, 0.05, 0.7, Map.of(), true, 1024, true, true, 60, "Title"
        );
        PlayerSession session = new PlayerSession(
                uuid,
                PlayerProfile.initial(uuid, "Tester", now),
                "daily:2026-12-19",
                "weekly:2026-W51",
                List.of(new PlayerQuest(
                        1L, uuid, "daily:2026-12-19", QuestCycleType.DAILY, "daily_boss",
                        QuestDifficulty.HARD, ObjectiveType.CUSTOM, "WARDEN_KING", 1, 0,
                        QuestStatus.ACTIVE, null, now, null, null
                )),
                List.of(),
                PlayerCycleState.empty(uuid, "daily:2026-12-19"),
                PlayerCycleState.empty(uuid, "weekly:2026-W51")
        );

        var batch = progressService.applyProgress(
                session, ObjectiveType.CUSTOM, "BOSS_KILL", "WARDEN_KING", 1, cfg, pool, now, null
        );
        assertEquals(1, batch.updates().size());
        assertTrue(batch.updates().get(0).completedNow());
    }
}
