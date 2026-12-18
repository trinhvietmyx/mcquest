package com.ecoquest.api;

import com.ecoquest.bukkit.EcoQuestApiImpl;
import com.ecoquest.config.EcoQuestConfig;
import com.ecoquest.config.QuestPoolConfig;
import com.ecoquest.model.FullInventoryPolicy;
import com.ecoquest.model.ObjectiveSpec;
import com.ecoquest.model.PlayerCycleState;
import com.ecoquest.model.PlayerProfile;
import com.ecoquest.model.PlayerQuest;
import com.ecoquest.model.QuestCycleType;
import com.ecoquest.model.QuestDefinition;
import com.ecoquest.model.QuestDifficulty;
import com.ecoquest.model.QuestStatus;
import com.ecoquest.model.RewardSpec;
import com.ecoquest.service.CycleClock;
import com.ecoquest.service.PlayerSession;
import com.ecoquest.service.QuestProgressService;
import com.ecoquest.service.StreakService;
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
        EcoQuestProvider.unregister();
    }

    @Test
    void registersPublicApiAndCustomObjectiveHandler() {
        CycleClock clock = new CycleClock(ZoneId.of("Asia/Ho_Chi_Minh"), 0, DayOfWeek.MONDAY);
        QuestProgressService progressService = new QuestProgressService(new StreakService(clock));
        EcoQuestApiImpl api = new EcoQuestApiImpl("0.1.0", null, progressService, null);
        EcoQuestProvider.register(api);

        assertTrue(EcoQuestProvider.isRegistered());
        assertEquals("0.1.0", EcoQuestProvider.get().getApiVersion());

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
        EcoQuestProvider.get().registerObjectiveHandler(handler);
        assertTrue(EcoQuestProvider.get().getObjectiveHandler("boss_kill").isPresent());

        UUID uuid = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-19T02:00:00Z");
        QuestDefinition customDef = new QuestDefinition(
                "daily_boss", "Hạ Boss", "Hạ Boss", QuestCycleType.DAILY, QuestDifficulty.HARD, 5,
                new ObjectiveSpec(ObjectiveType.CUSTOM, "BOSS_KILL", "WARDEN_KING", 1),
                new RewardSpec(100, 100, List.of(), List.of())
        );
        QuestPoolConfig pool = new QuestPoolConfig(Map.of("daily_boss", customDef));
        EcoQuestConfig cfg = new EcoQuestConfig(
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
