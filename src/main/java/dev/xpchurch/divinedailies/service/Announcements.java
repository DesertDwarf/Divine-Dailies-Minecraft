package dev.xpchurch.divinedailies.service;

import dev.xpchurch.divinedailies.PluginConfig.AnnounceMode;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.Habits;
import dev.xpchurch.divinedailies.model.PlayerData;

/** Whether a check completes a list in a way that should be announced (spec §4.4). Pure. */
public final class Announcements {
    private Announcements() {}

    public enum Decision {
        /** Send, and mark the list announced for this period. */
        SEND,
        /** Don't send and don't mark: a later re-check can still announce once. */
        SKIP
    }

    /**
     * Call only for a player's own action (a click, the verse control, DONE FOR TODAY), never
     * for staff edits or catch-up on join. Marks are set only when a message is actually sent
     * (addon Core.lua: announced only if the send succeeded).
     */
    public static Decision decide(PlayerData data, Group group, AnnounceMode mode, boolean vanished) {
        if (!data.settings.announces(group)) return Decision.SKIP;
        if (data.countChecked(group) != Habits.of(group).size()) return Decision.SKIP;
        String period = data.periodKey(group);
        if (period != null && period.equals(data.announced.get(group))) return Decision.SKIP;
        if (mode == AnnounceMode.OFF || vanished) return Decision.SKIP;
        return Decision.SEND;
    }
}
