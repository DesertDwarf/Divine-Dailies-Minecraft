package dev.xpchurch.divinedailies.ui;

import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.Habits;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.service.Session;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Opens the checklist in the best form each player can see, so every habit's description is
 * readable without hovering (Ric, 2026-11-15):
 * <ul>
 *   <li>Bedrock (Floodgate): a form with one button per habit, description on a second line.
 *       A tap toggles it at once and the form comes back, so closing never loses anything.</li>
 *   <li>Java: a Dialog with checkboxes ({@link ChecklistDialog}).</li>
 *   <li>Fallback, or config {@code ui.java-screens: chest}: the chest menu.</li>
 * </ul>
 */
public final class Checklist {
    private Checklist() {}

    /** Opens on the dailies tab, the list people check every day. */
    public static void open(DivineDailiesPlugin plugin, Player player) {
        open(plugin, player, Group.DAILY);
    }

    public static void open(DivineDailiesPlugin plugin, Player player, Group tab) {
        PlayerData data = plugin.data().get(player);
        if (data == null) return;
        plugin.checklist().ensurePeriods(player, data);
        if (plugin.bedrock().isBedrock(player)) {
            openForm(plugin, player, tab);
        } else if (plugin.config().javaDialogs()) {
            ChecklistDialog.open(plugin, player, data, tab);
        } else {
            new ChecklistMenu(plugin, player).open();
        }
    }

    private static void openForm(DivineDailiesPlugin plugin, Player player, Group tab) {
        PlayerData data = plugin.data().get(player);
        if (data == null) return;
        Session s = plugin.activity().session(player);
        List<String> buttons = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        String dayKey = data.dayKey;
        String weekKey = data.weekKey;
        for (Habits.Habit habit : Habits.of(tab)) {
            boolean checked = data.isChecked(tab, habit.id());
            buttons.add((checked ? "[X] " : "[  ] ") + habit.title() + "\n" + habit.description());
            actions.add(() -> {
                PlayerData current = plugin.data().get(player);
                if (current == null) return;
                plugin.checklist().ensurePeriods(player, current);
                String period = tab == Group.DAILY ? dayKey : weekKey;
                // A reset passed while the form was up: that tap was for a list that's gone.
                if (period.equals(current.periodKey(tab))) {
                    plugin.checklist().setHabit(player, current, tab, habit.id(), !current.isChecked(tab, habit.id()));
                }
                openForm(plugin, player, tab);
            });
        }
        Group other = tab == Group.DAILY ? Group.WEEKLY : Group.DAILY;
        buttons.add(tab == Group.DAILY ? "WEEKLIES >" : "< DAILIES");
        actions.add(() -> openForm(plugin, player, other));
        buttons.add("VERSE OF THE DAY");
        actions.add(() -> plugin.verses().open(player, 0));
        buttons.add("SETTINGS");
        actions.add(() -> Screens.settings(plugin, player));
        buttons.add("REMINDERS");
        actions.add(() -> Screens.reminders(plugin, player));
        buttons.add("CLOSE");
        actions.add(() -> {});

        String content = "CHANGE YOUR HABITS, CHANGE YOUR LIFE.\nTap a habit to check or uncheck it.\n\n"
                + "Dailies " + data.countChecked(Group.DAILY) + "/" + Habits.DAILY.size()
                + "   Weeklies " + data.countChecked(Group.WEEKLY) + "/" + Habits.WEEKLY.size();
        s.otherFormOpen = true;
        plugin.bedrock().showButtons(player, "DIVINE DAILIES", content, buttons,
                index -> {
                    s.otherFormOpen = false;
                    if (index >= 0 && index < actions.size()) actions.get(index).run();
                },
                () -> s.otherFormOpen = false);
    }
}
