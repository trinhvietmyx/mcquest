package com.mcquest.config;

import com.mcquest.model.QuestCycleType;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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
        assertEquals(750, bundle.config().progressFeedbackCooldownMs());
        assertEquals(10, bundle.config().maxRetainedBackups());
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
        assertEquals(750, bundle.config().progressFeedbackCooldownMs());
        assertEquals(10, bundle.config().maxRetainedBackups());
    }

    @Test
    void rejectsInvalidFeedbackCooldownAndBackupRetention(@TempDir Path dir) throws IOException {
        Path configPath = dir.resolve("config.yml");
        Files.writeString(configPath, """
                language: en
                gui:
                  progress-feedback-cooldown-ms: 99999
                backup:
                  max-retained-files: -2
                """);
        Path questsPath = copyResource("/quests.yml", dir.resolve("quests.yml"));

        ConfigValidationException ex = assertThrows(
                ConfigValidationException.class,
                () -> new ConfigLoader().load(configPath, questsPath)
        );
        String joined = String.join("\n", ex.errors());
        assertTrue(joined.contains("gui.progress-feedback-cooldown-ms"));
        assertTrue(joined.contains("backup.max-retained-files"));
    }

    @Test
    void parsesMultiTargetsAndRichCustomRewardItems(@TempDir Path dir) throws IOException {
        Path configPath = dir.resolve("config.yml");
        Files.writeString(configPath, "language: en\n");
        Path questsPath = dir.resolve("quests.yml");
        Files.writeString(questsPath, """
                quests:
                  custom_logger:
                    name: "Master Logger"
                    description: "Chop any log."
                    cycle: DAILY
                    difficulty: MEDIUM
                    weight: 10
                    objective:
                      type: BREAK_BLOCK
                      targets:
                        - "#LOGS"
                        - "BAMBOO_BLOCK"
                      amount: 16
                    reward:
                      money-min: 200
                      money-max: 300
                      items:
                        - "BREAD:4"
                        - material: IRON_AXE
                          amount: 1
                          name: "<gold>Lumberjack Axe</gold>"
                          lore:
                            - "<gray>Quest reward</gray>"
                          enchantments:
                            efficiency: 3
                          custom-model-data: 1001
                """);

        ConfigLoader.LoadedBundle bundle = new ConfigLoader().load(configPath, questsPath);
        assertEquals("<gradient:#10b981:#f59e0b><bold>✦ MCQuest</bold></gradient> <dark_gray>┃</dark_gray> <gray>Survival Quests</gray>",
                bundle.config().guiTitle());
        var def = bundle.pool().findById("custom_logger").orElseThrow();
        assertEquals("#LOGS,BAMBOO_BLOCK", def.objective().target());
        assertEquals(2, def.reward().items().size());
        var rich = def.reward().items().get(1);
        assertEquals("IRON_AXE", rich.material());
        assertEquals("<gold>Lumberjack Axe</gold>", rich.displayName());
        assertEquals(List.of("<gray>Quest reward</gray>"), rich.lore());
        assertEquals(3, rich.enchantments().get("efficiency"));
        assertEquals(1001, rich.customModelData());
        assertTrue(rich.hasCustomMeta());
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

    @Test
    void warnsWhenUnknownObjectiveTypeFallsBackToCustom(@TempDir Path dir) throws IOException {
        Path configPath = dir.resolve("config.yml");
        Files.writeString(configPath, "language: en\n");
        Path questsPath = dir.resolve("quests.yml");
        Files.writeString(questsPath, """
                quests:
                  typo_quest:
                    name: "Typo Quest"
                    cycle: DAILY
                    difficulty: EASY
                    weight: 10
                    objective:
                      type: BREAK_BLCK
                      target: "STONE"
                      amount: 5
                    reward:
                      money-min: 10
                      money-max: 10
                """);

        ConfigLoader.LoadedBundle bundle = new ConfigLoader().load(configPath, questsPath);
        assertEquals(1, bundle.pool().size());
        assertTrue(bundle.warnings().stream().anyMatch(w -> w.contains("BREAK_BLCK")));
    }

    private Path copyResource(String resource, Path dest) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(resource)) {
            assertNotNull(in, "Missing test resource " + resource);
            Files.copy(in, dest);
        }
        return dest;
    }
}
