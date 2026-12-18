package me.tecnio.ahm.alert;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Keeps one file per player in the plugin's logs folder, one "check count" pair per line,
 * ordered from the least to the most recently flagged. All file work runs on one thread.
 */
public final class LogManager {

    // Also stops names from pointing outside the logs folder.
    private static final Pattern NAME = Pattern.compile("\\w{1,16}");

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final File folder;
    private final Logger logger;

    public LogManager(final File dataFolder, final Logger logger) {
        this.folder = new File(dataFolder, "logs");
        this.logger = logger;
    }

    public void record(final String player, final String check) {
        update(player, log -> {
            // Removing first moves the check to the end of the list.
            final Integer count = log.entries.remove(check);
            log.entries.put(check, count == null ? 1 : count + 1);
        });
    }

    public void recordPunishment(final String player) {
        update(player, log -> log.punishments++);
    }

    private void update(final String player, final Consumer<Log> change) {
        if (!NAME.matcher(player).matches()) return;

        this.executor.execute(() -> {
            try {
                final File file = file(player);
                final Log log = load(file);

                change.accept(log);

                final StringBuilder text = new StringBuilder("#punishments ").append(log.punishments).append('\n');
                log.entries.forEach((name, total) -> text.append(name).append(' ').append(total).append('\n'));

                Files.createDirectories(this.folder.toPath());
                Files.write(file.toPath(), text.toString().getBytes(StandardCharsets.UTF_8));
            } catch (final IOException | RuntimeException e) {
                this.logger.warning("Could not save the log of " + player + ": " + e.getMessage());
            }
        });
    }

    /** Names of players that have a log, for tab completion. */
    public java.util.List<String> names() {
        final File[] files = this.folder.listFiles((dir, name) -> name.endsWith(".log"));
        final java.util.List<String> names = new java.util.ArrayList<>();

        if (files != null) {
            for (final File file : files) names.add(file.getName().substring(0, file.getName().length() - 4));
        }

        return names;
    }

    /** The callback runs on the log thread. */
    public void read(final String player, final Consumer<Log> callback) {
        this.executor.execute(() -> {
            try {
                callback.accept(NAME.matcher(player).matches() ? load(file(player)) : new Log());
            } catch (final IOException | RuntimeException e) {
                this.logger.warning("Could not read the log of " + player + ": " + e.getMessage());
            }
        });
    }

    /** Deletes every log. The callback gets the number of files removed, on the log thread. */
    public void reset(final Consumer<Integer> callback) {
        this.executor.execute(() -> {
            final File[] files = this.folder.listFiles((dir, name) -> name.endsWith(".log"));
            int deleted = 0;

            if (files != null) {
                for (final File file : files) {
                    if (file.delete()) deleted++;
                }
            }

            callback.accept(deleted);
        });
    }

    // Finishes pending writes before the plugin unloads.
    public void shutdown() {
        this.executor.shutdown();

        try {
            this.executor.awaitTermination(5, TimeUnit.SECONDS);
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private File file(final String player) {
        return new File(this.folder, player.toLowerCase(java.util.Locale.ROOT) + ".log");
    }

    private Log load(final File file) throws IOException {
        final Log log = new Log();
        if (!file.exists()) return log;

        for (final String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
            final String[] parts = line.trim().split(" ");
            if (parts.length != 2) continue;

            if (parts[0].equals("#punishments")) log.punishments = Integer.parseInt(parts[1]);
            else log.entries.put(parts[0], Integer.parseInt(parts[1]));
        }

        return log;
    }

    /** One player's log. Entries run from the least to the most recently flagged check. */
    public static final class Log {

        public final Map<String, Integer> entries = new LinkedHashMap<>();
        public int punishments;
    }
}
