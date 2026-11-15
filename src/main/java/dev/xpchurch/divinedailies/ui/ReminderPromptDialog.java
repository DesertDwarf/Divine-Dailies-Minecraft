package dev.xpchurch.divinedailies.ui;

import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import dev.xpchurch.divinedailies.model.EscapeAction;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.model.Reminders;
import dev.xpchurch.divinedailies.service.ReminderService;
import dev.xpchurch.divinedailies.service.Session;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The Java reminder pop-up as a Dialog (Ric, 2026-11-15, for consistency with the other
 * screens). One row of three buttons per due reminder. Esc and the close button are the
 * player's own close, so the Esc choice applies; anything else that closes it sends the server
 * nothing and changes nothing (Emery B1). The logic lives in ReminderService; this only draws.
 */
public final class ReminderPromptDialog {
    private ReminderPromptDialog() {}

    // Long enough for a pop-up left open while the player is away from the keyboard.
    private static final Duration CALLBACK_LIFETIME = Duration.ofHours(24);

    public static void send(DivineDailiesPlugin plugin, Player player, PlayerData data, Session session, int generation) {
        ReminderService service = plugin.reminders();
        UUID id = player.getUniqueId();

        TextComponent.Builder body = Component.text();
        for (String key : session.shown) {
            Reminders.ReminderDef def = Reminders.find(key);
            body.append(Component.text(def.name() + ": ", NamedTextColor.GREEN, TextDecoration.BOLD))
                    .append(Component.text(def.message(), NamedTextColor.WHITE)).appendNewline();
        }
        body.appendNewline().append(Component.text(session.previewing
                ? "Test reminder: answers change nothing."
                : "Closing this window will: " + data.settings.reminderEscape.label, NamedTextColor.GRAY));

        List<ActionButton> buttons = new ArrayList<>();
        for (String key : session.shown) {
            String name = Reminders.find(key).name();
            for (EscapeAction action : EscapeAction.values()) {
                buttons.add(button(plugin, id, name + ": " + action.label,
                        p -> service.dialogAnswer(p, generation, key, action)));
            }
        }
        ActionButton exit = button(plugin, id, "CLOSE WINDOW", p -> service.dialogExit(p, generation));

        Dialog dialog = Dialog.create(factory -> factory.empty()
                .base(DialogBase.builder(Component.text("DIVINE DAILIES REMINDER", NamedTextColor.GREEN, TextDecoration.BOLD))
                        .canCloseWithEscape(true)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .body(List.of(DialogBody.plainMessage(body.build(), 300)))
                        .build())
                .type(DialogType.multiAction(buttons).exitAction(exit).columns(3).build()));
        player.showDialog(dialog);
    }

    private static ActionButton button(Plugin plugin, UUID id, String label, Consumer<Player> onClick) {
        ClickCallback.Options options = ClickCallback.Options.builder().uses(1).lifetime(CALLBACK_LIFETIME).build();
        DialogAction action = DialogAction.customClick((view, audience) -> {
            Runnable run = () -> {
                Player player = Bukkit.getPlayer(id);
                if (player != null) onClick.accept(player);
            };
            if (Bukkit.isPrimaryThread()) run.run();
            else Bukkit.getScheduler().runTask(plugin, run);
        }, options);
        return ActionButton.builder(Component.text(label, NamedTextColor.GREEN)).width(190).action(action).build();
    }
}
