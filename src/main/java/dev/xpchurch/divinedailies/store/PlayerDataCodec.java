package dev.xpchurch.divinedailies.store;

import dev.xpchurch.divinedailies.model.EscapeAction;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.Habits;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.model.Reminders;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * PlayerData to and from YAML. Reading repairs anything missing or invalid to its default, the
 * way the addon's ensureDatabase does, so a hand-edited or old file can't break the plugin.
 */
public final class PlayerDataCodec {
    private PlayerDataCodec() {}

    public static String write(PlayerData data) {
        YamlConfiguration y = new YamlConfiguration();
        y.set("schema", PlayerData.SCHEMA);
        PlayerData.Settings s = data.settings;
        y.set("settings.openOnLogin", s.openOnLogin);
        y.set("settings.announceDaily", s.announceDaily);
        y.set("settings.announceWeekly", s.announceWeekly);
        y.set("settings.reminderEscape", s.reminderEscape.name());
        y.set("settings.reminderSound", s.reminderSound);
        y.set("settings.dailyResetMinutes", s.dailyResetMinutes);
        y.set("settings.weeklyResetDay", s.weeklyResetDay);
        y.set("settings.weeklyResetMinutes", s.weeklyResetMinutes);
        y.set("dayKey", data.dayKey);
        y.set("weekKey", data.weekKey);
        for (Group group : Group.values()) {
            // Only checked ids are stored; createSection keeps an empty list as {}.
            ConfigurationSection section = y.createSection(group.key);
            for (String id : data.checked(group)) section.set(id, true);
            y.set("announced." + group.key, data.announced.get(group));
        }
        for (Reminders.ReminderDef def : Reminders.ALL) {
            PlayerData.ReminderState r = data.reminder(def.key());
            String base = "reminders." + def.key() + ".";
            y.set(base + "enabled", r.enabled);
            y.set(base + "minutes", r.minutes);
            y.set(base + "repeating", r.repeating);
            y.set(base + "checkOnDone", r.checkOnDone);
            y.set(base + "doneDay", r.doneDay);
        }
        return y.saveToString();
    }

    /** @throws InvalidConfigurationException if the text isn't YAML at all. */
    public static PlayerData read(String text) throws InvalidConfigurationException {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(text);
        PlayerData data = new PlayerData();
        PlayerData.Settings s = data.settings;
        s.openOnLogin = bool(y, "settings.openOnLogin", s.openOnLogin);
        s.announceDaily = bool(y, "settings.announceDaily", s.announceDaily);
        s.announceWeekly = bool(y, "settings.announceWeekly", s.announceWeekly);
        s.reminderEscape = EscapeAction.parse(y.get("settings.reminderEscape"));
        s.reminderSound = bool(y, "settings.reminderSound", s.reminderSound);
        s.dailyResetMinutes = intIn(y, "settings.dailyResetMinutes", 0, 1439, PlayerData.DEFAULT_DAILY_RESET);
        s.weeklyResetDay = intIn(y, "settings.weeklyResetDay", 1, 7, PlayerData.DEFAULT_WEEKLY_RESET_DAY);
        s.weeklyResetMinutes = intIn(y, "settings.weeklyResetMinutes", 0, 1439, PlayerData.DEFAULT_WEEKLY_RESET);
        data.dayKey = string(y, "dayKey");
        data.weekKey = string(y, "weekKey"); // a bad key just starts a new period (isNewPeriod)
        for (Group group : Group.values()) {
            ConfigurationSection section = y.getConfigurationSection(group.key);
            if (section != null) {
                for (Habits.Habit habit : Habits.of(group)) {
                    if (section.getBoolean(habit.id(), false)) data.checked(group).add(habit.id());
                }
            }
            data.announced.put(group, string(y, "announced." + group.key));
        }
        for (Reminders.ReminderDef def : Reminders.ALL) {
            PlayerData.ReminderState r = data.reminder(def.key());
            String base = "reminders." + def.key() + ".";
            r.enabled = bool(y, base + "enabled", r.enabled);
            Object minutes = y.get(base + "minutes");
            if (minutes instanceof Integer m && Reminders.INTERVALS.contains(m)) r.minutes = m;
            r.repeating = bool(y, base + "repeating", r.repeating);
            r.checkOnDone = bool(y, base + "checkOnDone", r.checkOnDone);
            r.doneDay = string(y, base + "doneDay");
        }
        return data;
    }

    private static boolean bool(YamlConfiguration y, String path, boolean fallback) {
        return y.get(path) instanceof Boolean b ? b : fallback;
    }

    private static int intIn(YamlConfiguration y, String path, int low, int high, int fallback) {
        return y.get(path) instanceof Integer i && i >= low && i <= high ? i : fallback;
    }

    private static String string(YamlConfiguration y, String path) {
        return y.get(path) instanceof String text ? text : null;
    }
}
