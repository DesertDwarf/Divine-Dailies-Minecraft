package dev.xpchurch.divinedailies.ui.form;

import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Draws a list of {@link Field}s as a Java Dialog. Every way out, each button and Esc (the
 * dialog's exit action), first hands the submitted values to {@code apply}: closing keeps the
 * changes (Ric, 2026-11-15). One dialog applies at most once.
 */
public final class FormDialog {
    private FormDialog() {}

    private static final Duration CALLBACK_LIFETIME = Duration.ofHours(2);

    /** A button: after the values are applied, {@code then} runs (null = just close). */
    public record Button(String label, Consumer<Player> then) {}

    public static void open(DivineDailiesPlugin plugin, Player player, String title, Component body, List<Field> fields,
                            BiConsumer<Player, Field.Values> apply, List<Button> buttons) {
        List<DialogInput> inputs = new ArrayList<>();
        for (Field field : fields) inputs.add(input(field));

        UUID id = player.getUniqueId();
        AtomicBoolean applied = new AtomicBoolean();
        List<ActionButton> actions = new ArrayList<>();
        for (Button button : buttons) actions.add(action(plugin, id, applied, fields, apply, button));
        ActionButton exit = action(plugin, id, applied, fields, apply, new Button("CLOSE", null));

        Dialog dialog = Dialog.create(factory -> factory.empty()
                .base(DialogBase.builder(Component.text(title, NamedTextColor.GREEN, TextDecoration.BOLD))
                        .canCloseWithEscape(true)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .body(List.of(DialogBody.plainMessage(body, 300)))
                        .inputs(inputs)
                        .build())
                .type(DialogType.multiAction(actions).exitAction(exit).columns(2).build()));
        // Reminders wait while it's open (they'd replace it otherwise).
        plugin.activity().session(player).otherDialogOpenSince = System.currentTimeMillis();
        player.showDialog(dialog);
    }

    private static DialogInput input(Field field) {
        return switch (field) {
            case Field.Toggle t -> DialogInput.bool(t.key(), t.label()).initial(t.initial()).build();
            case Field.Choice c -> {
                List<SingleOptionDialogInput.OptionEntry> entries = new ArrayList<>();
                for (int i = 0; i < c.options().size(); i++) {
                    entries.add(SingleOptionDialogInput.OptionEntry.create(String.valueOf(i),
                            Component.text(c.options().get(i)), i == c.initial()));
                }
                yield DialogInput.singleOption(c.key(), c.label(), entries).width(260).build();
            }
            case Field.Text t -> DialogInput.text(t.key(), t.label()).initial(t.initial()).maxLength(20).build();
        };
    }

    private static Field.Values read(DialogResponseView view, List<Field> fields) {
        Map<String, Object> values = new HashMap<>();
        for (Field field : fields) {
            Object value = switch (field) {
                case Field.Toggle t -> view.getBoolean(t.key());
                case Field.Choice c -> parseIndex(view.getText(c.key()), c.options().size());
                case Field.Text t -> view.getText(t.key());
            };
            if (value != null) values.put(field.key(), value);
        }
        return new Field.Values(values);
    }

    private static Integer parseIndex(String id, int size) {
        if (id == null) return null;
        try {
            int index = Integer.parseInt(id);
            return index >= 0 && index < size ? index : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static ActionButton action(DivineDailiesPlugin plugin, UUID id, AtomicBoolean applied, List<Field> fields,
                                       BiConsumer<Player, Field.Values> apply, Button button) {
        ClickCallback.Options options = ClickCallback.Options.builder().uses(1).lifetime(CALLBACK_LIFETIME).build();
        DialogAction act = DialogAction.customClick((view, audience) -> {
            Field.Values values = read(view, fields);
            Runnable run = () -> {
                Player player = Bukkit.getPlayer(id);
                if (player == null || applied.getAndSet(true)) return;
                plugin.activity().session(player).otherDialogOpenSince = 0; // the button closed it
                apply.accept(player, values);
                if (button.then() != null) button.then().accept(player);
            };
            if (Bukkit.isPrimaryThread()) run.run();
            else Bukkit.getScheduler().runTask(plugin, run);
        }, options);
        return ActionButton.builder(Component.text(button.label(), NamedTextColor.GREEN)).width(140).action(act).build();
    }
}
