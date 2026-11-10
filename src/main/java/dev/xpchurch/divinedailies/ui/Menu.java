package dev.xpchurch.divinedailies.ui;

import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import dev.xpchurch.divinedailies.model.PlayerData;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * A Divine Dailies chest menu (spec §6). Identified by this holder, never by title. Bedrock-safe:
 * one tap per action, all meaning in item names, at most 6 rows. Menus re-draw in place on any
 * change; they're never closed and reopened to refresh.
 */
public abstract class Menu implements InventoryHolder {
    protected final DivineDailiesPlugin plugin;
    protected final Player player;
    private final Inventory inventory;
    private final Map<Integer, Runnable> actions = new HashMap<>();

    @SuppressWarnings("this-escape") // The holder must be passed to createInventory; it's only stored there.
    protected Menu(DivineDailiesPlugin plugin, Player player, int rows, Component title) {
        this.plugin = plugin;
        this.player = player;
        this.inventory = Bukkit.createInventory(this, rows * 9, title);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public void open() {
        if (render()) player.openInventory(inventory);
    }

    /** Re-draws the menu in place. Returns false (and closes it) if the record isn't loaded. */
    public final boolean render() {
        PlayerData data = plugin.data().get(player);
        if (data == null) {
            if (inventory.getViewers().contains(player)) player.closeInventory(InventoryCloseEvent.Reason.PLUGIN);
            return false;
        }
        inventory.clear();
        actions.clear();
        draw(data);
        return true;
    }

    protected abstract void draw(PlayerData data);

    protected void set(int slot, ItemStack item, Runnable action) {
        inventory.setItem(slot, item);
        if (action != null) actions.put(slot, action);
        else actions.remove(slot);
    }

    protected void set(int slot, ItemStack item) {
        set(slot, item, null);
    }

    void click(int slot) {
        Runnable action = actions.get(slot);
        if (action != null) action.run();
    }

    /** Called for every close, with Paper's reason. Most menus don't care. */
    void closed(InventoryCloseEvent.Reason reason) {}

    /** The record for actions; menus only run while it's loaded. */
    protected PlayerData data() {
        return plugin.data().get(player);
    }

    protected void close() {
        player.closeInventory(InventoryCloseEvent.Reason.PLUGIN);
    }
}
