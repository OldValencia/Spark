package to.sparkapp.app.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsImportTest {
    private static final String SITES = "[{\"id\":\"%s\",\"name\":\"Site\",\"url\":\"%s\",\"icon\":\"%s\"}]";
    private static final String CHAT = SITES.formatted("chat", "https://chat.example", "chat.svg");

    @TempDir
    Path directory;
    private Path data;

    @BeforeEach
    void createSettings() throws IOException {
        data = Files.createDirectories(directory.resolve("data"));
        Files.writeString(data.resolve("app-config.json"), """
                {"alwaysOnTop": true, "siteUrls": {"old": "https://old.example/c/1"}}
                """);
        Files.writeString(data.resolve("providers.json"), SITES.formatted("old", "https://old.example", "old.svg"));
    }

    @Test
    void anExportedArchiveComesBackAtTheNextStart() throws Exception {
        var other = Files.createDirectories(directory.resolve("other/icons")).getParent();
        Files.writeString(other.resolve("app-config.json"), "{\"alwaysOnTop\": false}");
        Files.writeString(other.resolve("providers.json"), CHAT);
        Files.writeString(other.resolve("icons/chat.svg"), "<svg/>");
        var archive = directory.resolve("settings.zip");
        new SettingsExport(other).writeTo(archive);

        new SettingsImport(data).prepare(archive);

        assertTrue(config().get("alwaysOnTop").asBoolean(), "Nothing changes while Spark is running");

        new SettingsImport(data).apply();

        assertFalse(config().get("alwaysOnTop").asBoolean());
        assertEquals("https://old.example/c/1", config().at("/siteUrls/old").asText(), "Open pages stay");
        assertTrue(Files.readString(data.resolve("providers.json")).contains("https://chat.example"));
        assertEquals("<svg/>", Files.readString(data.resolve("icons/chat.svg")));

        Files.writeString(data.resolve("app-config.json"), "{\"alwaysOnTop\": true}");
        new SettingsImport(data).apply();

        assertTrue(config().get("alwaysOnTop").asBoolean(), "An archive is applied once");
    }

    @Test
    void unsuitableArchivesAreRefused() throws Exception {
        for (var files : List.of(
                Map.of("notes.txt", "hello"),
                Map.of("app-config.json", "[]"),
                Map.of("app-config.json", "{\"fromANewerSpark\": 1}"),
                Map.of("providers.json", SITES.formatted("a", "file:///c:/", "a.svg")),
                Map.of("providers.json", SITES.formatted("a", "https://a.example", "../../a.svg")))) {
            var archive = zip(files);

            assertThrows(IOException.class, () -> new SettingsImport(data).prepare(archive), files.toString());
        }

        var notAnArchive = Files.writeString(directory.resolve("text.zip"), "text");
        assertThrows(IOException.class, () -> new SettingsImport(data).prepare(notAnArchive));

        new SettingsImport(data).apply();
        assertTrue(config().get("alwaysOnTop").asBoolean());
    }

    @Test
    void anIconCannotLeaveItsFolder() throws Exception {
        var archive = zip(Map.of("providers.json", CHAT, "icons/../escaped.svg", "x", "icons/..\\escaped.svg", "x"));

        new SettingsImport(data).prepare(archive);
        new SettingsImport(data).apply();

        assertFalse(Files.exists(data.resolve("escaped.svg")));
        assertTrue(Files.readString(data.resolve("providers.json")).contains("https://chat.example"));
    }

    private JsonNode config() throws IOException {
        return new ObjectMapper().readTree(data.resolve("app-config.json").toFile());
    }

    private Path zip(Map<String, String> files) throws IOException {
        var archive = directory.resolve("archive.zip");

        try (var zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            for (var file : files.entrySet()) {
                zip.putNextEntry(new ZipEntry(file.getKey()));
                zip.write(file.getValue().getBytes());
            }
        }

        return archive;
    }
}
