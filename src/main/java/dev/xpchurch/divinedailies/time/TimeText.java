package dev.xpchurch.divinedailies.time;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parsing and formatting of reset times and weekdays, ported from Core.lua and Settings.lua. */
public final class TimeText {
    private TimeText() {}

    /** Indexed like the addon: WEEKDAYS.get(day - 1), Sunday = 1 ... Saturday = 7. */
    public static final List<String> WEEKDAYS =
            List.of("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday");

    // The addon's Lua patterns, in order. Lua's %s matches any whitespace; %d one digit.
    private static final Pattern HOUR_MINUTE_SUFFIX = Pattern.compile("^(\\d\\d?):(\\d\\d)\\s*([ap]m)$");
    private static final Pattern HOUR_SUFFIX = Pattern.compile("^(\\d\\d?)\\s*([ap]m)$");
    private static final Pattern HOUR_MINUTE = Pattern.compile("^(\\d\\d?):(\\d\\d)$");

    /** 0 -> "12:00 AM", 1439 -> "11:59 PM". */
    public static String formatTime(int minutes) {
        int hour = minutes / 60;
        int minute = minutes % 60;
        int hour12 = hour % 12;
        if (hour12 == 0) hour12 = 12;
        return String.format(Locale.ROOT, "%d:%02d %s", hour12, minute, hour < 12 ? "AM" : "PM");
    }

    /**
     * Accepts "4:00 am", "4am", "16:00" or "23:59" (callers lowercase first, as the addon did).
     * Returns minutes after midnight, or -1 if the text isn't a time.
     */
    public static int parseTime(String text) {
        String hour;
        String minute;
        String suffix = null;
        Matcher m = HOUR_MINUTE_SUFFIX.matcher(text);
        if (m.matches()) {
            hour = m.group(1);
            minute = m.group(2);
            suffix = m.group(3);
        } else if ((m = HOUR_SUFFIX.matcher(text)).matches()) {
            hour = m.group(1);
            minute = "0";
            suffix = m.group(2);
        } else if ((m = HOUR_MINUTE.matcher(text)).matches()) {
            hour = m.group(1);
            minute = m.group(2);
        } else {
            return -1;
        }
        int h = Integer.parseInt(hour);
        int min = Integer.parseInt(minute);
        if (min > 59) return -1;
        if (suffix != null) {
            if (h < 1 || h > 12) return -1;
            h = h % 12 + (suffix.equals("pm") ? 12 : 0);
        } else if (h > 23) {
            return -1;
        }
        return h * 60 + min;
    }

    /** A full day name or a prefix of at least three letters (lowercase). 1..7, or -1. */
    public static int parseWeekday(String text) {
        if (text.length() < 3) return -1;
        for (int i = 0; i < WEEKDAYS.size(); i++) {
            if (WEEKDAYS.get(i).toLowerCase(Locale.ROOT).startsWith(text)) return i + 1;
        }
        return -1;
    }

    public static String weekdayName(int day) {
        return WEEKDAYS.get(day - 1);
    }

    /**
     * Moves a reset time to the next or previous quarter hour, wrapping around midnight. An
     * off-grid time such as 23:59 snaps to the neighboring quarter hour (00:00 or 23:45).
     */
    public static int stepMinutes(int minutes, int direction) {
        int step = 15;
        int stepped = direction > 0
                ? (Math.floorDiv(minutes, step) + 1) * step
                : (-Math.floorDiv(-minutes, step) - 1) * step; // ceil(minutes / step) - 1
        return Math.floorMod(stepped, PeriodClock.MINUTES_PER_DAY);
    }

    /** Next/previous weekday, wrapping (addon: (day - 2) % 7 + 1 and day % 7 + 1). */
    public static int stepWeekday(int day, int direction) {
        return Math.floorMod(day - 1 + direction, 7) + 1;
    }
}
