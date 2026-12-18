package com.ecoquest.service;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CycleClockTest {

    @Test
    void computesDailyAndWeeklyCyclesInVietnamTimezone() {
        CycleClock clock = new CycleClock(ZoneId.of("Asia/Ho_Chi_Minh"), 0, DayOfWeek.MONDAY);

        // 2026-12-19 23:59:59 +07:00 == 2026-12-19T16:59:59Z
        Instant beforeMidnight = Instant.parse("2026-12-19T16:59:59Z");
        // 2026-12-20 00:00:00 +07:00 == 2026-12-19T17:00:00Z (Sunday)
        Instant afterMidnight = Instant.parse("2026-12-19T17:00:00Z");
        // 2026-12-21 00:00:00 +07:00 == 2026-12-20T17:00:00Z (Monday -> new week!)
        Instant mondayMidnight = Instant.parse("2026-12-20T17:00:00Z");

        assertEquals("daily:2026-12-19", clock.dailyCycleKey(beforeMidnight));
        assertEquals("daily:2026-12-20", clock.dailyCycleKey(afterMidnight));
        assertEquals("daily:2026-12-19", clock.previousDailyCycle("daily:2026-12-20"));

        // Saturday & Sunday stay in same weekly cycle, Monday advances
        assertEquals(clock.weeklyCycleKey(beforeMidnight), clock.weeklyCycleKey(afterMidnight));
        assertNotEquals(clock.weeklyCycleKey(afterMidnight), clock.weeklyCycleKey(mondayMidnight));
    }

    @Test
    void respectsCustomDailyResetHour() {
        CycleClock clock = new CycleClock(ZoneId.of("Asia/Ho_Chi_Minh"), 4, DayOfWeek.MONDAY);
        // 03:30 +07:00 on Dec 19 belongs to Dec 18 logical day
        Instant beforeReset = Instant.parse("2026-12-18T20:30:00Z");
        // 04:00 +07:00 on Dec 19 belongs to Dec 19 logical day
        Instant atReset = Instant.parse("2026-12-18T21:00:00Z");

        assertEquals("daily:2026-12-18", clock.dailyCycleKey(beforeReset));
        assertEquals("daily:2026-12-19", clock.dailyCycleKey(atReset));
        assertEquals(30 * 60, clock.timeUntilNextDailyReset(beforeReset).toSeconds());
    }
}
