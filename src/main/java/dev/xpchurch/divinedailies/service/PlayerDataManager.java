package dev.xpchurch.divinedailies.service;

import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.store.PlayerDataCodec;
import dev.xpchurch.divinedailies.store.PlayerStore;
import dev.xpchurch.divinedailies.store.PlayerStore.LoadResult;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Online players' records, plus load/save bookkeeping (spec §7). A player's record is usable only
 * after their load has completed; until then {@link #get} returns null and callers defer. A
 * record that failed to load is never written, so defaults can't overwrite a damaged file.
 */
public final class PlayerDataManager {
    private static final long SAVE_DELAY_TICKS = 40; // about 2 s after the last change

    private final Plugin plugin;
    private final PlayerStore store;
    private final Logger log;

    /** Loaded on the async pre-login thread, picked up at join. */
    private final Map<UUID, LoadResult> preloaded = new ConcurrentHashMap<>();
    // Server thread only from here down.
    private final Map<UUID, PlayerData> online = new HashMap<>();
    private final Set<UUID> failed = ConcurrentHashMap.newKeySet();
    private final Map<UUID, BukkitTask> pendingSaves = new HashMap<>();

    public PlayerDataManager(Plugin plugin, PlayerStore store) {
        this.plugin = plugin;
        this.store = store;
        this.log = plugin.getLogger();
    }

    /** AsyncPlayerPreLoginEvent (not the server thread): load before the player is in the world. */
    public void preload(UUID id) {
        preloaded.put(id, store.load(id).join());
    }

    public void discardPreload(UUID id) {
        preloaded.remove(id);
    }

    /**
     * PlayerJoinEvent, or plugin enable for players already online. Calls {@code ready} on the
     * server thread once the record is usable (immediately if it was preloaded).
     */
    public void attach(Player player, Consumer<PlayerData> ready) {
        UUID id = player.getUniqueId();
        LoadResult result = preloaded.remove(id);
        if (result != null) {
            accept(player, result, ready);
            return;
        }
        store.load(id).thenAccept(loaded -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) accept(player, loaded, ready);
        }));
    }

    private void accept(Player player, LoadResult result, Consumer<PlayerData> ready) {
        UUID id = player.getUniqueId();
        switch (result) {
            case LoadResult.Loaded loaded -> {
                failed.remove(id);
                online.put(id, loaded.data());
                ready.accept(loaded.data());
            }
            case LoadResult.Failed f -> {
                failed.add(id);
                log.severe("Divine Dailies is disabled for " + player.getName() + " (" + f.reason() + ").");
            }
        }
    }

    /** The player's record, or null while it's loading (or if it failed to load). */
    public PlayerData get(Player player) {
        return online.get(player.getUniqueId());
    }

    public boolean hasFailed(Player player) {
        return failed.contains(player.getUniqueId());
    }

    /** Saves about 2 s after the last change, so a burst of clicks is one write. */
    public void markDirty(UUID id) {
        if (!online.containsKey(id) || pendingSaves.containsKey(id)) return;
        pendingSaves.put(id, Bukkit.getScheduler().runTaskLater(plugin, () -> {
            pendingSaves.remove(id);
            PlayerData data = online.get(id);
            if (data != null) store.save(id, PlayerDataCodec.write(data));
        }, SAVE_DELAY_TICKS));
    }

    /** PlayerQuitEvent: save now (queued behind any earlier IO) and forget the record. */
    public void detach(UUID id) {
        BukkitTask pending = pendingSaves.remove(id);
        if (pending != null) pending.cancel();
        PlayerData data = online.remove(id);
        failed.remove(id);
        if (data != null) store.save(id, PlayerDataCodec.write(data));
    }

    /** Plugin disable: snapshot everyone on the server thread, then wait for the writes. */
    public void saveAllAndClose() {
        pendingSaves.values().forEach(BukkitTask::cancel);
        pendingSaves.clear();
        online.forEach((id, data) -> store.save(id, PlayerDataCodec.write(data)));
        online.clear();
        store.close();
    }

    /**
     * Staff tools: runs {@code edit} on the server thread with the player's record, online or
     * off. Offline records are loaded, edited and saved straight back. {@code edit} returns
     * whether it changed anything. {@code missing} runs (on the server thread) if there's no
     * record or it can't be loaded; a missing file is not created.
     */
    public void withRecord(UUID id, java.util.function.Function<PlayerData, Boolean> edit, Runnable missing) {
        PlayerData cached = online.get(id);
        if (cached != null) {
            if (edit.apply(cached)) markDirty(id);
            return;
        }
        store.load(id).thenAccept(result -> Bukkit.getScheduler().runTask(plugin, () -> {
            // They may have joined while we loaded; then edit the live record instead, or the
            // quit save would overwrite this edit.
            PlayerData live = online.get(id);
            if (live != null) {
                if (edit.apply(live)) markDirty(id);
            } else if (result instanceof LoadResult.Loaded loaded && !loaded.isNew()) {
                if (edit.apply(loaded.data())) store.save(id, PlayerDataCodec.write(loaded.data()));
            } else {
                missing.run();
            }
        }));
    }
}
