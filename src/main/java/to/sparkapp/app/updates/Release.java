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
    private static final String DOWNLOADS = "https://github.com/";

    /** The Windows installer among the files of a release. */
    public record Installer(String address, long size) {
    }

    static Release from(JsonNode json) {
        var installer = StreamSupport.stream(json.path("assets").spliterator(), false)
                .filter(Release::isWindowsInstaller)
                .findFirst()
                .map(asset -> new Installer(asset.path("browser_download_url").asText(), asset.path("size").asLong()))
                .orElse(null);

        return new Release(json.path("tag_name").asText(""), json.path("html_url").asText(""), installer);
    }

    private static boolean isWindowsInstaller(JsonNode asset) {
        return asset.path("name").asText("").endsWith(".exe") &&
                asset.path("browser_download_url").asText("").startsWith(DOWNLOADS);
    }
}
