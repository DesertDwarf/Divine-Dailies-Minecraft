package dev.xpchurch.divinedailies.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Menu icons. The name carries all the meaning (Bedrock shows lore less clearly). */
final class Items {
    private Items() {}

    static final TextColor LIME = NamedTextColor.GREEN;
    static final TextColor MUTED = NamedTextColor.GRAY;

    static ItemStack icon(Material material, String name, TextColor color, String... lore) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(plain(name, color).decorate(TextDecoration.BOLD));
            List<Component> lines = new ArrayList<>();
            for (String line : lore) lines.add(plain(line, NamedTextColor.GRAY));
            meta.lore(lines);
            meta.addItemFlags(ItemFlag.values());
        });
        return item;
    }

    static ItemStack button(Material material, String name, String... lore) {
        return icon(material, name, LIME, lore);
    }

    static ItemStack label(Material material, String name, String... lore) {
        return icon(material, name, NamedTextColor.WHITE, lore);
    }

    /** "[ON]  Label" / "[OFF]  Label", as on the addon's settings tab. */
    static ItemStack toggle(boolean on, String label, String... lore) {
        return icon(on ? Material.LIME_DYE : Material.GRAY_DYE, (on ? "[ON]  " : "[OFF]  ") + label,
                on ? LIME : NamedTextColor.WHITE, lore);
    }

    /** A greyed-out setting while its reminder is off. */
    static ItemStack disabled(String name) {
        return icon(Material.LIGHT_GRAY_STAINED_GLASS_PANE, name + " (off)", MUTED);
    }

    static ItemStack filler() {
        ItemStack item = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        item.editMeta(meta -> {
            meta.displayName(Component.text(" "));
            meta.setHideTooltip(true);
        });
        return item;
    }

    private static Component plain(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
