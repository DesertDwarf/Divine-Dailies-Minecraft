package dev.xpchurch.divinedailies.ui;

import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.model.Reminders;
import dev.xpchurch.divinedailies.model.Reminders.ReminderDef;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.function.Consumer;

/** Reminders (spec §6.4): the addon's REMINDERS tab. One row per reminder. */
public final class RemindersMenu extends Menu {
    public RemindersMenu(DivineDailiesPlugin plugin, Player player) {
        super(plugin, player, 6, Component.text("DIVINE DAILIES REMINDERS", NamedTextColor.DARK_GREEN));
    }

    @Override
    protected void draw(PlayerData data) {
        set(4, Items.label(Material.CLOCK, "REMINDERS"));
        int row = 9;
        for (ReminderDef def : Reminders.ALL) {
            drawReminder(data, def, row);
            row += 9;
        }

        // The pastor's wording on Java; Bedrock closes with the X button, not Esc (Ric, Q6).
        String closeWording = plugin.bedrock().isBedrock(player)
                ? "When pressing X the popup will:" : "When hitting ESC the popup will:";
        set(29, Items.button(Material.ARROW, "<"), () -> edit(d -> d.settings.reminderEscape = d.settings.reminderEscape.step(-1)));
        set(31, Items.label(Material.OAK_DOOR, closeWording + " " + data.settings.reminderEscape.label));
        set(33, Items.button(Material.ARROW, ">"), () -> edit(d -> d.settings.reminderEscape = d.settings.reminderEscape.step(1)));
        set(35, Items.toggle(data.settings.reminderSound, "Play a sound with the pop-up"),
                () -> edit(d -> d.settings.reminderSound = !d.settings.reminderSound));

        set(40, Items.label(Material.OAK_SIGN, "Reminders wait until you're not fighting or AFK.",
                "They wait until you haven't taken or dealt damage for a few seconds."));

        set(45, Items.button(Material.ARROW, "BACK"), () -> new SettingsMenu(plugin, player).open());
        set(49, Items.button(Material.BELL, "TEST REMINDER", "Shows the pop-up without changing any timers."), () -> {
            PlayerData current = data();
            if (current != null) plugin.reminders().showTest(player, current);
        });
        set(53, Items.button(Material.BARRIER, "DONE"), this::close);
    }

    private void drawReminder(PlayerData data, ReminderDef def, int row) {
        PlayerData.ReminderState state = data.reminder(def.key());
        String key = def.key();
        set(row, Items.toggle(state.enabled, def.name()), () -> edit(d -> {
            d.reminder(key).enabled = !d.reminder(key).enabled;
            plugin.reminders().restart(player, d, key);
        }));
        String interval = "Remind me every " + Reminders.intervalText(state.minutes);
        if (!state.enabled) {
            // Dimmed while off, as in the addon; clicks do nothing until it's on.
            set(row + 2, Items.disabled(interval));
            set(row + 5, Items.disabled("Keep reminding after it's checked off"));
            set(row + 6, Items.disabled("DONE FOR TODAY also checks it off"));
            return;
        }
        set(row + 1, Items.button(Material.ARROW, "<"), () -> stepInterval(key, -1));
        set(row + 2, Items.label(Material.CLOCK, interval));
        set(row + 3, Items.button(Material.ARROW, ">"), () -> stepInterval(key, 1));
        set(row + 5, Items.toggle(state.repeating, "Keep reminding after it's checked off"),
                () -> edit(d -> d.reminder(key).repeating = !d.reminder(key).repeating));
        set(row + 6, Items.toggle(state.checkOnDone, "DONE FOR TODAY also checks it off"),
                () -> edit(d -> d.reminder(key).checkOnDone = !d.reminder(key).checkOnDone));
    }

    private void stepInterval(String key, int direction) {
        edit(d -> {
            PlayerData.ReminderState state = d.reminder(key);
            int stepped = Reminders.stepInterval(state.minutes, direction);
            if (stepped == state.minutes) return;
            state.minutes = stepped;
            plugin.reminders().restart(player, d, key);
        });
    }

    private void edit(Consumer<PlayerData> change) {
        PlayerData data = data();
        if (data == null) return;
        change.accept(data);
        plugin.data().markDirty(player.getUniqueId());
        render();
    }
}
