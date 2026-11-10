package dev.xpchurch.divinedailies.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.xpchurch.divinedailies.Chat;
import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.time.TimeText;
import dev.xpchurch.divinedailies.ui.ChecklistMenu;
import dev.xpchurch.divinedailies.ui.Menus;
import dev.xpchurch.divinedailies.ui.RemindersMenu;
import dev.xpchurch.divinedailies.ui.SettingsMenu;
import dev.xpchurch.divinedailies.ui.VerseView;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * /dailies (spec §3). One greedy argument parsed the way the addon's slash handler does
 * (lowercased and trimmed, so matching is case-insensitive), with Brigadier suggestions for
 * tab completion. No aliases (Ric, Q8).
 */
public final class DailiesCommand {
    public static final String USE = "divinedailies.use";
    public static final String MOD = "divinedailies.mod";
    public static final String ADMIN = "divinedailies.admin";

    private static final Pattern RESET_TIME_DAILY = Pattern.compile("^reset-time\\s+daily\\s+(.+)$");
    private static final Pattern RESET_TIME_WEEKLY = Pattern.compile("^reset-time\\s+weekly\\s+([a-z]+)\\s*(.*)$");

    private final DivineDailiesPlugin plugin;
    private final StaffCommands staff;

    public DailiesCommand(DivineDailiesPlugin plugin) {
        this.plugin = plugin;
        this.staff = new StaffCommands(plugin);
    }

    public LiteralCommandNode<CommandSourceStack> node() {
        return Commands.literal("dailies")
                .requires(source -> source.getSender().hasPermission(USE))
                .executes(context -> {
                    run(context.getSource().getSender(), "");
                    return 1;
                })
                .then(Commands.argument("args", StringArgumentType.greedyString())
                        .suggests((context, builder) -> suggest(context.getSource().getSender(), builder))
                        .executes(context -> {
                            run(context.getSource().getSender(), StringArgumentType.getString(context, "args"));
                            return 1;
                        }))
                .build();
    }

    static boolean isMod(CommandSender sender) {
        return sender.hasPermission(MOD) || sender.hasPermission(ADMIN);
    }

    static boolean isAdmin(CommandSender sender) {
        return sender.hasPermission(ADMIN);
    }

    // Running -------------------------------------------------------------------------------

    void run(CommandSender sender, String raw) {
        String command = raw.toLowerCase(Locale.ROOT).strip();
        if (command.equals("admin") || command.startsWith("admin ")) {
            staff.run(sender, raw.strip());
            return;
        }
        if (command.equals("reload")) {
            if (!isAdmin(sender)) {
                Chat.send(sender, "You don't have permission to do that.");
                return;
            }
            Chat.send(sender, plugin.reload());
            return;
        }
        if (command.equals("help")) {
            help(sender);
            return;
        }
        if (!(sender instanceof Player player)) {
            Chat.send(sender, "Only players can use that. Staff tools: /dailies admin");
            return;
        }
        PlayerData data = plugin.data().get(player);
        if (data == null) {
            Chat.send(player, plugin.data().hasFailed(player)
                    ? "Your Divine Dailies couldn't be loaded. Please tell a staff member."
                    : "Still loading your dailies, try again in a moment.");
            return;
        }
        plugin.checklist().ensurePeriods(player, data);

        switch (command) {
            case "hide", "close" -> Menus.closeMenus(player);
            case "show", "open", "" -> new ChecklistMenu(plugin, player).open();
            case "verse" -> plugin.verses().open(player, 0);
            // Hidden: the verse book's clickable controls.
            case "verse prev" -> plugin.verses().act(player, VerseView.Action.PREVIOUS);
            case "verse next" -> plugin.verses().act(player, VerseView.Action.NEXT);
            case "verse today" -> plugin.verses().act(player, VerseView.Action.TODAY);
            case "verse scripture" -> plugin.verses().act(player, VerseView.Action.SCRIPTURE);
            case "reminders" -> new RemindersMenu(plugin, player).open();
            case "settings", "options" -> new SettingsMenu(plugin, player).open();
            case "reset daily" -> {
                plugin.checklist().resetList(player, data, Group.DAILY);
                Chat.send(player, "Daily checklist cleared.");
            }
            case "reset weekly" -> {
                plugin.checklist().resetList(player, data, Group.WEEKLY);
                Chat.send(player, "Weekly checklist cleared.");
            }
            default -> {
                if (command.startsWith("reset-time")) resetTime(player, data, command);
                else Chat.send(player, "Unknown command. Type /dailies help for commands.");
            }
        }
    }

    private void resetTime(Player player, PlayerData data, String command) {
        Matcher daily = RESET_TIME_DAILY.matcher(command);
        Matcher weekly = RESET_TIME_WEEKLY.matcher(command);
        if (daily.matches()) {
            int minutes = TimeText.parseTime(daily.group(1));
            if (minutes < 0) {
                Chat.send(player, "Couldn't read that time. Try /dailies reset-time daily 4:00 am");
                return;
            }
            plugin.checklist().setReset(player, data, Group.DAILY, minutes, null);
        } else if (weekly.matches()) {
            int weekday = TimeText.parseWeekday(weekly.group(1));
            int minutes = weekly.group(2).isEmpty() ? data.settings.weeklyResetMinutes : TimeText.parseTime(weekly.group(2));
            if (weekday < 0 || minutes < 0) {
                Chat.send(player, "Couldn't read that day or time. Try /dailies reset-time weekly sunday 11:59 pm");
                return;
            }
            plugin.checklist().setReset(player, data, Group.WEEKLY, minutes, weekday);
        } else if (!command.equals("reset-time")) {
            Chat.send(player, "Try /dailies reset-time daily 4:00 am, or /dailies reset-time weekly sunday 11:59 pm");
            return;
        }
        PlayerData.Settings s = data.settings;
        String zone = plugin.config().zone().getDisplayName(TextStyle.FULL, Locale.US);
        Chat.send(player, String.format(Locale.ROOT, "Dailies reset at %s. Weeklies reset %s at %s. %s.",
                TimeText.formatTime(s.dailyResetMinutes), TimeText.weekdayName(s.weeklyResetDay),
                TimeText.formatTime(s.weeklyResetMinutes), zone));
    }

    private void help(CommandSender sender) {
        Chat.send(sender, "/dailies - show the checklist");
        Chat.send(sender, "/dailies verse - open the verse of the day");
        Chat.send(sender, "/dailies settings - open settings");
        Chat.send(sender, "/dailies reminders - hydrate and move-your-body reminders");
        Chat.send(sender, "/dailies hide - close the checklist");
        Chat.send(sender, "/dailies reset daily | reset weekly - clear that checklist");
        Chat.send(sender, "/dailies reset-time - show when the lists reset");
        Chat.send(sender, "/dailies reset-time daily <time> - e.g. daily 4:00 am");
        Chat.send(sender, "/dailies reset-time weekly <day> [time] - e.g. weekly sunday 11:59 pm");
        if (isMod(sender)) Chat.send(sender, "/dailies admin - staff tools for fixing a player's dailies");
        if (isAdmin(sender)) Chat.send(sender, "/dailies reload - reload the config and verses");
    }

    // Tab completion ------------------------------------------------------------------------

    private static final List<String> SAMPLE_TIMES = List.of("12:00am", "4:00am", "11:59pm");

    private CompletableFuture<Suggestions> suggest(CommandSender sender, SuggestionsBuilder builder) {
        String input = builder.getRemaining();
        String[] words = input.toLowerCase(Locale.ROOT).split(" ", -1);
        String current = words[words.length - 1];
        List<String> before = List.of(words).subList(0, words.length - 1);
        SuggestionsBuilder word = builder.createOffset(builder.getStart() + input.lastIndexOf(' ') + 1);
        for (String option : options(sender, before)) {
            if (option.toLowerCase(Locale.ROOT).startsWith(current)) word.suggest(option);
        }
        return word.buildFuture();
    }

    private List<String> options(CommandSender sender, List<String> before) {
        if (before.isEmpty()) {
            List<String> top = new ArrayList<>(List.of("show", "hide", "verse", "settings", "reminders",
                    "reset", "reset-time", "help"));
            if (isMod(sender)) top.add("admin");
            if (isAdmin(sender)) top.add("reload");
            return top;
        }
        String first = before.getFirst();
        if (first.equals("admin")) return staff.options(sender, before.subList(1, before.size()));
        return switch (before.size()) {
            case 1 -> first.equals("reset") || first.equals("reset-time") ? List.of("daily", "weekly") : List.of();
            case 2 -> {
                if (!first.equals("reset-time")) yield List.of();
                if (before.get(1).equals("daily")) yield SAMPLE_TIMES;
                if (before.get(1).equals("weekly")) {
                    yield TimeText.WEEKDAYS.stream().map(day -> day.toLowerCase(Locale.ROOT)).toList();
                }
                yield List.of();
            }
            case 3 -> first.equals("reset-time") && before.get(1).equals("weekly") ? SAMPLE_TIMES : List.of();
            default -> List.of();
        };
    }

    static List<String> onlineNames() {
        return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
    }
}
