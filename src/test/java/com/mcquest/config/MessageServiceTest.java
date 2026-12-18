package com.mcquest.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.InvalidConfigurationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class MessageServiceTest {

    @Test
    void loadsVietnameseAndEnglishMessagesAndRendersPlaceholders(@TempDir Path dir)
            throws IOException, InvalidConfigurationException {
        Path viPath = copyResource("/messages_vi.yml", dir.resolve("messages_vi.yml"));
        Path enPath = copyResource("/messages_en.yml", dir.resolve("messages_en.yml"));

        MessageService vi = MessageService.load(viPath);
        MessageService en = MessageService.load(enPath);

        Component viComp = vi.format("quest-claimed", Map.of("name", "Thợ Chặt Gỗ", "reward", "250.00 xu"));
        String viPlain = PlainTextComponentSerializer.plainText().serialize(viComp);
        assertTrue(viPlain.contains("[MCQuest]"));
        assertTrue(viPlain.contains("Thợ Chặt Gỗ"));
        assertTrue(viPlain.contains("250.00 xu"));

        Component enComp = en.format("streak-info", false, Map.of("streak", "4", "best", "7", "multiplier", "1.20"));
        String enPlain = PlainTextComponentSerializer.plainText().serialize(enComp);
        assertTrue(enPlain.contains("4 day(s)"));
        assertTrue(enPlain.contains("x1.20"));

        assertTrue(PlainTextComponentSerializer.plainText().serialize(vi.format("toggle-sound-off", Map.of())).contains("TẮT"));
        assertTrue(PlainTextComponentSerializer.plainText().serialize(en.format("toggle-sound-off", Map.of())).contains("DISABLED"));
        assertTrue(PlainTextComponentSerializer.plainText().serialize(vi.format("toggle-bossbar-on", Map.of())).contains("BẬT"));
        assertTrue(PlainTextComponentSerializer.plainText().serialize(en.format("toggle-bossbar-on", Map.of())).contains("ENABLED"));
        assertEquals("fallback", en.raw("non-existent-key", "fallback"));
    }

    private Path copyResource(String resource, Path dest) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(resource)) {
            assertNotNull(in);
            Files.copy(in, dest);
        }
        return dest;
    }
}
