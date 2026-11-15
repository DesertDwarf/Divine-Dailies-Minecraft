package dev.xpchurch.divinedailies.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-player runtime state that's never saved: reminder timers (a join restarts them, as in the
 * addon), what the reminder prompt is showing, combat and activity times, and verse paging.
 * Server thread only.
 */
public final class Session {
    /** Reminder key -> epoch millis when it's next due. */
    public final Map<String, Long> nextDue = new HashMap<>();
    /** Reminder keys in the prompt now, one row each, in order. */
    public final List<String> shown = new ArrayList<>();
    /** TEST REMINDER: answers leave every timer alone. */
    public boolean previewing;
    /** A Bedrock reminder form is on screen (rows added meanwhile appear when it's re-shown). */
    public boolean promptFormOpen;
    /** Any other Divine Dailies Bedrock form is on screen (e.g. the verse). */
    public boolean otherFormOpen;
    /**
     * The Java reminder dialog is on screen, as far as we know. The server is told when the
     * player answers or presses Esc, but not when something else closes it, so the reminder tick
     * also clears this when another screen appears or the player dies.
     */
    public boolean promptDialogOpen;
    /** Bumped every time the reminder dialog is (re)sent; answers from older copies are ignored. */
    public int promptGeneration;
    /** When another Divine Dailies Java dialog was opened, or 0 if none is open. */
    public long otherDialogOpenSince;

    /** Any Divine Dailies form or dialog on screen (inventories are checked separately). */
    public boolean anyWindowOpen() {
        return promptFormOpen || otherFormOpen || promptDialogOpen || otherDialogOpenSince > 0;
    }

    public long lastCombatAt;
    // volatile: chat events update it from another thread.
    public volatile long lastActivityAt = System.currentTimeMillis();

    public int verseDaysBack;
    public LocalDate verseOpenDay;
}
