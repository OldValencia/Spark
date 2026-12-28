package to.sparkapp.app.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BrowserProfileMigrationTest {
    private static final String COOKIES = "EBWebView/Default/Network/Cookies";

    @TempDir
    Path directory;

    private Path previous;
    private Path current;

    @BeforeEach
    void chooseFolders() {
        previous = directory.resolve("Roaming/Spark.exe");
        current = directory.resolve("Local/OldValencia/Spark/browser");
    }

    @Test
    void firstStartMovesTheWholeProfile() throws Exception {
        write(previous.resolve(COOKIES), "mine");

        assertEquals(current, migrate());

        assertEquals("mine", Files.readString(current.resolve(COOKIES)));
        assertFalse(Files.exists(previous));
    }

    @Test
    void profileInTheNewFolderIsNeverReplaced() throws Exception {
        write(previous.resolve(COOKIES), "old");
        write(current.resolve(COOKIES), "new");

        assertEquals(current, migrate());

        assertEquals("new", Files.readString(current.resolve(COOKIES)));
        assertTrue(Files.exists(previous.resolve(COOKIES)));
    }

    @Test
    void newUserStartsInTheNewFolder() {
        assertEquals(current, migrate());
        assertFalse(Files.exists(previous));
    }

    @Test
    void failedMoveKeepsUsingTheOldFolder() throws Exception {
        write(previous.resolve(COOKIES), "mine");
        write(current.getParent(), "a file where the folder should be");

        assertEquals(previous, migrate());

        assertEquals("mine", Files.readString(previous.resolve(COOKIES)));
    }

    private Path migrate() {
        return new BrowserProfileMigration(previous, current).run();
    }

    private static void write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }
}
