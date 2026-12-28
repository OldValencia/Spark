package to.sparkapp.app.config;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Comparator;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import to.sparkapp.app.extensions.ExtensionRelocation;

/**
 * Copies the settings of Spark 0.4.1 and older from Documents on the first start that uses the new folder.
 * The old folder stays as a backup; nothing uses it afterwards.
 */
@Slf4j
@RequiredArgsConstructor
final class SettingsFolderMigration {
    private static final String LOCK_FILE = "migration.lock";
    private static final String STAGING_SUFFIX = ".migrating";
    /** They belong to a running process; an older Spark may still hold them. */
    private static final Set<String> PROCESS_FILES = Set.of(LOCK_FILE, "instance.lock", "lock.port");

    private final Path previous;
    private final Path current;

    private boolean copied;
    private Exception failure;

    /**
     * Returns the folder to use. After a failed copy it is the old one, so that no settings seem lost and
     * the next start tries again.
     */
    Path run() {
        if (Files.exists(current) || !Files.isDirectory(previous)) {
            return current;
        }

        try {
            copyOnce();
            return current;
        } catch (IOException | RuntimeException error) {
            failure = error;
            return previous;
        }
    }

    /** The folder is chosen before the log file can be opened, so the outcome is logged separately. */
    void logOutcome() {
        if (failure != null) {
            log.error("Could not copy the settings from {} to {}; using the old folder", previous, current, failure);
        } else if (copied) {
            log.info("Copied the settings from {} to {}", previous, current);
        }
    }

    /** A second Spark started meanwhile waits for the lock and then finds the copy ready. */
    private void copyOnce() throws IOException {
        try (var channel = FileChannel.open(previous.resolve(LOCK_FILE),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             var ignored = channel.lock()) {
            if (!Files.exists(current)) {
                copyThroughStaging();
                copied = true;
            }
        }
    }

    /** The new folder appears only when it is complete, even if Spark is stopped halfway. */
    private void copyThroughStaging() throws IOException {
        var staging = current.resolveSibling(current.getFileName() + STAGING_SUFFIX);
        deleteTree(staging);

        try {
            copyTree(previous.toRealPath(), staging);
            new ExtensionRelocation(previous.resolve("extensions"), staging.resolve("extensions")).prepare();
            Files.move(staging, current);
        } catch (IOException | RuntimeException error) {
            discard(staging, error);
            throw error;
        }
    }

    private static void copyTree(Path source, Path target) throws IOException {
        Files.createDirectories(target);

        try (var paths = Files.walk(source)) {
            for (var path : (Iterable<Path>) paths::iterator) {
                var relative = source.relativize(path);

                if (Files.isDirectory(path)) {
                    Files.createDirectories(target.resolve(relative));
                } else if (!PROCESS_FILES.contains(relative.toString())) {
                    // Extension fingerprints include modification times.
                    Files.copy(path, target.resolve(relative), StandardCopyOption.COPY_ATTRIBUTES);
                }
            }
        }
    }

    private static void discard(Path staging, Exception cause) {
        try {
            deleteTree(staging);
        } catch (IOException | RuntimeException error) {
            cause.addSuppressed(error);
        }
    }

    private static void deleteTree(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }

        try (var paths = Files.walk(directory)) {
            for (var path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }
}
