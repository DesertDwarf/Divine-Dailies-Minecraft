package dev.xpchurch.divinedailies.service;

import dev.xpchurch.divinedailies.Chat;
import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import dev.xpchurch.divinedailies.PluginConfig;
import dev.xpchurch.divinedailies.model.EscapeAction;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.model.Reminders;
import dev.xpchurch.divinedailies.model.Reminders.ReminderDef;
import dev.xpchurch.divinedailies.time.TimeText;
import dev.xpchurch.divinedailies.ui.Menus;
import dev.xpchurch.divinedailies.ui.ReminderPromptDialog;
import dev.xpchurch.divinedailies.ui.ReminderPromptMenu;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryView;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * HYDRATE and MOVE YOUR BODY reminders (spec §5), ported from Reminders.lua. Timers count time
 * online: every join restarts them. A due reminder waits until the player can safely see it.
 */
public final class ReminderService {
    private final DivineDailiesPlugin plugin;

    public ReminderService(DivineDailiesPlugin plugin) {
        this.plugin = plugin;
    }

    private Session session(Player player) {
        return plugin.activity().session(player);
    }

    // Timers ------------------------------------------------------------------------------

    private static void restart(Session s, PlayerData data, String key, long now) {
        s.nextDue.put(key, now + data.reminder(key).minutes * 60_000L);
    }

    /** Join (and plugin enable): reminders count play time, so every timer starts over. */
    public void restartAll(Player player, PlayerData data) {
        Session s = session(player);
        long now = System.currentTimeMillis();
        for (ReminderDef def : Reminders.ALL) restart(s, data, def.key(), now);
    }

    /** Turning a reminder on or changing its interval starts that timer over. */
    public void restart(Player player, PlayerData data, String key) {
        restart(session(player), data, key, System.currentTimeMillis());
    }

    /** /dailies reset daily: undo DONE FOR TODAY and start each timer over. */
    public void resetToday(Player player, PlayerData data) {
        Session s = session(player);
        long now = System.currentTimeMillis();
        for (ReminderDef def : Reminders.ALL) {
            data.reminder(def.key()).doneDay = null;
            restart(s, data, def.key(), now);
        }
    }

    /**
     * Quiet for the rest of the day: DONE FOR TODAY was used, or the habit is checked and the
     * reminder isn't set to keep going after that.
     */
    static boolean isQuietToday(PlayerData data, String key) {
        PlayerData.ReminderState state = data.reminder(key);
        return (state.doneDay != null && state.doneDay.equals(data.dayKey))
                || (!state.repeating && data.isChecked(Group.DAILY, key));
    }

    /** Every second, for every online player whose record has loaded. */
    public void tick() {
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerData data = plugin.data().get(player);
            if (data == null) continue; // still loading: never act on a missing record
            plugin.checklist().ensurePeriods(player, data);
            Session s = session(player);
            noticeClosedWindows(player, s, now);
            if (s.previewing) continue; // real reminders wait until a test closes
            List<ReminderDef> due = new ArrayList<>();
            for (ReminderDef def : Reminders.ALL) {
                if (!data.reminder(def.key()).enabled || s.shown.contains(def.key())) continue;
                Long next = s.nextDue.get(def.key());
                if (next == null) {
                    restart(s, data, def.key(), now);
                } else if (next <= now) {
                    if (isQuietToday(data, def.key())) restart(s, data, def.key(), now); // look again later
                    else due.add(def);
                }
            }
            if (!due.isEmpty() && canShowNow(player, s, now)) show(player, data, due, false);
        }
    }

    /** How long we assume another Divine Dailies dialog is still open with no answer. */
    private static final long OTHER_DIALOG_ASSUMED_OPEN_MILLIS = 10 * 60_000L;

    /**
     * Java dialogs tell the server about an Esc or a button, but not about being pushed aside.
     * If another screen is now open, or the player died, our dialog is gone: a reminder dialog
     * closed that way changes nothing (Emery B1), and its rows come back later.
     */
    void noticeClosedWindows(Player player, Session s, long now) {
        InventoryType type = player.getOpenInventory().getType();
        boolean replaced = player.isDead() || (type != InventoryType.CRAFTING && type != InventoryType.CREATIVE);
        if (replaced) {
            if (s.promptDialogOpen) {
                s.promptDialogOpen = false;
                promptClosed(player, false);
            }
            s.otherDialogOpenSince = 0;
        }
        if (s.otherDialogOpenSince > 0 && now - s.otherDialogOpenSince > OTHER_DIALOG_ASSUMED_OPEN_MILLIS) {
            s.otherDialogOpenSince = 0; // left open (or closed in a way we can't see) for a long time
        }
    }

    /**
     * Minecraft's version of "not in combat, a boss fight or a cinematic": no damage taken or
     * dealt lately, not AFK, not in a state where a screen could get them killed, and no other
     * screen open (replacing one is intrusive, and its close would look like an Esc).
     */
    private boolean canShowNow(Player player, Session s, long now) {
        PluginConfig c = plugin.config();
        if (now - s.lastCombatAt < c.combatCooldownMillis()) return false;
        if (c.afkMillis() > 0 && now - s.lastActivityAt >= c.afkMillis()) return false;
        if (player.isDead() || player.isGliding() || player.isInLava() || player.getFallDistance() > 0f) return false;
        if (s.promptFormOpen || s.promptDialogOpen) return true; // rows join the open prompt
        if (s.otherFormOpen || s.otherDialogOpenSince > 0) return false;
        InventoryView view = player.getOpenInventory();
        if (Menus.topHolder(view) instanceof ReminderPromptMenu) return true;
        return view.getType() == InventoryType.CRAFTING || view.getType() == InventoryType.CREATIVE;
    }

    // The prompt ------------------------------------------------------------------------------

    private static ReminderPromptMenu openPrompt(Player player) {
        return Menus.topHolder(player) instanceof ReminderPromptMenu menu ? menu : null;
    }

    private boolean promptOpen(Player player, Session s) {
        return s.promptFormOpen || s.promptDialogOpen || openPrompt(player) != null;
    }

    /**
     * Adds rows for these reminders, opening the prompt if it's closed. A preview (TEST REMINDER)
     * shows the rows but leaves every timer alone, and never mixes with real reminders.
     */
    public void show(Player player, PlayerData data, List<ReminderDef> reminders, boolean preview) {
        Session s = session(player);
        boolean open = promptOpen(player, s);
        if (preview && open) return;
        if (!open) {
            s.shown.clear();
            s.previewing = preview;
        }
        for (ReminderDef def : reminders) if (!s.shown.contains(def.key())) s.shown.add(def.key());

        if (plugin.bedrock().isBedrock(player)) {
            if (!s.promptFormOpen) sendForm(player, data, s); // else: shown when the form is re-sent
            if (!open) playSound(player, data);
            return;
        }
        if (plugin.config().javaDialogs()) {
            sendDialog(player, data, s); // re-sending replaces it; older copies' answers are ignored
            if (!open) playSound(player, data);
            return;
        }
        ReminderPromptMenu menu = openPrompt(player);
        if (menu != null) {
            menu.render(); // in place: closing and reopening would count as an Esc (B1)
        } else {
            new ReminderPromptMenu(plugin, player).open();
            playSound(player, data);
        }
    }

    public void showTest(Player player, PlayerData data) {
        show(player, data, Reminders.ALL, true);
    }

    private void playSound(Player player, PlayerData data) {
        PluginConfig c = plugin.config();
        if (!data.settings.reminderSound || c.reminderSound().isBlank()) return;
        try {
            player.playSound(Sound.sound(Key.key(c.reminderSound()), Sound.Source.MASTER, c.soundVolume(), c.soundPitch()));
        } catch (RuntimeException e) {
            plugin.getLogger().warning("reminders.sound '" + c.reminderSound() + "' isn't a sound key: " + e.getMessage());
        }
    }

    /** A row's button: answer that reminder only and drop its row; the last one closes the prompt. */
    public void answerRow(Player player, String key, EscapeAction action) {
        PlayerData data = plugin.data().get(player);
        Session s = session(player);
        if (data == null || !s.shown.contains(key)) return;
        answer(player, data, s, Reminders.find(key), action, false);
        s.shown.remove(key);
        if (!s.shown.isEmpty()) {
            ReminderPromptMenu menu = openPrompt(player);
            if (menu != null) menu.render();
            return;
        }
        if (s.previewing) Chat.send(player, "Test reminder closed. No timers were changed.");
        s.previewing = false;
        ReminderPromptMenu menu = openPrompt(player);
        if (menu != null) menu.closeQuietly(player);
    }

    /**
     * The prompt closed without an answer for some rows. Only a close the player made counts as
     * Esc (Emery B1): any other close (disconnect, death, teleport, another screen) changes
     * nothing, and those rows come back on the next tick where the player can see them.
     */
    public void promptClosed(Player player, boolean byPlayer) {
        PlayerData data = plugin.data().get(player);
        Session s = session(player);
        if (byPlayer && data != null) {
            if (s.previewing) {
                Chat.send(player, "Test reminder closed. No timers were changed.");
            } else {
                for (String key : s.shown) answer(player, data, s, Reminders.find(key), data.settings.reminderEscape, true);
            }
        }
        s.shown.clear();
        s.previewing = false;
    }

    /**
     * One answer for one reminder, said in chat since its row goes away. CLOSE starts the timer
     * over, SNOOZE brings it back in 10 minutes, DONE FOR TODAY quiets it until the daily reset
     * (and may check the habit off). Answers made by closing start with "closed, ".
     */
    private void answer(Player player, PlayerData data, Session s, ReminderDef def, EscapeAction action, boolean viaEscape) {
        if (s.previewing) return;
        long now = System.currentTimeMillis();
        String name = def.name() + ": " + (viaEscape ? "closed, " : "");
        if (action == EscapeAction.SNOOZE) {
            s.nextDue.put(def.key(), now + Reminders.SNOOZE_MILLIS);
            Chat.send(player, name + "snoozed until " + clockText(now + Reminders.SNOOZE_MILLIS) + ".");
            return;
        }
        restart(s, data, def.key(), now);
        if (action == EscapeAction.DONE_FOR_TODAY) {
            PlayerData.ReminderState state = data.reminder(def.key());
            state.doneDay = data.dayKey;
            plugin.data().markDirty(player.getUniqueId());
            if (state.checkOnDone) {
                if (!data.isChecked(Group.DAILY, def.key())) {
                    plugin.checklist().setHabit(player, data, Group.DAILY, def.key(), true); // may announce
                }
                Chat.send(player, name + "done for today, and checked off.");
            } else {
                Chat.send(player, name + "done for today. Reminders resume after your daily reset.");
            }
        } else {
            Chat.send(player, name + "next reminder at " + clockText(s.nextDue.get(def.key())) + ".");
        }
    }

    /** "9:52 PM PT" for an epoch-millis time. */
    private String clockText(long when) {
        ZonedDateTime time = Instant.ofEpochMilli(when).atZone(plugin.config().zone());
        return plugin.config().withLabel(TimeText.formatTime(time.getHour() * 60 + time.getMinute()));
    }

    // Java dialog -------------------------------------------------------------------------------

    /** Draws the reminder dialog. Swappable so tests can run without a client. */
    public interface DialogSender {
        void send(DivineDailiesPlugin plugin, Player player, PlayerData data, Session session, int generation);
    }

    private DialogSender dialogSender = ReminderPromptDialog::send;

    /** Tests only: replaces the real dialog with a fake. */
    public void setDialogSender(DialogSender sender) {
        this.dialogSender = sender;
    }

    private void sendDialog(Player player, PlayerData data, Session s) {
        s.promptGeneration++;
        s.promptDialogOpen = true;
        dialogSender.send(plugin, player, data, s, s.promptGeneration);
    }

    /** A row button in the reminder dialog. The button also closed the dialog. */
    public void dialogAnswer(Player player, int generation, String key, EscapeAction action) {
        Session s = session(player);
        if (!s.promptDialogOpen || generation != s.promptGeneration) return; // an old copy
        s.promptDialogOpen = false;
        answerRow(player, key, action);
        PlayerData data = plugin.data().get(player);
        if (!s.shown.isEmpty() && data != null) sendDialog(player, data, s); // the remaining rows
    }

    /** Esc (or the dialog's close button): the player closed it, so the Esc choice applies. */
    public void dialogExit(Player player, int generation) {
        Session s = session(player);
        if (!s.promptDialogOpen || generation != s.promptGeneration) return;
        s.promptDialogOpen = false;
        promptClosed(player, true);
    }

    // Bedrock form ------------------------------------------------------------------------------

    private void sendForm(Player player, PlayerData data, Session s) {
        List<String> keys = List.copyOf(s.shown);
        StringBuilder content = new StringBuilder();
        List<String> buttons = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (String key : keys) {
            ReminderDef def = Reminders.find(key);
            content.append(def.message()).append('\n');
            for (EscapeAction action : EscapeAction.values()) {
                buttons.add(def.name() + ": " + action.label);
                actions.add(() -> answerRow(player, key, action));
            }
        }
        content.append("\nClosing this window will: ").append(data.settings.reminderEscape.label);
        s.promptFormOpen = true;
        plugin.bedrock().showButtons(player, "DIVINE DAILIES REMINDER", content.toString(), buttons,
                index -> {
                    s.promptFormOpen = false;
                    actions.get(index).run();
                    // Rows still showing (or added while the form was up): show the form again.
                    PlayerData current = plugin.data().get(player);
                    if (!s.shown.isEmpty() && current != null) sendForm(player, current, s);
                },
                () -> {
                    s.promptFormOpen = false;
                    promptClosed(player, true);
                });
    }
}
