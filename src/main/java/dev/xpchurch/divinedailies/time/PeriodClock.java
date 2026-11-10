package dev.xpchurch.divinedailies.time;

import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.PlayerData;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/**
 * Reset periods, ported one-to-one from the addon's Core.lua. Pure: callers pass the current
 * wall-clock time in the plugin's timezone, so tests can pin any moment, DST days included.
 *
 * <p>A period key is the date the period began on ("2026-11-09"). Before today's reset time the
 * open day is still yesterday; the week began on the most recent reset day at its reset time.
 */
public final class PeriodClock {
    private PeriodClock() {}

    public static final int MINUTES_PER_DAY = 24 * 60;

    /** Sunday = 1 ... Saturday = 7, the addon's (and Lua's date("*t").wday) convention. */
    public static int weekdayIndex(DayOfWeek day) {
        return day.getValue() % 7 + 1;
    }

    public static int minuteOfDay(LocalDateTime now) {
        return now.getHour() * 60 + now.getMinute();
    }

    public static LocalDate currentDayKey(LocalDateTime now, int dailyResetMinutes) {
        return now.toLocalDate().minusDays(minuteOfDay(now) < dailyResetMinutes ? 1 : 0);
    }

    public static LocalDate currentWeekKey(LocalDateTime now, int weeklyResetDay, int weeklyResetMinutes) {
        // floorMod, not %: Java's % keeps the sign, Lua's doesn't (Emery C1).
        int daysBack = Math.floorMod(weekdayIndex(now.getDayOfWeek()) - weeklyResetDay, 7);
        if (daysBack == 0 && minuteOfDay(now) < weeklyResetMinutes) daysBack = 7;
        return now.toLocalDate().minusDays(daysBack);
    }

    public static LocalDate currentKey(PlayerData data, Group group, LocalDateTime now) {
        PlayerData.Settings s = data.settings;
        return group == Group.DAILY
                ? currentDayKey(now, s.dailyResetMinutes)
                : currentWeekKey(now, s.weeklyResetDay, s.weeklyResetMinutes);
    }

    /**
     * Whether the current period replaces the saved one. Periods only move forward: when the
     * clocks go back an hour repeats, and a reset inside it would otherwise reopen yesterday and
     * clear the checks twice. A saved period more than one period ahead means the clock was
     * wrong and has since been fixed, so start over. A missing or damaged key also starts over.
     */
    public static boolean isNewPeriod(String savedKey, LocalDate current, int periodDays) {
        LocalDate saved = parseKey(savedKey);
        if (saved == null) return true;
        long days = ChronoUnit.DAYS.between(saved, current);
        return days > 0 || days < -periodDays;
    }

    public static LocalDate parseKey(String key) {
        if (key == null) return null;
        try {
            return LocalDate.parse(key);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /**
     * Starts a new day or week if a reset has passed (addon ensureDatabase). Returns true if
     * anything changed, so open menus can refresh.
     */
    public static boolean ensurePeriods(PlayerData data, LocalDateTime now) {
        boolean changed = false;
        LocalDate today = currentKey(data, Group.DAILY, now);
        if (isNewPeriod(data.dayKey, today, 1)) {
            data.checked(Group.DAILY).clear();
            data.dayKey = today.toString();
            changed = true;
        }
        LocalDate week = currentKey(data, Group.WEEKLY, now);
        if (isNewPeriod(data.weekKey, week, 7)) {
            data.checked(Group.WEEKLY).clear();
            data.weekKey = week.toString();
            changed = true;
        }
        return changed;
    }

    /**
     * Changes a reset time. The open period is re-dated instead of cleared, so nobody loses
     * today's checks, and a list that already announced can't announce again (the marker moves
     * with it). {@code weekday} is ignored for the daily list; null keeps the weekly day.
     */
    public static void setReset(PlayerData data, Group group, int minutes, Integer weekday, LocalDateTime now) {
        if (group == Group.DAILY) {
            data.settings.dailyResetMinutes = minutes;
        } else {
            data.settings.weeklyResetMinutes = minutes;
            if (weekday != null) data.settings.weeklyResetDay = weekday;
        }
        String newKey = currentKey(data, group, now).toString();
        String oldKey = data.periodKey(group);
        if (oldKey != null && oldKey.equals(data.announced.get(group))) data.announced.put(group, newKey);
        if (group == Group.DAILY) data.dayKey = newKey;
        else data.weekKey = newKey;
    }

    /** /dailies reset daily|weekly: clear the list and re-date it. Doesn't touch announced. */
    public static void resetList(PlayerData data, Group group, LocalDateTime now) {
        data.checked(group).clear();
        String key = currentKey(data, group, now).toString();
        if (group == Group.DAILY) data.dayKey = key;
        else data.weekKey = key;
    }
}
