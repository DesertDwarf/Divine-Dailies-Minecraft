package dev.xpchurch.divinedailies.ui;

import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import dev.xpchurch.divinedailies.model.EscapeAction;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.model.Reminders;
import dev.xpchurch.divinedailies.service.Session;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;

/**
 * The reminder pop-up for Java (and Bedrock without Floodgate), spec §6.5. One row per due
 * reminder: message, CLOSE, SNOOZE 10 MIN, DONE FOR TODAY. Closing it applies the player's
 * Esc choice, but only when the player closed it (Emery B1).
 */
public final class ReminderPromptMenu extends Menu {
    private boolean finished;

    public ReminderPromptMenu(DivineDailiesPlugin plugin, Player player) {
        super(plugin, player, 3, Component.text("DIVINE DAILIES REMINDER", NamedTextColor.DARK_GREEN));
    }

    @Override
    protected void draw(PlayerData data) {
        Session s = plugin.activity().session(player);
        int row = 0;
        for (String key : s.shown) {
            Reminders.ReminderDef def = Reminders.find(key);
            set(row + 1, Items.label(Material.POTION, def.message(), def.name()));
            set(row + 4, Items.button(Material.LIME_DYE, def.name() + ": CLOSE"),
                    () -> plugin.reminders().answerRow(player, key, EscapeAction.CLOSE));
            set(row + 5, Items.button(Material.CLOCK, def.name() + ": SNOOZE 10 MIN"),
                    () -> plugin.reminders().answerRow(player, key, EscapeAction.SNOOZE));
            set(row + 6, Items.button(Material.EMERALD, def.name() + ": DONE FOR TODAY"),
                    () -> plugin.reminders().answerRow(player, key, EscapeAction.DONE_FOR_TODAY));
            row += 9;
        }
        String wording = s.previewing ? "Test reminder: answers change nothing."
                : "Closing this window will: " + data.settings.reminderEscape.label;
        set(22, Items.label(Material.OAK_SIGN, wording));
    }

    /** Closes after the last answer. That close is ours, so it isn't an Esc. */
    public void closeQuietly(Player viewer) {
        finished = true;
        viewer.closeInventory(InventoryCloseEvent.Reason.PLUGIN);
    }

    @Override
    void closed(InventoryCloseEvent.Reason reason) {
        if (finished) return;
        finished = true;
        plugin.reminders().promptClosed(player, reason == InventoryCloseEvent.Reason.PLAYER);
    }
}
