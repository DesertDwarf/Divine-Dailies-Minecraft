package dev.xpchurch.divinedailies.ui.bedrock;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.List;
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
    }
}
