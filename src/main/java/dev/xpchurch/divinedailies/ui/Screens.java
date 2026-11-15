package dev.xpchurch.divinedailies.ui;

import dev.xpchurch.divinedailies.Chat;
import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import dev.xpchurch.divinedailies.model.EscapeAction;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.model.Reminders;
import dev.xpchurch.divinedailies.model.Reminders.ReminderDef;
import dev.xpchurch.divinedailies.time.TimeText;
import dev.xpchurch.divinedailies.ui.form.Field;
import dev.xpchurch.divinedailies.ui.form.FormDialog;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Opens each screen in the best form the player can see (Ric, 2026-11-15: every label readable
 * without hovering). Java: a Dialog. Bedrock (Floodgate): a native form. Fallback, or config
 * {@code ui.java-screens: chest}: the chest menus.
 *
 * <p>On every platform only the values the player changed are applied, so a staff edit made
 * while a screen was open isn't undone.
 */
public final class Screens {
    private Screens() {}

    public static void checklist(DivineDailiesPlugin plugin, Player player) {
        Checklist.open(plugin, player);
    }

    private enum Platform { JAVA_DIALOG, BEDROCK_FORM, CHEST }

    private static Platform platform(DivineDailiesPlugin plugin, Player player) {
        if (plugin.bedrock().isBedrock(player)) return Platform.BEDROCK_FORM;
        return plugin.config().javaDialogs() ? Platform.JAVA_DIALOG : Platform.CHEST;
    }

    // Settings ------------------------------------------------------------------------------

    public static void settings(DivineDailiesPlugin plugin, Player player) {
        PlayerData data = plugin.data().get(player);
        if (data == null) return;
        plugin.checklist().ensurePeriods(player, data);
        Platform platform = platform(plugin, player);
        if (platform == Platform.CHEST) {
            new SettingsMenu(plugin, player).open();
            return;
        }
        PlayerData.Settings s = data.settings;
        List<Field> fields = settingsFields(data, plugin.config().timeLabel());
        Snapshot before = new Snapshot(s.openOnLogin, s.announceDaily, s.announceWeekly,
                s.dailyResetMinutes, s.weeklyResetDay, s.weeklyResetMinutes);

        if (platform == Platform.BEDROCK_FORM) {
            plugin.bedrock().showForm(player, "DIVINE DAILIES SETTINGS",
                    "Announcements: once per list per reset.\nPress Submit to save. Closing with X doesn't save.",
                    fields, values -> {
                        applySettings(plugin, player, values, before);
                        checklist(plugin, player);
                    });
            return;
        }
        Component body = muted("Times like 4:00 am or 16:00. Announcements: once per list per reset.\n"
                + "Closing this window keeps your changes.");
        FormDialog.open(plugin, player, "DIVINE DAILIES SETTINGS", body, fields,
                (p, values) -> applySettings(plugin, p, values, before),
                List.of(new FormDialog.Button("SAVE", null),
                        new FormDialog.Button("REMINDERS", p -> reminders(plugin, p)),
                        new FormDialog.Button("BACK", p -> checklist(plugin, p))));
    }

    static List<Field> settingsFields(PlayerData data, String timeLabel) {
        PlayerData.Settings s = data.settings;
        String zone = timeLabel.isBlank() ? "" : " (" + timeLabel + ")";
        return List.of(
                new Field.Toggle("openOnLogin", text("Open automatically on join"), s.openOnLogin),
                new Field.Toggle("announceDaily", text("Announce completed dailies"), s.announceDaily),
                new Field.Toggle("announceWeekly", text("Announce completed weeklies"), s.announceWeekly),
                new Field.Text("dailyTime", text("Daily reset time" + zone), timeText(s.dailyResetMinutes), "4:00 am"),
                new Field.Choice("weeklyDay", text("Weekly reset day"), TimeText.WEEKDAYS, s.weeklyResetDay - 1),
                new Field.Text("weeklyTime", text("Weekly reset time" + zone), timeText(s.weeklyResetMinutes), "11:59 pm"));
    }

    private record Snapshot(boolean openOnLogin, boolean announceDaily, boolean announceWeekly,
                            int dailyMinutes, int weeklyDay, int weeklyMinutes) {}

    private static void applySettings(DivineDailiesPlugin plugin, Player player, Field.Values values, Snapshot before) {
        PlayerData data = plugin.data().get(player);
        if (data == null) return;
        PlayerData.Settings s = data.settings;
        boolean changed = false;
        changed |= setIfChanged(values.toggle("openOnLogin"), before.openOnLogin(), v -> s.openOnLogin = v);
        changed |= setIfChanged(values.toggle("announceDaily"), before.announceDaily(), v -> s.announceDaily = v);
        changed |= setIfChanged(values.toggle("announceWeekly"), before.announceWeekly(), v -> s.announceWeekly = v);
        if (changed) plugin.data().markDirty(player.getUniqueId());

        boolean resetChanged = false;
        Integer daily = parseChangedTime(player, values.text("dailyTime"), before.dailyMinutes(), "daily");
        if (daily != null) {
            plugin.checklist().setReset(player, data, Group.DAILY, daily, null);
            resetChanged = true;
        }
        Integer dayIndex = values.choice("weeklyDay");
        int day = dayIndex == null ? before.weeklyDay() : dayIndex + 1;
        Integer weeklyTime = parseChangedTime(player, values.text("weeklyTime"), before.weeklyMinutes(), "weekly");
        if (day != before.weeklyDay() || weeklyTime != null) {
            int minutes = weeklyTime != null ? weeklyTime : data.settings.weeklyResetMinutes;
            plugin.checklist().setReset(player, data, Group.WEEKLY, minutes, day);
            resetChanged = true;
        }
        if (resetChanged) Chat.send(player, plugin.checklist().scheduleLine(data));
    }

    private interface BoolSetter { void set(boolean value); }

    private static boolean setIfChanged(Boolean now, boolean before, BoolSetter setter) {
        if (now == null || now == before) return false;
        setter.set(now);
        return true;
    }

    /** The new reset time, or null if unchanged or unreadable (then the player is told). */
    private static Integer parseChangedTime(Player player, String text, int before, String which) {
        if (text == null) return null;
        String cleaned = text.toLowerCase(Locale.ROOT).strip();
        if (cleaned.equals(timeText(before))) return null;
        int minutes = TimeText.parseTime(cleaned);
        if (minutes < 0) {
            Chat.send(player, "Couldn't read \"" + text.strip() + "\" as a time, so the " + which
                    + " reset didn't change. Try 4:00 am or 16:00.");
            return null;
        }
        return minutes == before ? null : minutes;
    }

    /** "4:00 am": the form the text box shows and accepts. */
    private static String timeText(int minutes) {
        return TimeText.formatTime(minutes).toLowerCase(Locale.ROOT);
    }

    // Reminders -----------------------------------------------------------------------------

    public static void reminders(DivineDailiesPlugin plugin, Player player) {
        PlayerData data = plugin.data().get(player);
        if (data == null) return;
        Platform platform = platform(plugin, player);
        if (platform == Platform.CHEST) {
            new RemindersMenu(plugin, player).open();
            return;
        }
        List<Field> fields = reminderFields(data, platform == Platform.BEDROCK_FORM);

        String note = "Reminders wait until you're not fighting or AFK.";
        ReminderSnapshot before = snapshot(data);
        if (platform == Platform.BEDROCK_FORM) {
            // A Bedrock form has only one button (Submit), so TEST REMINDER is a toggle here.
            List<Field> bedrockFields = new ArrayList<>(fields);
            bedrockFields.add(new Field.Toggle("test", text("Show a test reminder after saving"), false));
            plugin.bedrock().showForm(player, "DIVINE DAILIES REMINDERS",
                    note + "\nPress Submit to save. Closing with X doesn't save.", bedrockFields, values -> {
                        applyReminders(plugin, player, values, before);
                        PlayerData current = plugin.data().get(player);
                        if (Boolean.TRUE.equals(values.toggle("test")) && current != null) {
                            plugin.reminders().showTest(player, current);
                        } else {
                            checklist(plugin, player);
                        }
                    });
            return;
        }
        FormDialog.open(plugin, player, "DIVINE DAILIES REMINDERS",
                muted(note + "\nClosing this window keeps your changes."), fields,
                (p, values) -> applyReminders(plugin, p, values, before),
                List.of(new FormDialog.Button("SAVE", null),
                        new FormDialog.Button("TEST REMINDER", p -> {
                            PlayerData current = plugin.data().get(p);
                            if (current != null) plugin.reminders().showTest(p, current);
                        }),
                        new FormDialog.Button("BACK", p -> settings(plugin, p))));
    }

    static List<Field> reminderFields(PlayerData data, boolean bedrock) {
        List<String> intervals = Reminders.INTERVALS.stream().map(Reminders::intervalText).toList();
        List<String> escapeLabels = new ArrayList<>();
        for (EscapeAction action : EscapeAction.values()) escapeLabels.add(action.label);

        List<Field> fields = new ArrayList<>();
        for (ReminderDef def : Reminders.ALL) {
            PlayerData.ReminderState r = data.reminder(def.key());
            String k = reminderPrefix(def);
            fields.add(new Field.Toggle(k + "enabled", heading(def.name() + " reminder"), r.enabled));
            fields.add(new Field.Choice(k + "minutes", text("Remind me every"), intervals, Reminders.INTERVALS.indexOf(r.minutes)));
            fields.add(new Field.Toggle(k + "repeating", text("Keep reminding after it's checked off"), r.repeating));
            fields.add(new Field.Toggle(k + "checkOnDone", text("DONE FOR TODAY also checks it off"), r.checkOnDone));
        }
        // The pastor's wording on Java; Bedrock closes with the X button, not Esc (Ric, Q6).
        String closeWording = bedrock ? "When pressing X the popup will:" : "When hitting ESC the popup will:";
        fields.add(new Field.Choice("escape", text(closeWording), escapeLabels, data.settings.reminderEscape.ordinal()));
        fields.add(new Field.Toggle("sound", text("Play a sound with the pop-up"), data.settings.reminderSound));
        return fields;
    }

    private static String reminderPrefix(ReminderDef def) {
        return def.key() + "_"; // input names allow only letters, digits and _
    }

    private record ReminderSnapshot(List<Boolean> enabled, List<Integer> minutes, List<Boolean> repeating,
                                    List<Boolean> checkOnDone, EscapeAction escape, boolean sound) {}

    private static ReminderSnapshot snapshot(PlayerData data) {
        List<Boolean> enabled = new ArrayList<>();
        List<Integer> minutes = new ArrayList<>();
        List<Boolean> repeating = new ArrayList<>();
        List<Boolean> checkOnDone = new ArrayList<>();
        for (ReminderDef def : Reminders.ALL) {
            PlayerData.ReminderState r = data.reminder(def.key());
            enabled.add(r.enabled);
            minutes.add(r.minutes);
            repeating.add(r.repeating);
            checkOnDone.add(r.checkOnDone);
        }
        return new ReminderSnapshot(enabled, minutes, repeating, checkOnDone,
                data.settings.reminderEscape, data.settings.reminderSound);
    }

    private static void applyReminders(DivineDailiesPlugin plugin, Player player, Field.Values values, ReminderSnapshot before) {
        PlayerData data = plugin.data().get(player);
        if (data == null) return;
        boolean changed = false;
        for (int i = 0; i < Reminders.ALL.size(); i++) {
            ReminderDef def = Reminders.ALL.get(i);
            PlayerData.ReminderState r = data.reminder(def.key());
            String k = reminderPrefix(def);
            boolean restartTimer = false;
            Boolean enabled = values.toggle(k + "enabled");
            if (enabled != null && enabled != before.enabled().get(i)) {
                r.enabled = enabled;
                restartTimer = true;
            }
            Integer index = values.choice(k + "minutes");
            if (index != null) {
                int minutes = Reminders.INTERVALS.get(index);
                if (minutes != before.minutes().get(i)) {
                    r.minutes = minutes;
                    restartTimer = true;
                }
            }
            changed |= setIfChanged(values.toggle(k + "repeating"), before.repeating().get(i), v -> r.repeating = v);
            changed |= setIfChanged(values.toggle(k + "checkOnDone"), before.checkOnDone().get(i), v -> r.checkOnDone = v);
            if (restartTimer) {
                plugin.reminders().restart(player, data, def.key());
                changed = true;
            }
        }
        Integer escape = values.choice("escape");
        if (escape != null && EscapeAction.values()[escape] != before.escape()) {
            data.settings.reminderEscape = EscapeAction.values()[escape];
            changed = true;
        }
        changed |= setIfChanged(values.toggle("sound"), before.sound(), v -> data.settings.reminderSound = v);
        if (changed) plugin.data().markDirty(player.getUniqueId());
    }

    // Text helpers --------------------------------------------------------------------------

    private static Component text(String text) {
        return Component.text(text, NamedTextColor.WHITE);
    }

    private static Component heading(String text) {
        return Component.text(text, NamedTextColor.GREEN, TextDecoration.BOLD);
    }

    private static Component muted(String text) {
        return Component.text(text, NamedTextColor.GRAY);
    }
}
