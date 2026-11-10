package dev.xpchurch.divinedailies.model;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * One player's saved Divine Dailies record (the addon's DivineDailiesDB, per UUID). Mutated on
 * the server thread only; the store snapshots it there before writing on another thread.
 */
public final class PlayerData {
    public static final int SCHEMA = 1;

    public static final int DEFAULT_DAILY_RESET = 0; // midnight
    public static final int DEFAULT_WEEKLY_RESET_DAY = 7; // Saturday
    public static final int DEFAULT_WEEKLY_RESET = 23 * 60 + 59;

    public static final class Settings {
        public boolean openOnLogin = true;
        public boolean announceDaily = true;
        public boolean announceWeekly = true;
        public EscapeAction reminderEscape = EscapeAction.CLOSE;
        /** New on Minecraft (the addon's pop-up is silent). */
        public boolean reminderSound = true;
        public int dailyResetMinutes = DEFAULT_DAILY_RESET;
        /** 1 = Sunday ... 7 = Saturday, as in the addon. */
        public int weeklyResetDay = DEFAULT_WEEKLY_RESET_DAY;
        public int weeklyResetMinutes = DEFAULT_WEEKLY_RESET;

        public boolean announces(Group group) {
            return group == Group.DAILY ? announceDaily : announceWeekly;
        }
    }

    /** The saved part of a reminder. When it's next due is runtime state (a join restarts it). */
    public static final class ReminderState {
        public boolean enabled = false;
        public int minutes;
        public boolean repeating;
        public boolean checkOnDone = true;
        /** The day key on which DONE FOR TODAY was used, or null. */
        public String doneDay;

        public ReminderState(Reminders.ReminderDef def) {
            minutes = def.defaultMinutes();
            repeating = def.defaultRepeating();
        }
    }

    public final Settings settings = new Settings();
    public String dayKey;
    public String weekKey;
    public final Map<Group, Set<String>> checked = new EnumMap<>(Group.class);
    /** The period key each list last announced in, or null. */
    public final Map<Group, String> announced = new EnumMap<>(Group.class);
    public final Map<String, ReminderState> reminders = new LinkedHashMap<>();

    public PlayerData() {
        for (Group group : Group.values()) checked.put(group, new LinkedHashSet<>());
        for (Reminders.ReminderDef def : Reminders.ALL) reminders.put(def.key(), new ReminderState(def));
    }

    public Set<String> checked(Group group) {
        return checked.get(group);
    }

    public boolean isChecked(Group group, String id) {
        return checked.get(group).contains(id);
    }

    public int countChecked(Group group) {
        int count = 0;
        for (Habits.Habit habit : Habits.of(group)) if (isChecked(group, habit.id())) count++;
        return count;
    }

    public String periodKey(Group group) {
        return group == Group.DAILY ? dayKey : weekKey;
    }

    public ReminderState reminder(String key) {
        return reminders.get(key);
    }
}
