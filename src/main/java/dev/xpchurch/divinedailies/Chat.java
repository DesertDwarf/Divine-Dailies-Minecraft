package dev.xpchurch.divinedailies;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.command.CommandSender;

/** Chat lines with the addon's green "Divine Dailies:" prefix. */
public final class Chat {
    private Chat() {}

    private static final Component PREFIX = Component.text("Divine Dailies: ", NamedTextColor.GREEN);

    public static void send(CommandSender to, String message) {
        to.sendMessage(PREFIX.append(Component.text(message, NamedTextColor.WHITE)));
    }

    public static void send(CommandSender to, Component message) {
        to.sendMessage(PREFIX.append(message));
    }

    /**
     * A link. Java players can click it; Bedrock chat has no click events, so the full URL is
     * the visible text and they can read it.
     */
    public static Component link(String url) {
        return Component.text(url, NamedTextColor.AQUA)
                .decorate(TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.openUrl(url));
    }
}
