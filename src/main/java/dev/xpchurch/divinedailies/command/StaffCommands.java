package dev.xpchurch.divinedailies.command;

import dev.xpchurch.divinedailies.Chat;
import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.Habits;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.model.Reminders;
import dev.xpchurch.divinedailies.time.PeriodClock;
import dev.xpchurch.divinedailies.time.TimeText;
import dev.xpchurch.divinedailies.ui.Menus;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;

/**
 * /dailies admin ... (spec §3.1): mods can view and fix single entries, admins can reset whole
 * lists or settings. Works on offline players and from the console. Staff edits never announce
 * and never set the announced marker. Every change is logged to the console.
 */
final class StaffCommands {
    private final DivineDailiesPlugin plugin;

    StaffCommands(DivineDailiesPlugin plugin) {
        this.plugin = plugin;
    }

    private record Sub(String name, boolean adminOnly, String usage) {}

    private static final List<Sub> SUBS = List.of(
            new Sub("view", false, "/dailies admin view <player> - show their lists and settings"),
            new Sub("check", false, "/dailies admin check <player> <habit> - check one habit"),
            new Sub("uncheck", false, "/dailies admin uncheck <player> <habit> - uncheck one habit"),
            new Sub("reminders", false, "/dailies admin reminders <player> off - turn off their reminders"),
            new Sub("reset", true, "/dailies admin reset <player> daily|weekly - clear a list"),
            new Sub("reset-settings", true, "/dailies admin reset-settings <player> - default settings, keep checks"));

    private static boolean allowed(CommandSender sender, Sub sub) {
        return sub.adminOnly() ? DailiesCommand.isAdmin(sender) : DailiesCommand.isMod(sender);
    }

    void run(CommandSender sender, String raw) {
        if (!DailiesCommand.isMod(sender)) {
            Chat.send(sender, "You don't have permission to do that.");
            return;
        }
        String[] args = raw.split("\\s+");
        Sub sub = args.length < 2 ? null : SUBS.stream()
                .filter(s -> s.name().equalsIgnoreCase(args[1])).findFirst().orElse(null);
        if (sub == null) {
            Chat.send(sender, "Staff tools:");
            for (Sub s : SUBS) if (allowed(sender, s)) Chat.send(sender, s.usage());
            return;
        }
        if (!allowed(sender, sub)) {
            Chat.send(sender, "Only admins can do that.");
            return;
        }
        if (args.length < 3) {
            Chat.send(sender, "Usage: " + sub.usage());
            return;
        }
        String name = args[2];
        UUID id = resolve(name);
        if (id == null) {
            Chat.send(sender, "No Divine Dailies data for " + name + ".");
            return;
        }
        String arg = args.length > 3 ? args[3].toLowerCase(Locale.ROOT) : "";
        switch (sub.name()) {
            case "view" -> edit(sender, id, name, data -> {
                view(sender, name, data);
                return false;
            });
            case "check", "uncheck" -> setHabit(sender, id, name, arg, sub.name().equals("check"));
            case "reminders" -> {
                if (!arg.equals("off")) {
                    Chat.send(sender, "Usage: " + sub.usage());
                    return;
                }
                edit(sender, id, name, data -> {
                    boolean changed = false;
                    for (PlayerData.ReminderState state : data.reminders.values()) {
                        changed |= state.enabled;
                        state.enabled = false;
                    }
                    log(sender, "turned off reminders", name, changed ? "on -> off" : "already off");
                    Chat.send(sender, "Turned off " + name + "'s reminders.");
                    return changed;
                });
            }
            case "reset" -> {
                Group group = Group.fromKey(arg);
                if (group == null) {
                    Chat.send(sender, "Usage: " + sub.usage());
                    return;
                }
                edit(sender, id, name, data -> {
                    String before = String.join(",", data.checked(group));
                    PeriodClock.resetList(data, group, now());
                    if (group == Group.DAILY) {
                        Player online = Bukkit.getPlayer(id);
                        if (online != null) plugin.reminders().resetToday(online, data);
                        else for (PlayerData.ReminderState state : data.reminders.values()) state.doneDay = null;
                    }
                    log(sender, "reset " + group.key, name, "[" + before + "] -> []");
                    Chat.send(sender, "Cleared " + name + "'s " + group.key + " checklist.");
                    return true;
                });
            }
            case "reset-settings" -> edit(sender, id, name, data -> {
                LocalDateTime now = now();
                PlayerData defaults = new PlayerData();
                PlayerData.Settings s = data.settings;
                s.openOnLogin = defaults.settings.openOnLogin;
                s.announceDaily = defaults.settings.announceDaily;
                s.announceWeekly = defaults.settings.announceWeekly;
                s.reminderEscape = defaults.settings.reminderEscape;
                s.reminderSound = defaults.settings.reminderSound;
                // Through setReset, so the open period is re-dated and no checks are lost.
                PeriodClock.setReset(data, Group.DAILY, PlayerData.DEFAULT_DAILY_RESET, null, now);
                PeriodClock.setReset(data, Group.WEEKLY, PlayerData.DEFAULT_WEEKLY_RESET, PlayerData.DEFAULT_WEEKLY_RESET_DAY, now);
                for (Reminders.ReminderDef def : Reminders.ALL) data.reminders.put(def.key(), new PlayerData.ReminderState(def));
                Player online = Bukkit.getPlayer(id);
                if (online != null) plugin.reminders().restartAll(online, data);
                log(sender, "reset settings", name, "-> defaults");
                Chat.send(sender, "Reset " + name + "'s settings and reminders to defaults. Their checks are unchanged.");
                return true;
            });
            default -> Chat.send(sender, "Usage: " + sub.usage());
        }
    }

    private void setHabit(CommandSender sender, UUID id, String name, String habitId, boolean checked) {
        Group group = Habits.groupOf(habitId);
        if (group == null) {
            List<String> ids = new ArrayList<>();
            for (Group g : Group.values()) for (Habits.Habit h : Habits.of(g)) ids.add(h.id());
            Chat.send(sender, "Unknown habit. Habits: " + String.join(", ", ids));
            return;
        }
        edit(sender, id, name, data -> {
            boolean changed = checked ? data.checked(group).add(habitId) : data.checked(group).remove(habitId);
            // Never announces: announcements come only from the player's own action.
            log(sender, checked ? "checked " + habitId : "unchecked " + habitId, name,
                    changed ? (checked ? "off -> on" : "on -> off") : "no change");
            Chat.send(sender, changed
                    ? (checked ? "Checked " : "Unchecked ") + habitId + " for " + name + "."
                    : name + "'s " + habitId + " was already " + (checked ? "checked." : "unchecked."));
            return changed;
        });
    }

    /**
     * Runs a staff edit on the player's record, online or off. Periods are brought up to date
     * first, so an offline player's old day isn't edited. Notifies an online target and refreshes
     * their open menu when something changed.
     */
    private void edit(CommandSender sender, UUID id, String name, Function<PlayerData, Boolean> change) {
        plugin.data().withRecord(id, data -> {
            boolean rolled = PeriodClock.ensurePeriods(data, now());
            boolean changed = change.apply(data);
            Player online = Bukkit.getPlayer(id);
            if (changed && online != null) {
                Menus.refresh(online);
                String notice = plugin.config().staffNotify();
                if (!notice.isBlank()) Chat.send(online, notice);
            }
            return changed || rolled;
        }, () -> Chat.send(sender, "No Divine Dailies data for " + name + "."));
    }

    private void view(CommandSender sender, String name, PlayerData data) {
        PlayerData.Settings s = data.settings;
        Chat.send(sender, name + ": day " + data.dayKey + " (resets " + time(s.dailyResetMinutes) + "), week "
                + data.weekKey + " (resets " + TimeText.weekdayName(s.weeklyResetDay) + " " + time(s.weeklyResetMinutes) + ")");
        for (Group group : Group.values()) {
            Chat.send(sender, (group == Group.DAILY ? "Dailies " : "Weeklies ") + data.countChecked(group) + "/"
                    + Habits.of(group).size() + ": " + (data.checked(group).isEmpty() ? "none" : String.join(", ", data.checked(group))));
        }
        Chat.send(sender, "Announced: daily " + orNone(data.announced.get(Group.DAILY))
                + ", weekly " + orNone(data.announced.get(Group.WEEKLY)));
        List<String> reminders = new ArrayList<>();
        for (Reminders.ReminderDef def : Reminders.ALL) {
            PlayerData.ReminderState r = data.reminder(def.key());
            reminders.add(def.key() + " " + (r.enabled ? "on, every " + Reminders.intervalText(r.minutes)
                    + (data.dayKey != null && data.dayKey.equals(r.doneDay) ? ", done for today" : "") : "off"));
        }
        Chat.send(sender, "Reminders: " + String.join("; ", reminders));
        Chat.send(sender, "Settings: open on join " + onOff(s.openOnLogin) + ", announce dailies " + onOff(s.announceDaily)
                + ", weeklies " + onOff(s.announceWeekly) + ", closing the pop-up = " + s.reminderEscape.label
                + ", sound " + onOff(s.reminderSound));
    }

    private String time(int minutes) {
        return plugin.config().withLabel(TimeText.formatTime(minutes));
    }

    private static String orNone(String value) {
        return value == null ? "none" : value;
    }

    private static String onOff(boolean value) {
        return value ? "on" : "off";
    }

    private LocalDateTime now() {
        return ZonedDateTime.now(plugin.config().zone()).toLocalDateTime();
    }

    private void log(CommandSender sender, String action, String target, String change) {
        plugin.getLogger().info("[staff] " + sender.getName() + " " + action + " for " + target + ": " + change);
    }

    /** Online players first, then anyone the server has seen (no web lookups). */
    private static UUID resolve(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return online.getUniqueId();
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        return cached == null ? null : cached.getUniqueId();
    }

    List<String> options(CommandSender sender, List<String> args) {
        if (args.isEmpty()) {
            return SUBS.stream().filter(s -> allowed(sender, s)).map(Sub::name).toList();
        }
        String sub = args.getFirst();
        if (args.size() == 1) return DailiesCommand.onlineNames();
        if (args.size() == 2) {
            return switch (sub) {
                case "check", "uncheck" -> {
                    List<String> ids = new ArrayList<>();
                    for (Group g : Group.values()) for (Habits.Habit h : Habits.of(g)) ids.add(h.id());
                    yield ids;
                }
                case "reminders" -> List.of("off");
                case "reset" -> List.of("daily", "weekly");
                default -> List.of();
            };
        }
        return List.of();
    }
}
