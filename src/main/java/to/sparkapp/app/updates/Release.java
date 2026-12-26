package to.sparkapp.app.updates;

import java.util.stream.StreamSupport;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * A published Spark release.
 *
 * @param tag       its Git tag, such as 0.4.1
 * @param page      the address of its page on GitHub
 * @param installer its Windows installer, or null when Spark cannot install the release by itself
 */
public record Release(String tag, String page, Installer installer) {
    private static final String DIGEST_PREFIX = "sha256:";
    private static final String DOWNLOADS = "https://github.com/";

    /**
     * The file with the Windows installer: the .exe itself, or a ZIP archive that holds it.
     *
     * @param sha256 the checksum GitHub publishes for the file, in hexadecimal
     */
    public record Installer(String name, String address, long size, String sha256) {
        boolean isArchive() {
            return name.toLowerCase().endsWith(".zip");
        }
    }

    static Release from(JsonNode json) {
        var installer = StreamSupport.stream(json.path("assets").spliterator(), false)
                .filter(Release::isWindowsInstaller)
                .findFirst()
                .map(asset -> new Installer(asset.path("name").asText(), asset.path("browser_download_url").asText(),
                        asset.path("size").asLong(), asset.path("digest").asText().substring(DIGEST_PREFIX.length())))
                .orElse(null);

        return new Release(json.path("tag_name").asText(""), json.path("html_url").asText(""), installer);
    }

    /** A file without a published checksum is left to the browser: Spark only runs what it can verify. */
    private static boolean isWindowsInstaller(JsonNode asset) {
        var name = asset.path("name").asText("").toLowerCase();
        var windowsFile = name.endsWith(".exe") || name.endsWith(".zip") && name.contains("windows");

        return windowsFile && asset.path("digest").asText("").startsWith(DIGEST_PREFIX) &&
                asset.path("browser_download_url").asText("").startsWith(DOWNLOADS);
    }
}
