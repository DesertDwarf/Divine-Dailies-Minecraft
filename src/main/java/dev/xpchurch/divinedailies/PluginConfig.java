package dev.xpchurch.divinedailies;

import org.bukkit.configuration.file.FileConfiguration;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Locale;
import java.util.logging.Logger;

/** config.yml, read once per enable or /dailies reload. Invalid values fall back with a warning. */
public record PluginConfig(
        ZoneId zone,
        String timeLabel,
        AnnounceMode announceMode,
        String announceDaily,
        String announceWeekly,
        long joinOpenDelayTicks,
        String joinHint,
        long combatCooldownMillis,
        long afkMillis,
        String reminderSound,
        float soundVolume,
        float soundPitch,
        String checkedMark,
        String uncheckedMark,
        boolean javaDialogs,
        String staffNotify,
        String churchUrl) {

    public static final ZoneId DEFAULT_ZONE = ZoneId.of("America/Los_Angeles");

    public enum AnnounceMode { BROADCAST, PERMISSION, OFF }

    public static PluginConfig load(FileConfiguration c, Logger log) {
        ZoneId zone = DEFAULT_ZONE;
        String zoneText = c.getString("timezone", "America/Los_Angeles");
        try {
            zone = ZoneId.of(zoneText);
        } catch (DateTimeException e) {
            // Falling back to the host clock would move everyone's reset (the host is UTC).
            log.warning("timezone '" + zoneText + "' isn't a valid timezone; using America/Los_Angeles.");
        }
        AnnounceMode mode = AnnounceMode.BROADCAST;
        String modeText = c.getString("announce.mode", "broadcast");
        try {
            mode = AnnounceMode.valueOf(modeText.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            log.warning("announce.mode '" + modeText + "' must be broadcast, permission or off; using broadcast.");
        }
        return new PluginConfig(
                zone,
                c.getString("time-label", "PT"),
                mode,
                c.getString("announce.daily", "<white><player>: <green>[XP Church] I finished all my Divine Dailies!"),
                c.getString("announce.weekly", "<white><player>: <green>[XP Church] I finished all my Divine Weeklies!"),
                Math.max(1, c.getLong("join.open-delay-ticks", 40)),
                c.getString("join.hint", ""),
                Math.max(0, c.getLong("reminders.combat-cooldown-seconds", 10)) * 1000L,
                Math.max(0, c.getLong("reminders.afk-seconds", 300)) * 1000L,
                c.getString("reminders.sound", ""),
                (float) c.getDouble("reminders.sound-volume", 1.0),
                (float) c.getDouble("reminders.sound-pitch", 1.0),
                c.getString("ui.checked-mark", "✔"),
                c.getString("ui.unchecked-mark", "○"),
                !"chest".equalsIgnoreCase(c.getString("ui.java-screens", "dialog")),
                c.getString("staff.notify-player", ""),
                c.getString("links.church", "https://xpchurch.com"));
    }

    /** "9:52 PM" -> "9:52 PM PT". */
    public String withLabel(String time) {
        return timeLabel.isBlank() ? time : time + " " + timeLabel;
    }
}
