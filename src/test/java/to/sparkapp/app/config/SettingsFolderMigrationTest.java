package to.sparkapp.app.config;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsFolderMigrationTest {
    private static final FileTime MODIFIED = FileTime.fromMillis(1_700_000_000_000L);

    @TempDir
    Path directory;

    private Path previous;
    private Path current;

    @BeforeEach
    void createFolders() {
        previous = directory.resolve("Documents/Spark");
        current = directory.resolve("Local/OldValencia/Spark");
    }

    @Test
    void firstStartCopiesTheOldSettingsAndKeepsThem() throws Exception {
        write(previous.resolve("app-config.json"), "mine");
        var manifest = write(previous.resolve("extensions/one/manifest.json"), "{}");
        Files.setLastModifiedTime(manifest, MODIFIED);
        write(previous.resolve("instance.lock"), "");
        write(previous.resolve("lock.port"), "50000");

        assertEquals(current, migrate());

        assertEquals("mine", Files.readString(current.resolve("app-config.json")));
        assertEquals(MODIFIED, Files.getLastModifiedTime(current.resolve("extensions/one/manifest.json")));
        assertFalse(Files.exists(current.resolve("instance.lock")));
        assertFalse(Files.exists(current.resolve("lock.port")));
        assertFalse(Files.exists(current.resolve("migration.lock")));
        assertTrue(Files.exists(previous.resolve("app-config.json")));
    }

    @Test
    void copiedExtensionsAreInstalledFromTheNewFolderWithTheirEnabledState() throws Exception {
        var index = "extensions/.spark-index.json";
        var original = """
                {"one":{"id":"old-id","fingerprint":"meta:1","enabled":false,"removed":false}}""";
        write(previous.resolve(index), original);

        assertEquals(current, migrate());

        var state = new ObjectMapper().readTree(current.resolve(index).toFile()).path("one");
        assertTrue(state.path("id").isNull());
        assertFalse(state.path("enabled").asBoolean(true));
        assertEquals(original, Files.readString(previous.resolve(index)));
    }

    @Test
    void settingsInTheNewFolderAreNeverReplaced() throws Exception {
        write(previous.resolve("app-config.json"), "old");
        write(current.resolve("app-config.json"), "new");

        assertEquals(current, migrate());

        assertEquals("new", Files.readString(current.resolve("app-config.json")));
    }

    @Test
    void newUserStartsInTheNewFolder() {
        assertEquals(current, migrate());
        assertFalse(Files.exists(previous));
    }

    @Test
    void copyInterruptedEarlierStartsAgain() throws Exception {
        write(previous.resolve("app-config.json"), "mine");
        var staging = current.resolveSibling("Spark.migrating");
        write(staging.resolve("app-config.json"), "mi");
        write(staging.resolve("leftover.json"), "");

        assertEquals(current, migrate());

        assertEquals("mine", Files.readString(current.resolve("app-config.json")));
        assertFalse(Files.exists(current.resolve("leftover.json")));
        assertFalse(Files.exists(staging));
    }

    @Test
    void failedCopyKeepsUsingTheOldFolder() throws Exception {
        write(previous.resolve("app-config.json"), "mine");
        write(current.getParent(), "a file where the folder should be");

        assertEquals(previous, migrate());

        assertEquals("mine", Files.readString(previous.resolve("app-config.json")));
    }

    private Path migrate() {
        return new SettingsFolderMigration(previous, current).run();
    }

    private static Path write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());

        return Files.writeString(file, content);
    }
}
