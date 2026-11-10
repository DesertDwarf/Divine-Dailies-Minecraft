package dev.xpchurch.divinedailies.model;

/** The two checklists. {@link #key} is the name used in data files and commands. */
public enum Group {
    DAILY("daily"),
    WEEKLY("weekly");

    public final String key;

    Group(String key) {
        this.key = key;
    }

    public static Group fromKey(String key) {
        for (Group group : values()) if (group.key.equalsIgnoreCase(key)) return group;
        return null;
    }
}
