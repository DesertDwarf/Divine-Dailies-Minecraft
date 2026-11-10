package dev.xpchurch.divinedailies.model;

import java.util.List;

/**
 * The two checklists, word for word from the addon's Core.lua. Ids are storage keys: never
 * rename them.
 */
public final class Habits {
    private Habits() {}

    public record Habit(String id, String title, String description) {}

    public static final List<Habit> DAILY = List.of(
            new Habit("prayer", "WORSHIP & PRAYER", "Thank God and talk with Him"),
            new Habit("scripture", "SCRIPTURE", "Verse of the day + 1 Bible chapter"),
            new Habit("hydrate", "HYDRATE", "Drink at least 64 oz of water"),
            new Habit("healthy", "EAT HEALTHY", "Be intentional with what you eat"),
            new Habit("movement", "MOVE YOUR BODY", "Stretch, walk, exercise, or stand"),
            new Habit("hygiene", "HYGIENE", "Brush your teeth, shower, reset your space"),
            new Habit("sleep", "SLEEP", "Go to bed on time and wake up on time"));

    public static final List<Habit> WEEKLY = List.of(
            new Habit("community", "CONNECT & COMMUNITY", "Check in on a friend, XP Group, or Discord"),
            new Habit("service", "CHURCH SERVICE", "Worship with XP Church or a local church"),
            new Habit("serve", "SERVE", "Give time to someone beyond yourself"),
            new Habit("faith", "SHARE YOUR FAITH", "Invite, encourage, or share the gospel"),
            new Habit("outside", "TOUCH GRASS (GO OUTSIDE)", "Sunlight, fresh air, leave the house"),
            new Habit("planning", "PLAN YOUR WEEK", "Meals, schedule, review your dailies"),
            new Habit("sabbath", "SABBATH & SOLITUDE", "One full day of rest and reset"));

    public static List<Habit> of(Group group) {
        return group == Group.DAILY ? DAILY : WEEKLY;
    }

    /** The group a habit id belongs to, or null if it's not a habit id. */
    public static Group groupOf(String id) {
        for (Habit habit : DAILY) if (habit.id().equals(id)) return Group.DAILY;
        for (Habit habit : WEEKLY) if (habit.id().equals(id)) return Group.WEEKLY;
        return null;
    }

    public static Habit find(String id) {
        for (Habit habit : DAILY) if (habit.id().equals(id)) return habit;
        for (Habit habit : WEEKLY) if (habit.id().equals(id)) return habit;
        return null;
    }
}
