package dev.xpchurch.divinedailies.ui.bedrock;

import dev.xpchurch.divinedailies.ui.form.Field;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Bedrock-only screens via Floodgate forms. Without Floodgate everyone gets chest menus (which
 * Geyser already translates), so every caller must work when {@link #isBedrock} is false.
 * Floodgate classes live only in {@link FloodgateForms}, which is loaded only when Floodgate is
 * enabled, so a server without it never sees a NoClassDefFoundError.
 */
public interface BedrockSupport {
    boolean isBedrock(Player player);

    /**
     * Shows a button list. Handlers run on the server thread. {@code onPick} gets the index of
     * the clicked button. {@code onDismissed} runs only when the player closed the form while
     * still online (a disconnect changes nothing, Emery B1).
     */
    void showButtons(Player player, String title, String content, List<String> buttons,
                     IntConsumer onPick, Runnable onDismissed);

    /**
     * Shows a settings-style form (toggles, dropdowns, text boxes). Bedrock sends values only
     * when the player presses Submit; closing with X sends nothing, so {@code onSubmit} doesn't
     * run and nothing changes. That's a Bedrock limit the server can't work around.
     */
    void showForm(Player player, String title, String body, List<Field> fields, Consumer<Field.Values> onSubmit);

    static BedrockSupport create(Plugin plugin) {
        if (Bukkit.getPluginManager().isPluginEnabled("floodgate")) {
            try {
                return new FloodgateForms(plugin);
            } catch (LinkageError e) {
                plugin.getLogger().warning("Floodgate is installed but its API didn't load (" + e
                        + "); Bedrock players get chest menus.");
            }
        }
        return None.INSTANCE;
    }

    enum None implements BedrockSupport {
        INSTANCE;

        @Override
        public boolean isBedrock(Player player) {
            return false;
        }

        @Override
        public void showButtons(Player player, String title, String content, List<String> buttons,
                                IntConsumer onPick, Runnable onDismissed) {
            throw new IllegalStateException("No Floodgate");
        }

        @Override
        public void showForm(Player player, String title, String body, List<Field> fields, Consumer<Field.Values> onSubmit) {
            throw new IllegalStateException("No Floodgate");
        }
    }
}
