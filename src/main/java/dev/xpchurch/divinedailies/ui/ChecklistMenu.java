package dev.xpchurch.divinedailies.ui;

import dev.xpchurch.divinedailies.Chat;
import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.Habits;
import dev.xpchurch.divinedailies.model.PlayerData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** The checklist (spec §6.1): dailies on row 2, weeklies on row 4, buttons on row 6. */
public final class ChecklistMenu extends Menu {
    private static final int DAILY_ROW = 9;
    private static final int WEEKLY_ROW = 27;

    public ChecklistMenu(DivineDailiesPlugin plugin, Player player) {
        super(plugin, player, 6, Component.text("DIVINE DAILIES", NamedTextColor.DARK_GREEN));
    }

    @Override
    protected void draw(PlayerData data) {
        set(4, Items.label(Material.ENCHANTED_BOOK, "DIVINE DAILIES", "CHANGE YOUR HABITS, CHANGE YOUR LIFE."));
        drawGroup(data, Group.DAILY, DAILY_ROW, "DAILIES");
        drawGroup(data, Group.WEEKLY, WEEKLY_ROW, "WEEKLIES");

        set(46, Items.button(Material.BOOK, "VERSE OF THE DAY"), () -> plugin.verses().open(player, 0));
        set(48, Items.button(Material.COMPARATOR, "SETTINGS"), () -> new SettingsMenu(plugin, player).open());
        set(49, Items.button(Material.CLOCK, "REMINDERS"), () -> new RemindersMenu(plugin, player).open());
        set(50, Items.button(Material.COMPASS, "xpchurch.com", "XP CHURCH WEBSITE"), () -> {
            close();
            String url = plugin.config().churchUrl();
            Chat.send(player, Component.text("XP Church website: ", NamedTextColor.WHITE).append(Chat.link(url)));
        });
        set(52, Items.button(Material.BARRIER, "CLOSE"), this::close);
    }

    private void drawGroup(PlayerData data, Group group, int rowStart, String label) {
        int total = Habits.of(group).size();
        set(rowStart, Items.label(Material.PAPER, label + " " + data.countChecked(group) + "/" + total));
        int slot = rowStart + 1;
        for (Habits.Habit habit : Habits.of(group)) {
            boolean checked = data.isChecked(group, habit.id());
            set(slot++, habitItem(habit, checked), () -> {
                PlayerData current = data();
                if (current != null) {
                    plugin.checklist().setHabit(player, current, group, habit.id(), !current.isChecked(group, habit.id()));
                }
            });
        }
    }

    private ItemStack habitItem(Habits.Habit habit, boolean checked) {
        String mark = checked ? plugin.config().checkedMark() : plugin.config().uncheckedMark();
        return Items.icon(checked ? Material.LIME_DYE : Material.GRAY_DYE, mark + " " + habit.title(),
                checked ? Items.LIME : NamedTextColor.WHITE, habit.description());
    }
}
