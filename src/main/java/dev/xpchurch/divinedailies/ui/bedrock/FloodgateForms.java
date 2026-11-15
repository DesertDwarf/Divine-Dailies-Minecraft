package dev.xpchurch.divinedailies.ui.bedrock;

import dev.xpchurch.divinedailies.ui.form.Field;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.floodgate.api.FloodgateApi;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Floodgate/Cumulus forms. Only constructed when Floodgate is enabled (see BedrockSupport). */
final class FloodgateForms implements BedrockSupport {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    private final Plugin plugin;
    private final FloodgateApi api;

    FloodgateForms(Plugin plugin) {
        this.plugin = plugin;
        this.api = FloodgateApi.getInstance();
    }

    @Override
    public boolean isBedrock(Player player) {
        return api.isFloodgatePlayer(player.getUniqueId());
    }

    @Override
    public void showButtons(Player player, String title, String content, List<String> buttons,
                            IntConsumer onPick, Runnable onDismissed) {
        UUID id = player.getUniqueId();
        SimpleForm.Builder form = SimpleForm.builder().title(title).content(content);
        for (String button : buttons) form.button(button);
        // Form results arrive on a network thread: hop to the server thread, and act only if
        // the player is still here (we can't tell a disconnect from a dismissal otherwise).
        form.validResultHandler(response -> onServerThread(id, () -> onPick.accept(response.clickedButtonId())));
        form.closedOrInvalidResultHandler(() -> onServerThread(id, onDismissed));
        api.sendForm(id, form.build());
    }

    @Override
    public void showForm(Player player, String title, String body, List<Field> fields, Consumer<Field.Values> onSubmit) {
        UUID id = player.getUniqueId();
        CustomForm.Builder form = CustomForm.builder().title(title).label(body);
        for (Field field : fields) {
            String label = LEGACY.serialize(field.label()); // Bedrock forms understand § colors
            switch (field) {
                case Field.Toggle t -> form.toggle(label, t.initial());
                case Field.Choice c -> form.dropdown(label, c.options(), c.initial());
                case Field.Text t -> form.input(label, t.example(), t.initial());
            }
        }
        form.validResultHandler(response -> {
            response.includeLabels(false);
            Map<String, Object> values = new HashMap<>();
            for (Field field : fields) {
                switch (field) {
                    case Field.Toggle t -> values.put(t.key(), response.asToggle());
                    case Field.Choice c -> values.put(c.key(), response.asDropdown());
                    case Field.Text t -> values.put(t.key(), response.asInput());
                }
            }
            onServerThread(id, () -> onSubmit.accept(new Field.Values(values)));
        });
        api.sendForm(id, form.build());
    }

    private void onServerThread(UUID id, Runnable action) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.isOnline()) action.run();
        });
    }
}
