package dev.xpchurch.divinedailies.ui;

import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;

/** Routes clicks and closes to Divine Dailies menus, and cancels every item move in them. */
public final class Menus implements Listener {
    private final DivineDailiesPlugin plugin;

    public Menus(DivineDailiesPlugin plugin) {
        this.plugin = plugin;
    }

    private static Menu menuOf(InventoryView view) {
        return topHolder(view) instanceof Menu menu ? menu : null;
    }

    /** The holder of the screen a player has open, or null. (Test servers may have no top inventory.) */
    public static InventoryHolder topHolder(InventoryView view) {
        Inventory top = view.getTopInventory();
        return top == null ? null : top.getHolder(false);
    }

    public static InventoryHolder topHolder(Player player) {
        return topHolder(player.getOpenInventory());
    }

    /** Re-draws the player's open Divine Dailies menu, if any, after a change. */
    public static void refresh(Player player) {
        Menu menu = menuOf(player.getOpenInventory());
        if (menu != null) menu.render();
    }

    /** Closes an open Divine Dailies menu, but not the reminder prompt (it needs an answer). */
    public static void closeMenus(Player player) {
        Menu menu = menuOf(player.getOpenInventory());
        if (menu != null && !(menu instanceof ReminderPromptMenu)) {
            player.closeInventory(InventoryCloseEvent.Reason.PLUGIN);
        }
    }

    /** Safe to pop a screen open: nothing else open, and not falling, gliding or in lava. */
    public static boolean canOpenNow(Player player) {
        if (player.isDead() || player.isGliding() || player.isInLava() || player.getFallDistance() > 0f) return false;
        InventoryType type = player.getOpenInventory().getType();
        return type == InventoryType.CRAFTING || type == InventoryType.CREATIVE;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        Menu menu = menuOf(event.getView());
        if (menu == null) return;
        event.setCancelled(true); // no item ever moves in or out of a menu
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;
        // A tap on Bedrock is a left click. Right click does the same; nothing else does anything.
        if (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) return;
        int slot = event.getSlot();
        // Next tick: opening or closing screens from inside a click event is unreliable.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (menuOf(menu.player.getOpenInventory()) == menu) menu.click(slot);
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (menuOf(event.getView()) != null) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        Menu menu = menuOf(event.getView());
        if (menu != null) menu.closed(event.getReason());
    }
}
