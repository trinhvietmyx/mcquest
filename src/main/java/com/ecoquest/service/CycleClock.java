package com.ecoquest.service;

import com.ecoquest.config.EcoQuestConfig;
import com.ecoquest.model.QuestCycleType;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.time.temporal.WeekFields;
import java.util.Objects;

/**
 * Deterministic daily and weekly cycle clock anchored to configured timezone and reset boundaries.
 */
public final class CycleClock {
    private final ZoneId timezone;
    private final int dailyResetHour;
    private final DayOfWeek weeklyResetDay;
    private final WeekFields weekFields;

    public CycleClock(ZoneId timezone, int dailyResetHour, DayOfWeek weeklyResetDay) {
        this.timezone = Objects.requireNonNull(timezone, "timezone");
        if (dailyResetHour < 0 || dailyResetHour > 23) {
            throw new IllegalArgumentException("dailyResetHour must be 0..23");
        }
        this.dailyResetHour = dailyResetHour;
        this.weeklyResetDay = Objects.requireNonNull(weeklyResetDay, "weeklyResetDay");
        this.weekFields = WeekFields.of(weeklyResetDay, 4);
    }

    public static CycleClock fromConfig(EcoQuestConfig config) {
        return new CycleClock(config.timezone(), config.dailyResetHour(), config.weeklyResetDay());
    }

    public LocalDate logicalDate(Instant instant) {
        ZonedDateTime zdt = instant.atZone(timezone);
        return zdt.getHour() < dailyResetHour
                ? zdt.toLocalDate().minusDays(1)
                : zdt.toLocalDate();
    }

    public String dailyCycleKey(Instant instant) {
        return "daily:" + logicalDate(instant);
    }

    public String weeklyCycleKey(Instant instant) {
        LocalDate date = logicalDate(instant);
        LocalDate weekStart = date.with(TemporalAdjusters.previousOrSame(weeklyResetDay));
        int weekYear = weekStart.get(weekFields.weekBasedYear());
        int weekNum = weekStart.get(weekFields.weekOfWeekBasedYear());
        return String.format("weekly:%04d-W%02d", weekYear, weekNum);
    }

    public String cycleKey(QuestCycleType cycleType, Instant instant) {
        return cycleType == QuestCycleType.DAILY ? dailyCycleKey(instant) : weeklyCycleKey(instant);
    }

    public String previousDailyCycle(String dailyCycleKey) {
        if (dailyCycleKey == null || !dailyCycleKey.startsWith("daily:")) {
            throw new IllegalArgumentException("Invalid daily cycle key: " + dailyCycleKey);
        }
        LocalDate date = LocalDate.parse(dailyCycleKey.substring("daily:".length()));
        return "daily:" + date.minusDays(1);
    }

    public Duration timeUntilNextDailyReset(Instant instant) {
        LocalDate currentLogical = logicalDate(instant);
        Instant nextReset = currentLogical.plusDays(1)
                .atTime(dailyResetHour, 0)
                .atZone(timezone)
                .toInstant();
        return Duration.between(instant, nextReset);
    }

    public Duration timeUntilNextWeeklyReset(Instant instant) {
        LocalDate currentLogical = logicalDate(instant);
        LocalDate weekStart = currentLogical.with(TemporalAdjusters.previousOrSame(weeklyResetDay));
        Instant nextReset = weekStart.plusWeeks(1)
                .atTime(dailyResetHour, 0)
                .atZone(timezone)
                .toInstant();
        return Duration.between(instant, nextReset);
    }
}
