package to.sparkapp.app.browser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Moves the browser profile of Spark 0.4.2 and older, with its sign-ins and extension data, to the new folder.
 * The move is a rename: it either happens as a whole or changes nothing.
 */
@Slf4j
@RequiredArgsConstructor
final class BrowserProfileMigration {
    private final Path previous;
    private final Path current;

    /** Returns the folder to use: the old one while it cannot be moved, so that no sign-in seems lost. */
    Path run() {
        if (Files.exists(current) || !Files.isDirectory(previous)) {
            return current;
        }

        try {
            Files.createDirectories(current.getParent());
            Files.move(previous, current, StandardCopyOption.ATOMIC_MOVE);
            log.info("Moved the browser profile from {} to {}", previous, current);

            return current;
        } catch (IOException failure) {
            // Browser processes of the last run may still hold the files; the next start tries again.
            log.warn("Could not move the browser profile from {} to {}; using the old folder", previous, current, failure);

            return previous;
        }
    }
}
