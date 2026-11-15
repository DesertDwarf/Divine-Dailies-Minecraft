package dev.xpchurch.divinedailies.service;

import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import dev.xpchurch.divinedailies.PluginConfig;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.time.PeriodClock;
import dev.xpchurch.divinedailies.time.TimeText;
import dev.xpchurch.divinedailies.ui.Menus;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;

/** Checking habits, resets and announcements: every change to a checklist goes through here. */
public final class ChecklistService {
    public static final String RECEIVE_PERMISSION = "divinedailies.announce.receive";

    private final DivineDailiesPlugin plugin;

    public ChecklistService(DivineDailiesPlugin plugin) {
        this.plugin = plugin;
    }

    private PluginConfig config() {
        return plugin.config();
    }

    public LocalDateTime now() {
        return ZonedDateTime.now(config().zone()).toLocalDateTime();
    }

    public LocalDate openDay(PlayerData data) {
        return LocalDate.parse(data.dayKey);
    }

    /** Starts a new day or week if a reset passed. Refreshes open menus if anything changed. */
    public boolean ensurePeriods(Player player, PlayerData data) {
        if (!PeriodClock.ensurePeriods(data, now())) return false;
        plugin.data().markDirty(player.getUniqueId());
        Menus.refresh(player);
        return true;
    }

    /**
     * The single way a player checks or unchecks a habit (menu click, verse control, reminder
     * DONE FOR TODAY). Checking the last habit in a list can announce it.
     */
    public void setHabit(Player player, PlayerData data, Group group, String id, boolean checked) {
        ensurePeriods(player, data);
        boolean changed = checked ? data.checked(group).add(id) : data.checked(group).remove(id);
        if (!changed) return;
        plugin.data().markDirty(player.getUniqueId());
        if (checked) announce(player, data, group);
        Menus.refresh(player);
    }

    private void announce(Player player, PlayerData data, Group group) {
        PluginConfig c = config();
        if (Announcements.decide(data, group, c.announceMode(), isVanished(player)) != Announcements.Decision.SEND) return;
        String template = group == Group.DAILY ? c.announceDaily() : c.announceWeekly();
        Component message = MiniMessage.miniMessage().deserialize(template,
                Placeholder.component("player", player.displayName()));
        if (c.announceMode() == PluginConfig.AnnounceMode.PERMISSION) {
            Bukkit.broadcast(message, RECEIVE_PERMISSION);
        } else {
            Bukkit.broadcast(message);
        }
        data.announced.put(group, data.periodKey(group));
    }

    /**
     * The conventional "vanished" metadata most vanish plugins set. Announcing a vanished player
     * would reveal them, so they don't announce (and stay unmarked, so they can later).
     */
    @SuppressWarnings("deprecation") // Bukkit metadata is deprecated, but it's how vanish plugins signal this.
    private static boolean isVanished(Player player) {
        for (MetadataValue value : player.getMetadata("vanished")) {
            if (value.asBoolean()) return true;
        }
        return false;
    }

    /** "Dailies reset at 12:00 AM. Weeklies reset Saturday at 11:59 PM. Pacific Time." */
    public String scheduleLine(PlayerData data) {
        PlayerData.Settings s = data.settings;
        String zone = config().zone().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.US);
        return String.format(java.util.Locale.ROOT, "Dailies reset at %s. Weeklies reset %s at %s. %s.",
                TimeText.formatTime(s.dailyResetMinutes), TimeText.weekdayName(s.weeklyResetDay),
                TimeText.formatTime(s.weeklyResetMinutes), zone);
    }

    /** Changes a reset time, re-dating the open period (see PeriodClock.setReset). */
    public void setReset(Player player, PlayerData data, Group group, int minutes, Integer weekday) {
        ensurePeriods(player, data);
        PeriodClock.setReset(data, group, minutes, weekday, now());
        plugin.data().markDirty(player.getUniqueId());
        Menus.refresh(player);
    }

    /**
     * /dailies reset daily|weekly. Starting the day over also undoes DONE FOR TODAY and restarts
     * the reminder timers. Never clears the announced marker.
     */
    public void resetList(Player player, PlayerData data, Group group) {
        ensurePeriods(player, data);
        PeriodClock.resetList(data, group, now());
        if (group == Group.DAILY) plugin.reminders().resetToday(player, data);
        plugin.data().markDirty(player.getUniqueId());
        Menus.refresh(player);
    }
}
