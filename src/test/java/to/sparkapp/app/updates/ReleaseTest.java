package to.sparkapp.app.updates;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class ReleaseTest {
    private static final String ASSET = """
            {"name": "%s", "size": 42, "digest": %s, "browser_download_url": "%s"}
            """;
    private static final String ADDRESS = "https://github.com/OldValencia/Spark/releases/download/0.4.0/file";

    @Test
    void theWindowsInstallerIsFoundAmongTheFiles() throws Exception {
        var release = release(ASSET.formatted("Spark-macOS-Installer.zip", "\"sha256:aa\"", ADDRESS) + "," +
                ASSET.formatted("Spark-Windows-Installer.zip", "\"sha256:bb\"", ADDRESS));

        assertEquals("0.4.0", release.tag());
        assertEquals(new Release.Installer("Spark-Windows-Installer.zip", ADDRESS, 42, "bb"), release.installer());
    }

    @Test
    void aFileThatCannotBeVerifiedIsNotInstalled() throws Exception {
        assertNull(release(ASSET.formatted("Spark-0.4.0.exe", "null", ADDRESS)).installer());
        assertNull(release(ASSET.formatted("Spark-0.4.0.exe", "\"sha256:aa\"", "https://example.com/a")).installer());
        assertNull(release("").installer());
    }

    private static Release release(String assets) throws Exception {
        return Release.from(new ObjectMapper().readTree(
                "{\"tag_name\": \"0.4.0\", \"html_url\": \"https://github.com/x\", \"assets\": [" + assets + "]}"));
    }
}
