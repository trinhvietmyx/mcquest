package com.ecoquest.bukkit.command;

import com.ecoquest.model.QuestCycleType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CommandValidationTest {

    @Test
    void parsesCycleTypesAmountsAndResetScopesSafely() {
        assertEquals(QuestCycleType.DAILY, CommandParser.parseCycleType("daily").orElseThrow());
        assertEquals(QuestCycleType.DAILY, CommandParser.parseCycleType("ngay").orElseThrow());
        assertEquals(QuestCycleType.WEEKLY, CommandParser.parseCycleType("WEEKLY").orElseThrow());
        assertTrue(CommandParser.parseCycleType("monthly").isEmpty());

        assertEquals(15, CommandParser.parsePositiveAmount("15").orElseThrow());
        assertTrue(CommandParser.parsePositiveAmount("0").isEmpty());
        assertTrue(CommandParser.parsePositiveAmount("-3").isEmpty());
        assertTrue(CommandParser.parsePositiveAmount("abc").isEmpty());

        assertEquals(CommandParser.ResetScope.DAILY, CommandParser.parseResetScope("daily"));
        assertEquals(CommandParser.ResetScope.WEEKLY, CommandParser.parseResetScope("WEEKLY"));
        assertEquals(CommandParser.ResetScope.ALL, CommandParser.parseResetScope("all"));
        assertNull(CommandParser.parseResetScope("invalid"));
    }
}
