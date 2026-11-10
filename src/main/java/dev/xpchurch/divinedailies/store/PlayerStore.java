package dev.xpchurch.divinedailies.store;

import dev.xpchurch.divinedailies.model.PlayerData;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Where player records live. Flat files today; the interface stays so a database later is cheap.
 * Loads and saves for the same store run in submission order, so a quick rejoin can't read a
 * file before the quit's save has finished.
 */
public interface PlayerStore {
    /** The outcome of a load. A failed load must never be replaced by defaults on disk. */
    sealed interface LoadResult {
        record Loaded(PlayerData data, boolean isNew) implements LoadResult {}
        record Failed(String reason) implements LoadResult {}
    }

    CompletableFuture<LoadResult> load(UUID id);

    /** Writes an already-serialized snapshot (taken on the server thread). */
    CompletableFuture<Void> save(UUID id, String snapshot);

    /** Waits for queued work, then stops. Called on disable. */
    void close();
}
