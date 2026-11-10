package dev.xpchurch.divinedailies.store;

import dev.xpchurch.divinedailies.model.EscapeAction;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.PlayerData;
import org.bukkit.configuration.InvalidConfigurationException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlayerDataCodecTest {
    @Test
    void roundTrips() throws Exception {
        PlayerData data = new PlayerData();
        data.settings.openOnLogin = false;
        data.settings.reminderEscape = EscapeAction.DONE_FOR_TODAY;
        data.settings.reminderSound = false;
        data.settings.dailyResetMinutes = 240;
        data.settings.weeklyResetDay = 1;
        data.settings.weeklyResetMinutes = 0;
        data.dayKey = "2026-11-09";
        data.weekKey = "2026-11-08";
        data.checked(Group.DAILY).add("prayer");
        data.checked(Group.WEEKLY).add("service");
        data.announced.put(Group.DAILY, "2026-11-09");
        data.reminder("hydrate").enabled = true;
        data.reminder("hydrate").minutes = 45;
        data.reminder("movement").doneDay = "2026-11-09";

        PlayerData back = PlayerDataCodec.read(PlayerDataCodec.write(data));
        assertFalse(back.settings.openOnLogin);
        assertEquals(EscapeAction.DONE_FOR_TODAY, back.settings.reminderEscape);
        assertFalse(back.settings.reminderSound);
        assertEquals(240, back.settings.dailyResetMinutes);
        assertEquals(1, back.settings.weeklyResetDay);
        assertEquals(0, back.settings.weeklyResetMinutes);
        assertEquals("2026-11-09", back.dayKey);
        assertEquals("2026-11-08", back.weekKey);
        assertEquals(data.checked(Group.DAILY), back.checked(Group.DAILY));
        assertEquals(data.checked(Group.WEEKLY), back.checked(Group.WEEKLY));
        assertEquals("2026-11-09", back.announced.get(Group.DAILY));
        assertNull(back.announced.get(Group.WEEKLY));
        assertTrue(back.reminder("hydrate").enabled);
        assertEquals(45, back.reminder("hydrate").minutes);
        assertEquals("2026-11-09", back.reminder("movement").doneDay);
        assertFalse(back.reminder("movement").repeating);
    }

    @Test
    void emptyListsRoundTrip() throws Exception {
        PlayerData back = PlayerDataCodec.read(PlayerDataCodec.write(new PlayerData()));
        assertTrue(back.checked(Group.DAILY).isEmpty());
        assertTrue(back.checked(Group.WEEKLY).isEmpty());
    }

    /** Hand-edited or damaged values go back to defaults, as the addon's ensureDatabase does. */
    @Test
    void repairsInvalidValues() throws Exception {
        String yaml = """
                schema: 1
                settings:
                  openOnLogin: "yes"
                  reminderEscape: done
                  dailyResetMinutes: 2000
                  weeklyResetDay: 9
                  weeklyResetMinutes: -5
                dayKey: 42
                daily: { prayer: true, notAHabit: true, service: true, sleep: false }
                reminders:
                  hydrate: { enabled: true, minutes: 25, repeating: maybe }
                """;
        PlayerData data = PlayerDataCodec.read(yaml);
        assertTrue(data.settings.openOnLogin);
        assertEquals(EscapeAction.CLOSE, data.settings.reminderEscape);
        assertEquals(0, data.settings.dailyResetMinutes);
        assertEquals(7, data.settings.weeklyResetDay);
        assertEquals(1439, data.settings.weeklyResetMinutes);
        assertNull(data.dayKey);
        assertEquals(java.util.Set.of("prayer"), data.checked(Group.DAILY), "unknown and wrong-list ids dropped");
        assertTrue(data.reminder("hydrate").enabled);
        assertEquals(30, data.reminder("hydrate").minutes, "25 isn't an interval");
        assertTrue(data.reminder("hydrate").repeating);
        assertFalse(data.reminder("movement").enabled);
    }

    @Test
    void notYamlIsAFailureNotDefaults() {
        assertThrows(InvalidConfigurationException.class, () -> PlayerDataCodec.read("settings: [unclosed"));
    }
}
