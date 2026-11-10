package dev.xpchurch.divinedailies.model;

/**
 * What closing the reminder pop-up without answering does to each row still showing. The addon
 * stored these as "done" | "snooze" | "today", where "done" meant CLOSE; here they have clear
 * names.
 */
public enum EscapeAction {
    CLOSE("CLOSE"),
    SNOOZE("SNOOZE 10 MIN"),
    DONE_FOR_TODAY("DONE FOR TODAY");

    public final String label;

    EscapeAction(String label) {
        this.label = label;
    }

    /** Cycles through the choices, wrapping at both ends (addon stepEscape). */
    public EscapeAction step(int direction) {
        EscapeAction[] all = values();
        return all[Math.floorMod(ordinal() + direction, all.length)];
    }

    /** Parses a stored value; unknown values give the default, CLOSE. */
    public static EscapeAction parse(Object value) {
        if (value instanceof String text) {
            for (EscapeAction action : values()) if (action.name().equalsIgnoreCase(text)) return action;
        }
        return CLOSE;
    }
}
