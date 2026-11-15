package dev.xpchurch.divinedailies;

import dev.xpchurch.divinedailies.model.EscapeAction;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.model.Reminders;
import dev.xpchurch.divinedailies.service.Session;
import net.kyori.adventure.text.Component;
import org.bukkit.event.inventory.InventoryCloseEvent.Reason;
import org.bukkit.inventory.InventoryHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.inventory.ChestInventoryMock;
import org.mockbukkit.mockbukkit.inventory.InventoryMock;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The Java reminder dialog (2026-11-15). MockBukkit can't draw dialogs, so a fake records each
 * time one is sent, and the test plays the client by calling the answer and exit handlers.
 * Emery B1 still holds: only the player's own close (Esc / CLOSE WINDOW) applies the Esc choice.
 */
class ReminderDialogTest {
    private ServerMock server;
    private DivineDailiesPlugin plugin;
    private PlayerMock player;
    private PlayerData data;
    private Session session;
    private final List<Integer> sent = new ArrayList<>(); // generation of each dialog sent

    @BeforeEach
    @SuppressWarnings("unchecked") // MockBukkit ServerMock.getBanList generics, not ours
    void setUp() throws InterruptedException {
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
        plugin.getConfig().set("ui.java-screens", "chest"); // the join auto-open can't draw a dialog here
        plugin.reloadAfterConfigEdit();
        player = new PlayerMock(server, "Tester", UUID.randomUUID()) {
            @Override
            public boolean isInLava() {
                return false; // MockBukkit doesn't implement it
            }
        };
        server.addPlayer(player);
        for (int i = 0; i < 200 && (data = plugin.data().get(player)) == null; i++) {
            server.getScheduler().performOneTick();
            Thread.sleep(10);
        }
        assertNotNull(data, "player record loaded");
        server.getScheduler().performTicks(60);
        player.closeInventory(Reason.PLUGIN);

        plugin.getConfig().set("ui.java-screens", "dialog");
        plugin.reloadAfterConfigEdit();
        plugin.reminders().setDialogSender((pl, p, d, s, generation) -> sent.add(generation));
        session = plugin.activity().session(player);
        data.reminder("hydrate").enabled = true;
        data.reminder("movement").enabled = true;
        data.settings.reminderEscape = EscapeAction.DONE_FOR_TODAY; // the most damaging Esc choice
    }

    @AfterEach
    void tearDown() {
        if (MockBukkit.isMocked()) MockBukkit.unmock();
    }

    private int showHydrate() {
        plugin.reminders().show(player, data, List.of(Reminders.find("hydrate")), false);
        assertTrue(session.promptDialogOpen);
        return sent.getLast();
    }

    private void assertNothingChanged() {
        assertFalse(data.isChecked(Group.DAILY, "hydrate"));
        assertNull(data.reminder("hydrate").doneDay);
        assertNull(data.announced.get(Group.DAILY));
    }

    @Test
    void escAppliesTheEscChoice() {
        int generation = showHydrate();
        plugin.reminders().dialogExit(player, generation);
        assertTrue(data.isChecked(Group.DAILY, "hydrate"));
        assertEquals(data.dayKey, data.reminder("hydrate").doneDay);
        assertFalse(session.promptDialogOpen);
    }

    @Test
    void anotherScreenPushingTheDialogAsideChangesNothing() {
        int generation = showHydrate();
        player.openInventory(server.createInventory(null, 27, Component.text("another plugin's chest")));
        plugin.reminders().tick();
        assertFalse(session.promptDialogOpen);
        assertTrue(session.shown.isEmpty(), "rows come back later, when the player can see them");
        plugin.reminders().dialogExit(player, generation); // a late Esc from that copy
        assertNothingChanged();
    }

    @Test
    void dyingChangesNothing() {
        int generation = showHydrate();
        player.setHealth(0);
        plugin.reminders().tick();
        plugin.reminders().dialogExit(player, generation);
        assertNothingChanged();
    }

    @Test
    void answersFromAnOlderCopyAreIgnored() {
        int first = showHydrate();
        plugin.reminders().show(player, data, List.of(Reminders.find("movement")), false); // re-sent with both rows
        int second = sent.getLast();
        assertNotEquals(first, second);
        plugin.reminders().dialogExit(player, first);
        plugin.reminders().dialogAnswer(player, first, "hydrate", EscapeAction.DONE_FOR_TODAY);
        assertNothingChanged();
        assertTrue(session.promptDialogOpen);
        assertEquals(List.of("hydrate", "movement"), session.shown);
    }

    @Test
    void answeringOneRowResendsTheRest() {
        plugin.reminders().show(player, data, List.of(Reminders.find("hydrate"), Reminders.find("movement")), false);
        int generation = sent.getLast();
        plugin.reminders().dialogAnswer(player, generation, "hydrate", EscapeAction.SNOOZE);
        assertEquals(2, sent.size(), "re-sent with the remaining row");
        assertEquals(List.of("movement"), session.shown);
        assertNothingChanged(); // snooze isn't the Esc choice
        plugin.reminders().dialogAnswer(player, sent.getLast(), "movement", EscapeAction.CLOSE);
        assertEquals(2, sent.size(), "nothing left, nothing re-sent");
        assertFalse(session.promptDialogOpen);
    }

    @Test
    void testReminderChangesNothing() {
        plugin.reminders().showTest(player, data);
        int generation = sent.getLast();
        plugin.reminders().dialogAnswer(player, generation, "hydrate", EscapeAction.DONE_FOR_TODAY);
        plugin.reminders().dialogExit(player, sent.getLast());
        assertNothingChanged();
        assertFalse(data.isChecked(Group.DAILY, "movement"));
    }

    @Test
    void dueRemindersWaitWhileAnotherDivineDailiesWindowIsOpen() {
        session.otherDialogOpenSince = System.currentTimeMillis();
        session.nextDue.put("hydrate", 0L);
        plugin.reminders().tick();
        assertTrue(sent.isEmpty(), "it would have replaced the open window");
        session.otherDialogOpenSince = 0;
        plugin.reminders().tick();
        assertEquals(1, sent.size());
    }
}
