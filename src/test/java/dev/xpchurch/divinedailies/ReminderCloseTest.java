package dev.xpchurch.divinedailies;

import dev.xpchurch.divinedailies.model.EscapeAction;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.model.Reminders;
import dev.xpchurch.divinedailies.ui.Menus;
import dev.xpchurch.divinedailies.ui.ReminderPromptMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.event.inventory.InventoryCloseEvent.Reason;
import org.bukkit.inventory.InventoryHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.inventory.ChestInventoryMock;
import org.mockbukkit.mockbukkit.inventory.InventoryMock;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Emery's blocking review item B1: only a close the player makes may run the Esc action. Any
 * other close (disconnect, death, teleport, another screen...) must change nothing.
 */
class ReminderCloseTest {
    private ServerMock server;
    private DivineDailiesPlugin plugin;
    private PlayerMock player;
    private PlayerData data;

    @BeforeEach
    @SuppressWarnings("unchecked") // MockBukkit ServerMock.getBanList generics, not ours
    void setUp() throws InterruptedException {
        // MockBukkit doesn't implement Paper's getHolder(false), which the plugin uses (it skips
        // block-state snapshots). Our menus' inventories answer it the same way as getHolder().
        server = MockBukkit.mock(new ServerMock() {
            @Override
            public InventoryMock createInventory(InventoryHolder owner, int size, Component title) {
                return new ChestInventoryMock(owner, size) {
                    @Override
                    public InventoryHolder getHolder(boolean useSnapshot) {
                        return getHolder();
                    }
                };
            }
        });
        plugin = MockBukkit.load(DivineDailiesPlugin.class);
        // MockBukkit can't build Java Dialogs; these tests are about the reminder prompt, so the
        // join auto-open uses the chest checklist.
        plugin.getConfig().set("ui.java-screens", "chest");
        plugin.reloadAfterConfigEdit();
        player = new PlayerMock(server, "Tester", UUID.randomUUID()) {
            @Override
            public boolean isInLava() {
                return false; // MockBukkit doesn't implement it
            }
        };
        server.addPlayer(player);
        // The record loads on the plugin's IO thread, then lands on the next server tick.
        for (int i = 0; i < 200 && (data = plugin.data().get(player)) == null; i++) {
            server.getScheduler().performOneTick();
            Thread.sleep(10);
        }
        assertNotNull(data, "player record loaded");
        data.reminder("hydrate").enabled = true;
        data.settings.reminderEscape = EscapeAction.DONE_FOR_TODAY; // the most damaging Esc choice
        server.getScheduler().performTicks(60); // past the join auto-open; nothing should be open
        player.closeInventory(Reason.PLUGIN);
    }

    @AfterEach
    void tearDown() {
        if (MockBukkit.isMocked()) MockBukkit.unmock();
    }

    private void showHydrate() {
        plugin.reminders().show(player, data, List.of(Reminders.find("hydrate")), false);
        assertInstanceOf(ReminderPromptMenu.class, Menus.topHolder(player));
    }

    @ParameterizedTest
    @EnumSource(value = Reason.class, names = "PLAYER", mode = EnumSource.Mode.EXCLUDE)
    void otherClosesChangeNothing(Reason reason) {
        showHydrate();
        player.closeInventory(reason);
        assertFalse(data.isChecked(Group.DAILY, "hydrate"), reason + " must not check the habit off");
        assertNull(data.reminder("hydrate").doneDay, reason + " must not mark done for today");
        assertNull(data.announced.get(Group.DAILY));
    }

    @Test
    void aPlayerCloseAppliesTheEscChoice() {
        showHydrate();
        player.closeInventory(Reason.PLAYER);
        assertTrue(data.isChecked(Group.DAILY, "hydrate"));
        assertEquals(data.dayKey, data.reminder("hydrate").doneDay);
    }

    @Test
    void answeringTheLastRowClosesWithoutAnotherEsc() {
        showHydrate();
        plugin.reminders().answerRow(player, "hydrate", EscapeAction.SNOOZE);
        assertFalse(Menus.topHolder(player) instanceof ReminderPromptMenu, "prompt closed after the last answer");
        assertFalse(data.isChecked(Group.DAILY, "hydrate"), "snooze, not the DONE FOR TODAY Esc choice");
        assertNull(data.reminder("hydrate").doneDay);
    }

    @Test
    void testReminderChangesNothingHoweverItCloses() {
        plugin.reminders().showTest(player, data);
        plugin.reminders().answerRow(player, "hydrate", EscapeAction.DONE_FOR_TODAY);
        player.closeInventory(Reason.PLAYER);
        assertFalse(data.isChecked(Group.DAILY, "hydrate"));
        assertFalse(data.isChecked(Group.DAILY, "movement"));
        assertNull(data.reminder("hydrate").doneDay);
    }
}
