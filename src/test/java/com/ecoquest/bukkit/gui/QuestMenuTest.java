package com.ecoquest.bukkit.gui;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QuestMenuTest {

    @Test
    void verifiesLayoutSlotsProgressBarsAndHolderMappings() {
        assertEquals(45, QuestMenuLayout.INVENTORY_SIZE);
        assertEquals(4, QuestMenuLayout.PROFILE_SLOT);
        assertEquals(7, QuestMenuLayout.DAILY_SLOTS.length);
        assertEquals(7, QuestMenuLayout.WEEKLY_SLOTS.length);
        assertEquals(38, QuestMenuLayout.REROLL_DAILY_SLOT);
        assertEquals(40, QuestMenuLayout.CLAIM_ALL_SLOT);
        assertEquals(42, QuestMenuLayout.REROLL_WEEKLY_SLOT);
        assertEquals(44, QuestMenuLayout.CLOSE_SLOT);

        assertEquals("[████░░░░░░]", QuestMenuLayout.progressBar(4, 10, 10));
        assertEquals(40, QuestMenuLayout.percent(4, 10));
        assertEquals("2 giờ 15 phút", QuestMenuLayout.formatDuration(Duration.ofMinutes(135)));

        UUID uuid = UUID.randomUUID();
        QuestMenuHolder holder = new QuestMenuHolder(uuid, java.util.Map.of(10, 42L, 19, 99L));
        assertEquals(uuid, holder.playerUuid());
        assertEquals(42L, holder.questRowIdAt(10).orElseThrow());
        assertEquals(99L, holder.questRowIdAt(19).orElseThrow());
        assertTrue(holder.questRowIdAt(4).isEmpty());
    }
}
