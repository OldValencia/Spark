package to.sparkapp.app.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SiteStartPagePreferencesTest {
    @TempDir
    Path directory;

    @Test
    void sitesKeepTheirPageByDefaultAndOnlyTheExceptionsAreStored() throws Exception {
        var file = directory.resolve("settings.json");
        var preferences = new AppPreferences(file.toFile());
        preferences.setSiteReturningToStart("gemini", true);
        preferences.setSiteReturningToStart("mail", true);
        preferences.setSiteReturningToStart("mail", false);
        preferences.setSiteMobile("gemini", true);
        preferences.flush();

        var restored = new AppPreferences(file.toFile());

        assertTrue(restored.isSiteReturningToStart("gemini"));
        assertFalse(restored.isSiteReturningToStart("mail"));
        assertFalse(Files.readString(file).contains("mail"));
    }
}
