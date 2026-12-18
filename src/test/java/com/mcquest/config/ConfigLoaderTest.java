package com.mcquest.config;

import com.mcquest.model.QuestCycleType;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class ConfigLoaderTest {

    @Test
    void loadsDefaultConfigAndFourteenQuests(@TempDir Path dir) throws IOException {
        Path configPath = copyResource("/config.yml", dir.resolve("config.yml"));
        Path questsPath = copyResource("/quests.yml", dir.resolve("quests.yml"));

        ConfigLoader.LoadedBundle bundle = new ConfigLoader().load(configPath, questsPath);

        assertEquals("vi", bundle.config().language());
        assertEquals("Asia/Ho_Chi_Minh", bundle.config().timezone().getId());
        assertEquals(3, bundle.config().dailyCount());
        assertEquals(2, bundle.config().weeklyCount());
        assertEquals(14, bundle.pool().size());
        assertEquals(9, bundle.pool().byCycle(QuestCycleType.DAILY).size());
        assertEquals(5, bundle.pool().byCycle(QuestCycleType.WEEKLY).size());
        assertTrue(bundle.config().soundsEnabled());
        assertTrue(bundle.config().bossbarEnabled());
        assertEquals(4, bundle.config().bossbarDurationSeconds());
        assertTrue(bundle.config().titleOnComplete());
        assertTrue(bundle.config().ignoreCreativeMode());
        assertTrue(bundle.config().trackPistonMoves());
        assertTrue(bundle.config().ignoreAfkPlaytime());
        assertEquals(300, bundle.config().afkTimeoutSeconds());
        assertTrue(bundle.warnings().isEmpty());
    }

    @Test
    void supportsLegacyConfigWithoutNewGuiFeedbackKeys(@TempDir Path dir) throws IOException {
        Path configPath = dir.resolve("config.yml");
        Files.writeString(configPath, """
                language: vi
                gui:
                  title: "MCQuest Legacy"
                """);
        Path questsPath = copyResource("/quests.yml", dir.resolve("quests.yml"));

        ConfigLoader.LoadedBundle bundle = new ConfigLoader().load(configPath, questsPath);
        assertEquals("MCQuest Legacy", bundle.config().guiTitle());
        assertTrue(bundle.config().soundsEnabled());
        assertTrue(bundle.config().bossbarEnabled());
        assertEquals(4, bundle.config().bossbarDurationSeconds());
        assertTrue(bundle.config().titleOnComplete());
        assertTrue(bundle.config().ignoreCreativeMode());
        assertTrue(bundle.config().trackPistonMoves());
        assertTrue(bundle.config().ignoreAfkPlaytime());
        assertEquals(300, bundle.config().afkTimeoutSeconds());
    }

    @Test
    void rejectsInvalidAfkTimeout(@TempDir Path dir) throws IOException {
        Path configPath = dir.resolve("config.yml");
        Files.writeString(configPath, """
                language: vi
                anti-exploit:
                  afk-timeout-seconds: 5
                """);
        Path questsPath = copyResource("/quests.yml", dir.resolve("quests.yml"));

        ConfigValidationException ex = assertThrows(
                ConfigValidationException.class,
                () -> new ConfigLoader().load(configPath, questsPath)
        );
        assertTrue(String.join("\n", ex.errors()).contains("anti-exploit.afk-timeout-seconds"));
    }

    @Test
    void rejectsInvalidBossbarDuration(@TempDir Path dir) throws IOException {
        Path configPath = dir.resolve("config.yml");
        Files.writeString(configPath, """
                language: vi
                gui:
                  bossbar-duration-seconds: 99
                """);
        Path questsPath = copyResource("/quests.yml", dir.resolve("quests.yml"));

        ConfigValidationException ex = assertThrows(
                ConfigValidationException.class,
                () -> new ConfigLoader().load(configPath, questsPath)
        );
        assertTrue(String.join("\n", ex.errors()).contains("gui.bossbar-duration-seconds"));
    }

    @Test
    void rejectsInvalidConfigAndQuestKeysWithClearErrors(@TempDir Path dir) throws IOException {
        Path configPath = dir.resolve("config.yml");
        Files.writeString(configPath, """
                language: vi
                cycle:
                  timezone: "Invalid/Zone"
                  daily-reset-hour: 27
                  daily-count: 0
                rewards:
                  max-total-multiplier: -1.0
                  full-inventory-policy: BAD_POLICY
                """);
        Path questsPath = dir.resolve("quests.yml");
        Files.writeString(questsPath, """
                quests:
                  bad_quest:
                    name: ""
                    cycle: MONTHLY
                    objective:
                      type: BREAK_BLOCK
                      target: "STONE"
                      amount: -5
                    reward:
                      items:
                        - "NOT_A_REAL_ITEM:3"
                """);

        ConfigValidationException ex = assertThrows(
                ConfigValidationException.class,
                () -> new ConfigLoader().load(configPath, questsPath)
        );

        String joined = String.join("\n", ex.errors());
        assertTrue(joined.contains("cycle.timezone"));
        assertTrue(joined.contains("cycle.daily-reset-hour"));
        assertTrue(joined.contains("cycle.daily-count"));
        assertTrue(joined.contains("quests.bad_quest.cycle"));
        assertTrue(joined.contains("NOT_A_REAL_ITEM"));
    }

    private Path copyResource(String resource, Path dest) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(resource)) {
            assertNotNull(in, "Missing test resource " + resource);
            Files.copy(in, dest);
        }
        return dest;
    }
}
