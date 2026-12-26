package to.sparkapp.app.config;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import to.sparkapp.app.config.AiConfiguration.AiConfig;
import to.sparkapp.app.utils.UrlUtils;

/**
 * The checked contents of a settings archive.
 *
 * @param config    the preferences, or null when the archive has none
 * @param providers the sites, or null when the archive has none
 * @param icons     icon files by name
 */
record SettingsArchive(ObjectNode config, List<AiConfig> providers, Map<String, byte[]> icons) {
    private static final int LARGEST_FILE = 10 * 1024 * 1024;
    private static final int MOST_FILES = 2000;
    /** A plain file name: nothing that could lead out of the icons folder. */
    private static final Pattern FILE_NAME = Pattern.compile("[\\p{L}\\p{N}_-][\\p{L}\\p{N} ._-]*");

    static SettingsArchive read(Path file) throws IOException {
        try (var zip = new ZipFile(file.toFile())) {
            if (zip.size() > MOST_FILES) {
                throw new IOException("The archive holds too many files");
            }

            var config = readConfig(zip);
            var providers = readProviders(zip);

            if (config == null && providers == null) {
                throw new IOException("The archive holds no Spark settings");
            }

            return new SettingsArchive(config, providers, readIcons(zip));
        }
    }

    private static ObjectNode readConfig(ZipFile zip) throws IOException {
        var bytes = readFile(zip, SettingsExport.CONFIG);

        if (bytes == null) {
            return null;
        }

        var mapper = new ObjectMapper();

        if (!(mapper.readTree(bytes) instanceof ObjectNode config)) {
            throw new IOException("The preferences are not readable");
        }

        // Preferences this Spark cannot read would be replaced by the defaults at the next start.
        mapper.treeToValue((JsonNode) config, AppConfig.class);

        return config;
    }

    private static List<AiConfig> readProviders(ZipFile zip) throws IOException {
        var bytes = readFile(zip, SettingsExport.PROVIDERS);

        if (bytes == null) {
            return null;
        }

        var providers = new ObjectMapper().readValue(bytes, new TypeReference<List<AiConfig>>() {
        });

        if (providers == null || !providers.stream().allMatch(SettingsArchive::isUsable)) {
            throw new IOException("The list of sites is not readable");
        }

        return providers;
    }

    private static boolean isUsable(AiConfig site) {
        return site != null && site.id() != null && !site.id().isBlank() && site.name() != null &&
                UrlUtils.isWebUrl(site.url()) &&
                (site.icon() == null || FILE_NAME.matcher(site.icon()).matches());
    }

    private static Map<String, byte[]> readIcons(ZipFile zip) throws IOException {
        var icons = new HashMap<String, byte[]>();
        var folder = SettingsExport.ICONS + "/";

        for (var entry : zip.stream().filter(file -> file.getName().startsWith(folder)).toList()) {
            var name = entry.getName().substring(folder.length());

            if (FILE_NAME.matcher(name).matches()) {
                icons.put(name, readFile(zip, entry.getName()));
            }
        }

        return icons;
    }

    private static byte[] readFile(ZipFile zip, String name) throws IOException {
        var entry = zip.getEntry(name);

        if (entry == null) {
            return null;
        }

        try (var content = zip.getInputStream(entry)) {
            var bytes = content.readNBytes(LARGEST_FILE + 1);

            if (bytes.length > LARGEST_FILE) {
                throw new IOException(name + " is too large");
            }

            return bytes;
        }
    }
}
