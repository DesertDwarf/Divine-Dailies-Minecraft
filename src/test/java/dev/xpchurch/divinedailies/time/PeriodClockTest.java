package dev.xpchurch.divinedailies.time;

import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.PlayerData;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.*;

class PeriodClockTest {
    private static final ZoneId PACIFIC = ZoneId.of("America/Los_Angeles");

    private static LocalDateTime at(String text) {
        return LocalDateTime.parse(text);
    }

    @Test
    void weekdayIndexIsSundayOne() {
        assertEquals(1, PeriodClock.weekdayIndex(DayOfWeek.SUNDAY));
        assertEquals(2, PeriodClock.weekdayIndex(DayOfWeek.MONDAY));
        assertEquals(7, PeriodClock.weekdayIndex(DayOfWeek.SATURDAY));
    }

    @Test
    void beforeTheDailyResetTheOpenDayIsYesterday() {
        assertEquals(LocalDate.parse("2026-11-09"), PeriodClock.currentDayKey(at("2026-11-09T00:00"), 0));
        assertEquals(LocalDate.parse("2026-11-08"), PeriodClock.currentDayKey(at("2026-11-09T03:59"), 240));
        assertEquals(LocalDate.parse("2026-11-09"), PeriodClock.currentDayKey(at("2026-11-09T04:00"), 240));
    }

    /** Every reset day x every weekday x around the reset minute, against a brute-force walk. */
    @Test
    void weekKeyMatchesBruteForceForEveryResetDayAndWeekday() {
        LocalDate monday = LocalDate.parse("2026-11-09");
        int[] resetMinutes = {0, 240, 1439};
        for (int resetDay = 1; resetDay <= 7; resetDay++) {
            for (int offset = 0; offset < 7; offset++) {
                LocalDate date = monday.plusDays(offset);
                for (int reset : resetMinutes) {
                    for (int minute : new int[] {0, reset - 1, reset, 1439}) {
                        if (minute < 0) continue;
                        LocalDateTime now = date.atStartOfDay().plusMinutes(minute);
                        assertEquals(bruteForceWeekKey(now, resetDay, reset),
                                PeriodClock.currentWeekKey(now, resetDay, reset),
                                "resetDay=" + resetDay + " reset=" + reset + " now=" + now);
                    }
                }
            }
        }
    }

    private static LocalDate bruteForceWeekKey(LocalDateTime now, int resetDay, int resetMinutes) {
        LocalDate day = now.toLocalDate();
        for (int back = 0; back <= 7; back++) {
            LocalDate candidate = day.minusDays(back);
            if (PeriodClock.weekdayIndex(candidate.getDayOfWeek()) != resetDay) continue;
            LocalDateTime resetAt = candidate.atStartOfDay().plusMinutes(resetMinutes);
            if (!now.isBefore(resetAt)) return candidate;
        }
        throw new AssertionError("no reset within 8 days");
    }

    @Test
    void defaultWeekStartsSaturdayAt2359() {
        // Saturday 2026-11-14 23:58 is still the week that began Saturday 2026-11-07.
        assertEquals(LocalDate.parse("2026-11-07"), PeriodClock.currentWeekKey(at("2026-11-14T23:58"), 7, 1439));
        assertEquals(LocalDate.parse("2026-11-14"), PeriodClock.currentWeekKey(at("2026-11-14T23:59"), 7, 1439));
    }

    @Test
    void isNewPeriodOnlyMovesForwardUnlessTheClockWasWrong() {
        LocalDate today = LocalDate.parse("2026-11-09");
        assertTrue(PeriodClock.isNewPeriod(null, today, 1));
        assertTrue(PeriodClock.isNewPeriod("garbage", today, 1));
        assertFalse(PeriodClock.isNewPeriod("2026-11-09", today, 1));
        assertTrue(PeriodClock.isNewPeriod("2026-11-08", today, 1));
        assertFalse(PeriodClock.isNewPeriod("2026-11-10", today, 1), "one day ahead: DST repeat, keep");
        assertTrue(PeriodClock.isNewPeriod("2026-11-11", today, 1), "two days ahead: clock was wrong");
        assertFalse(PeriodClock.isNewPeriod("2026-11-16", today, 7));
        assertTrue(PeriodClock.isNewPeriod("2026-11-17", today, 7));
    }

    @Test
    void ensurePeriodsClearsOnlyTheListThatRolledOver() {
        PlayerData data = new PlayerData();
        PeriodClock.ensurePeriods(data, at("2026-11-09T10:00"));
        data.checked(Group.DAILY).add("prayer");
        data.checked(Group.WEEKLY).add("service");

        assertFalse(PeriodClock.ensurePeriods(data, at("2026-11-09T23:59")));
        assertTrue(PeriodClock.ensurePeriods(data, at("2026-11-10T00:00")));
        assertTrue(data.checked(Group.DAILY).isEmpty());
        assertEquals("2026-11-10", data.dayKey);
        assertTrue(data.isChecked(Group.WEEKLY, "service"));
    }

    /** 2026-11-01: 1:00-1:59 AM happens twice in Pacific time. A 1:30 reset must fire once. */
    @Test
    void dstFallBackDoesNotClearTwice() {
        PlayerData data = new PlayerData();
        data.settings.dailyResetMinutes = 90;
        ZonedDateTime firstPass = ZonedDateTime.of(2026, 11, 1, 1, 40, 0, 0, PACIFIC).withEarlierOffsetAtOverlap();
        PeriodClock.ensurePeriods(data, firstPass.toLocalDateTime());
        assertEquals("2026-11-01", data.dayKey);
        data.checked(Group.DAILY).add("prayer");

        ZonedDateTime repeated = firstPass.plusMinutes(30); // 1:10 AM again, now PST
        assertEquals(1, repeated.getHour());
        PeriodClock.ensurePeriods(data, repeated.toLocalDateTime());
        assertEquals("2026-11-01", data.dayKey, "periods only move forward");
        assertTrue(data.isChecked(Group.DAILY, "prayer"));
    }

    /** 2026-03-08: 2:00-2:59 AM doesn't exist. A 2:30 reset still fires at 3:00. */
    @Test
    void dstSpringForwardResetInTheGapStillFires() {
        PlayerData data = new PlayerData();
        data.settings.dailyResetMinutes = 150;
        ZonedDateTime before = ZonedDateTime.of(2026, 3, 8, 1, 59, 0, 0, PACIFIC);
        PeriodClock.ensurePeriods(data, before.toLocalDateTime());
        assertEquals("2026-03-07", data.dayKey);
        ZonedDateTime after = before.plusMinutes(1); // jumps to 3:00 AM PDT
        assertEquals(3, after.getHour());
        assertTrue(PeriodClock.ensurePeriods(data, after.toLocalDateTime()));
        assertEquals("2026-03-08", data.dayKey);
    }

    @Test
    void setResetReDatesTheOpenPeriodAndCarriesAnnouncedOver() {
        PlayerData data = new PlayerData();
        LocalDateTime now = at("2026-11-09T10:00");
        PeriodClock.ensurePeriods(data, now);
        data.checked(Group.DAILY).add("prayer");
        data.announced.put(Group.DAILY, "2026-11-09");

        PeriodClock.setReset(data, Group.DAILY, 11 * 60, null, now); // open day moves back
        assertEquals("2026-11-08", data.dayKey);
        assertEquals("2026-11-08", data.announced.get(Group.DAILY), "no second announcement");
        assertTrue(data.isChecked(Group.DAILY, "prayer"), "re-dated, not cleared");
        assertFalse(PeriodClock.ensurePeriods(data, now));
    }

    @Test
    void setResetLeavesAnOlderAnnouncedMarkerAlone() {
        PlayerData data = new PlayerData();
        LocalDateTime now = at("2026-11-09T10:00");
        PeriodClock.ensurePeriods(data, now);
        data.announced.put(Group.WEEKLY, "2026-10-31");
        PeriodClock.setReset(data, Group.WEEKLY, 0, 2, now); // Monday midnight
        assertEquals("2026-11-09", data.weekKey);
        assertEquals(2, data.settings.weeklyResetDay);
        assertEquals("2026-10-31", data.announced.get(Group.WEEKLY));
    }

    @Test
    void resetListClearsButKeepsAnnounced() {
        PlayerData data = new PlayerData();
        LocalDateTime now = at("2026-11-09T10:00");
        PeriodClock.ensurePeriods(data, now);
        data.checked(Group.DAILY).add("prayer");
        data.announced.put(Group.DAILY, "2026-11-09");
        PeriodClock.resetList(data, Group.DAILY, now);
        assertTrue(data.checked(Group.DAILY).isEmpty());
        assertEquals("2026-11-09", data.announced.get(Group.DAILY));
    }
}
