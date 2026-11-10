package dev.xpchurch.divinedailies.service;

import dev.xpchurch.divinedailies.PluginConfig.AnnounceMode;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.Habits;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.service.Announcements.Decision;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ServiceLogicTest {
    private static PlayerData allDailiesChecked() {
        PlayerData data = new PlayerData();
        data.dayKey = "2026-11-09";
        data.weekKey = "2026-11-07";
        for (Habits.Habit habit : Habits.DAILY) data.checked(Group.DAILY).add(habit.id());
        return data;
    }

    @Test
    void announcesOnlyACompleteListOncePerPeriod() {
        PlayerData data = allDailiesChecked();
        assertEquals(Decision.SEND, Announcements.decide(data, Group.DAILY, AnnounceMode.BROADCAST, false));
        assertEquals(Decision.SKIP, Announcements.decide(data, Group.WEEKLY, AnnounceMode.BROADCAST, false), "6 short");
        data.announced.put(Group.DAILY, "2026-11-09");
        assertEquals(Decision.SKIP, Announcements.decide(data, Group.DAILY, AnnounceMode.BROADCAST, false));
        data.announced.put(Group.DAILY, "2026-11-08");
        assertEquals(Decision.SEND, Announcements.decide(data, Group.DAILY, AnnounceMode.BROADCAST, false), "new day");
    }

    @Test
    void togglesModeAndVanishSkipWithoutMarking() {
        PlayerData data = allDailiesChecked();
        data.settings.announceDaily = false;
        assertEquals(Decision.SKIP, Announcements.decide(data, Group.DAILY, AnnounceMode.BROADCAST, false));
        data.settings.announceDaily = true;
        assertEquals(Decision.SKIP, Announcements.decide(data, Group.DAILY, AnnounceMode.OFF, false));
        assertEquals(Decision.SKIP, Announcements.decide(data, Group.DAILY, AnnounceMode.BROADCAST, true));
        assertEquals(Decision.SEND, Announcements.decide(data, Group.DAILY, AnnounceMode.PERMISSION, false));
        assertNull(data.announced.get(Group.DAILY), "deciding never marks");
    }

    @Test
    void quietTodayAfterDoneForTodayOrWhenCheckedAndNotRepeating() {
        PlayerData data = new PlayerData();
        data.dayKey = "2026-11-09";
        assertFalse(ReminderService.isQuietToday(data, "hydrate"));
        data.reminder("hydrate").doneDay = "2026-11-08";
        assertFalse(ReminderService.isQuietToday(data, "hydrate"), "yesterday's DONE doesn't count");
        data.reminder("hydrate").doneDay = "2026-11-09";
        assertTrue(ReminderService.isQuietToday(data, "hydrate"));

        data.checked(Group.DAILY).add("hydrate"); // hydrate keeps reminding by default
        data.reminder("hydrate").doneDay = null;
        assertFalse(ReminderService.isQuietToday(data, "hydrate"));
        data.checked(Group.DAILY).add("movement"); // movement doesn't
        assertTrue(ReminderService.isQuietToday(data, "movement"));
    }

    private static VerseService verses() {
        VerseService service = new VerseService();
        service.parse(new StringReader("""
                {"source": "Verse of the Day: YouVersion  |  Text: King James Version  |",
                 "link": "https://www.bible.com", "linkLabel": "www.bible.com",
                 "days": {"1": ["Isaiah 43:18-19", "Remember ye not"], "313": ["Psalms 119:105", "Thy word"]}}
                """));
        return service;
    }

    @Test
    void verseFollowsTheOpenDayAndStopsAtJanuaryFirst() {
        VerseService service = verses();
        VerseService.View today = service.view(LocalDate.parse("2026-11-09"), 0);
        assertEquals("Psalms 119:105", today.reference());
        assertEquals("TODAY  |  Monday, November 9", today.heading());
        assertTrue(today.canGoBack());
        assertFalse(today.canGoForward());

        VerseService.View jan1 = service.view(LocalDate.parse("2026-01-03"), 2);
        assertEquals("Isaiah 43:18-19", jan1.reference());
        assertEquals("Thursday, January 1", jan1.heading());
        assertFalse(jan1.canGoBack());
        assertTrue(jan1.canGoForward());

        VerseService.View missing = service.view(LocalDate.parse("2026-11-09"), 1);
        assertEquals(VerseService.NO_VERSE, missing.text());
        assertEquals("", missing.reference());
    }

    @Test
    void verseViewerKeepsTheirDateWhenTheOpenDayMoves() {
        LocalDate mon = LocalDate.parse("2026-11-09");
        LocalDate tue = mon.plusDays(1);
        assertEquals(0, VerseService.adjustDaysBack(0, mon, tue), "on today: follow the new day");
        assertEquals(3, VerseService.adjustDaysBack(2, mon, tue));
        assertEquals(1, VerseService.adjustDaysBack(2, tue, mon), "reset moved later: day moved back");
        assertEquals(0, VerseService.adjustDaysBack(1, tue, mon));
        assertEquals(2, VerseService.adjustDaysBack(2, mon, mon));
    }
}
