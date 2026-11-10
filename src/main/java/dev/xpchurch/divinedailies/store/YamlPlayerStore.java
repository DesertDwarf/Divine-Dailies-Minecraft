package dev.xpchurch.divinedailies.store;

import dev.xpchurch.divinedailies.model.PlayerData;
import org.bukkit.configuration.InvalidConfigurationException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/** plugins/DivineDailies/players/&lt;uuid&gt;.yml, read and written on one background thread. */
public final class YamlPlayerStore implements PlayerStore {
    private final Path folder;
    private final Logger log;
    // One thread: keeps a player's load and saves in order, and file IO off the server thread.
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "DivineDailies-IO");
        thread.setDaemon(true);
        return thread;
    });

    public YamlPlayerStore(Path folder, Logger log) {
        this.folder = folder;
        this.log = log;
    }

    private Path file(UUID id) {
        return folder.resolve(id + ".yml");
    }

    @Override
    public CompletableFuture<LoadResult> load(UUID id) {
        return CompletableFuture.supplyAsync(() -> {
            Path path = file(id);
            String text;
            try {
                text = Files.readString(path, StandardCharsets.UTF_8);
            } catch (NoSuchFileException e) {
                return new LoadResult.Loaded(new PlayerData(), true);
            } catch (IOException e) {
                log.log(Level.SEVERE, "Couldn't read " + path, e);
                return new LoadResult.Failed("couldn't read " + path.getFileName());
            }
            try {
                return new LoadResult.Loaded(PlayerDataCodec.read(text), false);
            } catch (InvalidConfigurationException e) {
                log.severe("Couldn't parse " + path + " (" + e.getMessage() + "). It won't be overwritten; "
                        + "fix or remove it, then the player rejoins.");
                return new LoadResult.Failed("damaged file " + path.getFileName());
            }
        }, io);
    }

    @Override
    public CompletableFuture<Void> save(UUID id, String snapshot) {
        return CompletableFuture.runAsync(() -> {
            Path path = file(id);
            try {
                Files.createDirectories(folder);
                Path temp = folder.resolve(id + ".yml.tmp");
                Files.writeString(temp, snapshot, StandardCharsets.UTF_8);
                try {
                    Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                log.log(Level.SEVERE, "Couldn't save " + path, e);
            }
        }, io);
    }

    @Override
    public void close() {
        io.shutdown();
        try {
            if (!io.awaitTermination(10, TimeUnit.SECONDS)) log.warning("Gave up waiting for saves to finish.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
