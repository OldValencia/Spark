package to.sparkapp.app.extensions;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExtensionRelocationTest {
    private static final Path PREVIOUS = Path.of("C:\\Spark\\extensions");
    private static final String FOLDER = "one";

    @TempDir
    Path root;

    @Test
    void anIdFromAnotherPathIsForgottenAndTheManifestStaysAsItWas() throws Exception {
        var manifest = extension("{\"name\":\"One\"}", "abcdefghijklmnopabcdefghijklmnop", false);

        new ExtensionRelocation(PREVIOUS, root).prepare();

        assertTrue(state().path("id").isNull());
        assertFalse(state().path("enabled").asBoolean(true), "A disabled extension must stay disabled");
        assertEquals("", state().path("fingerprint").asText());
        assertEquals("{\"name\":\"One\"}", Files.readString(manifest));
    }

    @Test
    void anUnreadableManifestDoesNotStopTheMove() throws Exception {
        extension("not json", "abcdefghijklmnopabcdefghijklmnop", true);

        new ExtensionRelocation(PREVIOUS, root).prepare();

        assertTrue(state().path("id").isNull());
    }

    private Path extension(String manifest, String id, boolean enabled) throws Exception {
        Files.writeString(root.resolve(ExtensionStore.INDEX), """
                {"%s":{"id":"%s","fingerprint":"meta:1","enabled":%s,"removed":false}}
                """.formatted(FOLDER, id, enabled));
        Files.createDirectories(root.resolve(FOLDER));

        return Files.writeString(root.resolve(FOLDER).resolve("manifest.json"), manifest);
    }

    private JsonNode state() throws Exception {
        return new ObjectMapper().readTree(root.resolve(ExtensionStore.INDEX).toFile()).path(FOLDER);
    }
}
