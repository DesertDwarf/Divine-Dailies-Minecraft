package dev.xpchurch.divinedailies.ui;

import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.ui.form.Field;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Minecraft rejects a dialog input whose key isn't a valid input name (letters, digits and
 * underscores), and the window then fails to open at all. Found in game on 2026-11-15:
 * "hydrate.enabled" broke the reminders window.
 */
class ScreenFieldsTest {
    private static final Pattern VALID_KEY = Pattern.compile("[A-Za-z0-9_]+");

    private static void assertValidKeys(List<Field> fields) {
        Set<String> seen = new HashSet<>();
        for (Field field : fields) {
            assertTrue(VALID_KEY.matcher(field.key()).matches(), "invalid input name: " + field.key());
            assertTrue(seen.add(field.key()), "duplicate input name: " + field.key());
        }
    }

    @Test
    void settingsKeysAreValidInputNames() {
        assertValidKeys(Screens.settingsFields(new PlayerData(), "PT"));
    }

    @Test
    void reminderKeysAreValidInputNames() {
        assertValidKeys(Screens.reminderFields(new PlayerData(), false));
        assertValidKeys(Screens.reminderFields(new PlayerData(), true));
    }

    @Test
    void checklistKeysAreValidInputNames() {
        PlayerData data = new PlayerData();
        data.dayKey = "2026-11-15";
        data.weekKey = "2026-11-14";
        for (Group tab : Group.values()) {
            assertValidKeys(new ArrayList<>(ChecklistDialog.fields(data, tab)));
        }
    }
}
