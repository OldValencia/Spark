package to.sparkapp.app.config;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SiteBackgroundPreferencesTest {
    @TempDir
    Path directory;

    @Test
    void sitesStayAwakeByDefaultAndOnlyTheExceptionsAreStored() throws Exception {
        var file = directory.resolve("settings.json");
        var preferences = new AppPreferences(file.toFile());
        preferences.setSiteAwakeInBackground("youtube", false);
        preferences.setSiteAwakeInBackground("chat", false);
        preferences.setSiteAwakeInBackground("chat", true);
        preferences.flush();

        var restored = new AppPreferences(file.toFile());

        assertFalse(restored.isSiteAwakeInBackground("youtube"));
        assertTrue(restored.isSiteAwakeInBackground("chat"));
        assertTrue(restored.isSiteAwakeInBackground("threads"));
        assertFalse(Files.readString(file).contains("chat"));
    }
}
