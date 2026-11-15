package dev.xpchurch.divinedailies.ui;

import dev.xpchurch.divinedailies.Chat;
import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.Habits;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.ui.form.Field;
import dev.xpchurch.divinedailies.ui.form.FormDialog;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * The Java checklist as a Dialog: every habit and its description visible at once, as
 * checkboxes (Ric, 2026-11-15; the chest made people hover to read).
 *
 * <p>Only the boxes the player changed are applied, compared with what the dialog showed when it
 * opened, so a staff edit made meanwhile isn't undone. If a reset passed while it was open, the
 * clicks belonged to a list that no longer exists, so that list's changes are dropped.
 */
final class ChecklistDialog {
    private ChecklistDialog() {}

    private record Shown(Group group, String habitId, String key, boolean wasChecked) {}

    /**
     * One tab at a time (Ric, 2026-11-15: both lists together were too tall). Opens on dailies;
     * the other list is one button away, and switching keeps the changes, like SAVE.
     */
    static void open(DivineDailiesPlugin plugin, Player player, PlayerData data, Group tab) {
        String dayKey = data.dayKey;
        String weekKey = data.weekKey;
        List<Field> fields = fields(data, tab);
        List<Shown> shown = new ArrayList<>();
        for (Field field : fields) {
            String[] parts = field.key().split("_", 2);
            Field.Toggle toggle = (Field.Toggle) field;
            shown.add(new Shown(Group.fromKey(parts[0]), parts[1], field.key(), toggle.initial()));
        }
        Component body = Component.text()
                .append(Component.text("CHANGE YOUR HABITS, CHANGE YOUR LIFE.", NamedTextColor.GRAY)).appendNewline()
                .appendNewline()
                .append(Component.text(tab == Group.DAILY ? "DAILIES" : "WEEKLIES", NamedTextColor.GREEN, TextDecoration.BOLD))
                .appendNewline()
                .append(Component.text("Dailies " + data.countChecked(Group.DAILY) + "/" + Habits.DAILY.size()
                        + "  ·  Weeklies " + data.countChecked(Group.WEEKLY) + "/" + Habits.WEEKLY.size(), NamedTextColor.WHITE))
                .appendNewline()
                .append(Component.text("Closing this window keeps your changes.", NamedTextColor.DARK_GRAY))
                .build();
        Group other = tab == Group.DAILY ? Group.WEEKLY : Group.DAILY;
        String switchLabel = tab == Group.DAILY ? "WEEKLIES ›" : "‹ DAILIES";
        FormDialog.open(plugin, player, "DIVINE DAILIES", body, fields,
                (p, values) -> apply(plugin, p, values, dayKey, weekKey, shown),
                List.of(new FormDialog.Button("SAVE", null),
                        new FormDialog.Button(switchLabel, p -> Checklist.open(plugin, p, other)),
                        new FormDialog.Button("VERSE OF THE DAY", p -> plugin.verses().open(p, 0)),
                        new FormDialog.Button("SETTINGS", p -> Screens.settings(plugin, p)),
                        new FormDialog.Button("REMINDERS", p -> Screens.reminders(plugin, p))));
    }

    /** One checkbox per habit in the tab, keyed "daily_prayer", "weekly_service", ... */
    static List<Field> fields(PlayerData data, Group tab) {
        List<Field> fields = new ArrayList<>();
        for (Habits.Habit habit : Habits.of(tab)) {
            fields.add(new Field.Toggle(tab.key + "_" + habit.id(), label(habit), data.isChecked(tab, habit.id())));
        }
        return fields;
    }

    /** "WORSHIP & PRAYER  Thank God and talk with Him", the description greyed. */
    private static Component label(Habits.Habit habit) {
        return Component.text()
                .append(Component.text(habit.title(), NamedTextColor.WHITE, TextDecoration.BOLD))
                .append(Component.text("  " + habit.description(), NamedTextColor.GRAY))
                .build();
    }

    private static void apply(DivineDailiesPlugin plugin, Player player, Field.Values values,
                              String dayKey, String weekKey, List<Shown> shown) {
        PlayerData data = plugin.data().get(player);
        if (data == null) return;
        plugin.checklist().ensurePeriods(player, data);
        boolean dayChanged = !dayKey.equals(data.dayKey);
        boolean weekChanged = !weekKey.equals(data.weekKey);
        if (dayChanged || weekChanged) {
            Chat.send(player, "Your list reset while the window was open, so those changes weren't saved. "
                    + "Type /dailies for the new list.");
        }
        for (Shown s : shown) {
            if (s.group() == Group.DAILY ? dayChanged : weekChanged) continue;
            Boolean now = values.toggle(s.key());
            if (now == null || now == s.wasChecked()) continue; // untouched: leave whatever is there now
            plugin.checklist().setHabit(player, data, s.group(), s.habitId(), now); // may announce
        }
    }
}
