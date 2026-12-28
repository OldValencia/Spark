package to.sparkapp.app.updates;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class ReleaseTest {
    private static final String DOWNLOADS = "https://github.com/OldValencia/Spark/releases/download/0.4.4/";

    @Test
    void theWindowsInstallerIsFoundAmongTheFiles() throws Exception {
        var release = release(asset(DOWNLOADS, "Spark-macOS-Installer.zip") + "," + asset(DOWNLOADS, "Spark-0.4.4.exe"));

        assertEquals("0.4.4", release.tag());
        assertEquals(new Release.Installer(DOWNLOADS + "Spark-0.4.4.exe", 42), release.installer());
    }

    @Test
    void aFileFromElsewhereIsNotInstalled() throws Exception {
        assertNull(release(asset("https://example.com/", "Spark-0.4.4.exe")).installer());
        assertNull(release(asset(DOWNLOADS, "Spark-Windows-Installer.zip")).installer());
        assertNull(release("").installer());
    }

    private static String asset(String folder, String name) {
        return "{\"name\": \"%s\", \"size\": 42, \"browser_download_url\": \"%s\"}".formatted(name, folder + name);
    }

    private static Release release(String assets) throws Exception {
        return Release.from(new ObjectMapper().readTree(
                "{\"tag_name\": \"0.4.4\", \"html_url\": \"https://github.com/x\", \"assets\": [" + assets + "]}"));
    }
}
