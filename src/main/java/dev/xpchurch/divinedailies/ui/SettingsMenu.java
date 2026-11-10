package dev.xpchurch.divinedailies.ui;

import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.time.TimeText;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.function.Consumer;

/** Settings (spec §6.3): the addon's GENERAL tab without window position and size. */
public final class SettingsMenu extends Menu {
    public SettingsMenu(DivineDailiesPlugin plugin, Player player) {
        super(plugin, player, 6, Component.text("DIVINE DAILIES SETTINGS", NamedTextColor.DARK_GREEN));
    }

    @Override
    protected void draw(PlayerData data) {
        PlayerData.Settings s = data.settings;
        set(4, Items.label(Material.COMPARATOR, "DIVINE DAILIES SETTINGS"));

        set(10, Items.toggle(s.openOnLogin, "Open automatically on join"), () -> edit(d -> d.settings.openOnLogin = !d.settings.openOnLogin));
        set(13, Items.toggle(s.announceDaily, "Announce completed dailies"), () -> edit(d -> d.settings.announceDaily = !d.settings.announceDaily));
        set(16, Items.toggle(s.announceWeekly, "Announce completed weeklies"), () -> edit(d -> d.settings.announceWeekly = !d.settings.announceWeekly));

        String daily = plugin.config().withLabel(TimeText.formatTime(s.dailyResetMinutes));
        set(20, Items.button(Material.RED_DYE, "-15m"), () -> reset(Group.DAILY, TimeText.stepMinutes(data().settings.dailyResetMinutes, -1), null));
        set(22, Items.label(Material.CLOCK, "Daily reset: " + daily));
        set(24, Items.button(Material.LIME_DYE, "+15m"), () -> reset(Group.DAILY, TimeText.stepMinutes(data().settings.dailyResetMinutes, 1), null));

        String weeklyTime = plugin.config().withLabel(TimeText.formatTime(s.weeklyResetMinutes));
        set(28, Items.button(Material.ARROW, "< day"), () -> reset(Group.WEEKLY, data().settings.weeklyResetMinutes, TimeText.stepWeekday(data().settings.weeklyResetDay, -1)));
        set(29, Items.label(Material.PAPER, "Weekly reset: " + TimeText.weekdayName(s.weeklyResetDay)));
        set(30, Items.button(Material.ARROW, "day >"), () -> reset(Group.WEEKLY, data().settings.weeklyResetMinutes, TimeText.stepWeekday(data().settings.weeklyResetDay, 1)));
        set(32, Items.button(Material.RED_DYE, "-15m"), () -> reset(Group.WEEKLY, TimeText.stepMinutes(data().settings.weeklyResetMinutes, -1), null));
        set(33, Items.label(Material.CLOCK, "at " + weeklyTime));
        set(34, Items.button(Material.LIME_DYE, "+15m"), () -> reset(Group.WEEKLY, TimeText.stepMinutes(data().settings.weeklyResetMinutes, 1), null));

        set(40, Items.label(Material.OAK_SIGN, "Exact minutes: /dailies reset-time",
                "Announcements: once per list per reset.", "Settings save automatically."));

        set(45, Items.button(Material.ARROW, "BACK"), () -> new ChecklistMenu(plugin, player).open());
        set(49, Items.button(Material.CLOCK, "REMINDERS"), () -> new RemindersMenu(plugin, player).open());
        set(53, Items.button(Material.BARRIER, "DONE"), this::close);
    }

    private void edit(Consumer<PlayerData> change) {
        PlayerData data = data();
        if (data == null) return;
        change.accept(data);
        plugin.data().markDirty(player.getUniqueId());
        render();
    }

    private void reset(Group group, int minutes, Integer weekday) {
        PlayerData data = data();
        if (data != null) plugin.checklist().setReset(player, data, group, minutes, weekday); // re-renders
    }
}
