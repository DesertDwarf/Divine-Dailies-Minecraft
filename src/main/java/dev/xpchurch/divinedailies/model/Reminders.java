package dev.xpchurch.divinedailies.model;

import java.util.List;

/** The two reminders, from the addon's Reminders.lua. Each key is also a daily habit id. */
public final class Reminders {
    private Reminders() {}

    public record ReminderDef(String key, String name, String message, int defaultMinutes,
                              boolean defaultRepeating) {}

    public static final List<ReminderDef> ALL = List.of(
            new ReminderDef("hydrate", "HYDRATE", "Time to hydrate!", 30, true),
            new ReminderDef("movement", "MOVE YOUR BODY", "Time to move your body!", 60, false));

    /** Minutes. 45 is intended even though the addon's README leaves it out (Emery). */
    public static final List<Integer> INTERVALS = List.of(10, 15, 20, 30, 45, 60, 90, 120);

    public static final long SNOOZE_MILLIS = 10 * 60 * 1000L;

    public static ReminderDef find(String key) {
        for (ReminderDef def : ALL) if (def.key().equals(key)) return def;
        return null;
    }

    /** The next or previous interval, staying put at either end (addon stepInterval). */
    public static int stepInterval(int minutes, int direction) {
        int index = INTERVALS.indexOf(minutes);
        if (index < 0) return minutes;
        int stepped = index + direction;
        return stepped < 0 || stepped >= INTERVALS.size() ? minutes : INTERVALS.get(stepped);
    }

    /** "30 minutes", "1 hour", "1 hour 30 minutes", "2 hours" (addon intervalText). */
    public static String intervalText(int minutes) {
        if (minutes < 60) return minutes + " minutes";
        int hours = minutes / 60;
        int rest = minutes % 60;
        String text = hours == 1 ? "1 hour" : hours + " hours";
        if (rest > 0) text += " " + rest + " minutes";
        return text;
    }
}
