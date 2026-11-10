package dev.xpchurch.divinedailies.ui.bedrock;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.floodgate.api.FloodgateApi;

import java.util.List;
import java.util.UUID;
import java.util.function.IntConsumer;

/** Floodgate/Cumulus forms. Only constructed when Floodgate is enabled (see BedrockSupport). */
final class FloodgateForms implements BedrockSupport {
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

    private void onServerThread(UUID id, Runnable action) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.isOnline()) action.run();
        });
    }
}
