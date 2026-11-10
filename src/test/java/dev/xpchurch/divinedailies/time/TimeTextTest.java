package dev.xpchurch.divinedailies.time;

import dev.xpchurch.divinedailies.model.EscapeAction;
import dev.xpchurch.divinedailies.model.Reminders;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TimeTextTest {
    @Test
    void formatsTwelveHour() {
        assertEquals("12:00 AM", TimeText.formatTime(0));
        assertEquals("4:05 AM", TimeText.formatTime(245));
        assertEquals("12:00 PM", TimeText.formatTime(720));
        assertEquals("11:59 PM", TimeText.formatTime(1439));
    }

    @Test
    void parsesTheAddonsForms() {
        assertEquals(240, TimeText.parseTime("4:00 am"));
        assertEquals(240, TimeText.parseTime("4:00am"));
        assertEquals(240, TimeText.parseTime("4am"));
        assertEquals(240, TimeText.parseTime("4 am"));
        assertEquals(0, TimeText.parseTime("12am"));
        assertEquals(720, TimeText.parseTime("12pm"));
        assertEquals(1439, TimeText.parseTime("11:59 pm"));
        assertEquals(960, TimeText.parseTime("16:00"));
        assertEquals(1439, TimeText.parseTime("23:59"));
        assertEquals(5, TimeText.parseTime("0:05"));
    }

    @Test
    void rejectsWhatTheAddonRejects() {
        for (String bad : new String[] {"", "4", "13pm", "0am", "24:00", "4:60", "4:5", "4:00 a.m.", "noon", "123:00", " 4am"}) {
            assertEquals(-1, TimeText.parseTime(bad), bad);
        }
    }

    @Test
    void parsesWeekdays() {
        assertEquals(1, TimeText.parseWeekday("sun"));
        assertEquals(1, TimeText.parseWeekday("sunday"));
        assertEquals(4, TimeText.parseWeekday("wed"));
        assertEquals(7, TimeText.parseWeekday("sat"));
        assertEquals(-1, TimeText.parseWeekday("su"));
        assertEquals(-1, TimeText.parseWeekday("sundays"));
        assertEquals(-1, TimeText.parseWeekday("xyz"));
    }

    @Test
    void stepsQuarterHoursWithSnappingAndWrap() {
        assertEquals(15, TimeText.stepMinutes(0, 1));
        assertEquals(1425, TimeText.stepMinutes(0, -1));
        assertEquals(0, TimeText.stepMinutes(1439, 1));
        assertEquals(1425, TimeText.stepMinutes(1439, -1));
        assertEquals(1425, TimeText.stepMinutes(1430, -1));        assertEquals(15, TimeText.stepMinutes(7, 1));
        assertEquals(0, TimeText.stepMinutes(7, -1));
        assertEquals(0, TimeText.stepMinutes(1425, 1));
    }

    @Test
    void stepsWeekdaysWithWrap() {
        assertEquals(7, TimeText.stepWeekday(1, -1));
        assertEquals(1, TimeText.stepWeekday(7, 1));
        assertEquals(3, TimeText.stepWeekday(2, 1));
    }

    @Test
    void intervalsAndEscapeActions() {
        assertEquals("30 minutes", Reminders.intervalText(30));
        assertEquals("1 hour", Reminders.intervalText(60));
        assertEquals("1 hour 30 minutes", Reminders.intervalText(90));
        assertEquals("2 hours", Reminders.intervalText(120));
        assertEquals(45, Reminders.stepInterval(30, 1));
        assertEquals(10, Reminders.stepInterval(10, -1));
        assertEquals(120, Reminders.stepInterval(120, 1));
        assertEquals(EscapeAction.DONE_FOR_TODAY, EscapeAction.CLOSE.step(-1));
        assertEquals(EscapeAction.CLOSE, EscapeAction.DONE_FOR_TODAY.step(1));
        assertEquals(EscapeAction.CLOSE, EscapeAction.parse("nonsense"));
        assertEquals(EscapeAction.SNOOZE, EscapeAction.parse("SNOOZE"));
    }
}
