package to.sparkapp.app.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import lombok.extern.slf4j.Slf4j;

/**
 * Brings back an archive written by {@link SettingsExport}. A running Spark keeps its settings in memory and would
 * overwrite the imported ones, so the archive is checked and set aside, and takes effect at the next start.
 */
@Slf4j
public final class SettingsImport {
    private static final String PENDING = "settings-import.zip";

    private final Path dataDirectory;
    private final ObjectMapper mapper = new ObjectMapper();

    public SettingsImport() {
        this(AppPaths.DATA_DIR.toPath());
    }

    SettingsImport(Path dataDirectory) {
        this.dataDirectory = dataDirectory;
    }

    /** Applies an archive the user chose before the last quit. Called before the settings are read. */
    public static void applyPending() {
        new SettingsImport().apply();
    }

    /** Checks an archive and keeps a copy for the next start; an unsuitable file changes nothing. */
    public void prepare(Path archive) throws IOException {
        SettingsArchive.read(archive);
        Files.createDirectories(dataDirectory);
        Files.copy(archive, dataDirectory.resolve(PENDING), StandardCopyOption.REPLACE_EXISTING);
    }

    void apply() {
        if (!Files.exists(dataDirectory.resolve(PENDING))) {
            return;
        }

        try {
            write(SettingsArchive.read(dataDirectory.resolve(PENDING)));
            log.info("Imported settings applied");
        } catch (IOException | RuntimeException failure) {
            log.error("Could not apply the imported settings", failure);
        }

        try {
            Files.delete(dataDirectory.resolve(PENDING));
        } catch (IOException failure) {
            log.error("Could not remove the applied settings archive", failure);
        }
    }

    private void write(SettingsArchive archive) throws IOException {
        var icons = Files.createDirectories(dataDirectory.resolve(SettingsExport.ICONS));

        for (var icon : archive.icons().entrySet()) {
            Files.write(icons.resolve(icon.getKey()), icon.getValue());
        }

        if (archive.providers() != null) {
            JsonFiles.write(dataDirectory.resolve(SettingsExport.PROVIDERS).toFile(), mapper, archive.providers());
        }

        if (archive.config() != null) {
            var file = dataDirectory.resolve(SettingsExport.CONFIG);
            JsonFiles.write(file.toFile(), mapper, withOpenPages(archive.config(), file));
        }
    }

    /** An archive leaves out the pages that were open; those on this PC stay. */
    private ObjectNode withOpenPages(ObjectNode imported, Path current) throws IOException {
        if (Files.exists(current) && mapper.readTree(current.toFile()) instanceof ObjectNode existing) {
            for (var key : SettingsExport.PRIVATE_KEYS) {
                if (existing.has(key)) {
                    imported.set(key, existing.get(key));
                }
            }
        }

        return imported;
    }
}
