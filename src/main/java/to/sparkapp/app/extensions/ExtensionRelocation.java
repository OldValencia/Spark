package to.sparkapp.app.extensions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import to.sparkapp.app.extensions.ExtensionStore.Saved;

/**
 * Prepares extension folders that were copied to another place. The browser would go on loading them from the
 * old one, so the next synchronization has to install the copies.
 */
@Slf4j
@RequiredArgsConstructor
public final class ExtensionRelocation {
    private static final ObjectMapper JSON = new ObjectMapper();

    private final Path previousRoot;
    private final Path copiedRoot;

    public void prepare() throws IOException {
        var index = copiedRoot.resolve(ExtensionStore.INDEX);
        if (!Files.isRegularFile(index)) {
            return;
        }

        var saved = JSON.readValue(index.toFile(), new TypeReference<Map<String, Saved>>() {});
        saved.replaceAll(this::installAgain);
        ExtensionFiles.writeAtomically(index, JSON.writeValueAsString(saved));
    }

    /** Without a fingerprint the copy is installed; without an ID the old installation is removed as well. */
    private Saved installAgain(String folder, Saved state) {
        var id = keepsId(folder, state) ? state.id() : null;

        return new Saved(id, "", state.enabled(), state.removed());
    }

    private boolean keepsId(String folder, Saved state) {
        var copy = copiedRoot.resolve(folder);
        if (state.id() == null || state.removed() || !Files.isDirectory(copy)) {
            return false;
        }

        try {
            return ExtensionIdentity.keep(state.id(), previousRoot.resolve(folder), copy);
        } catch (IOException error) {
            log.warn("The extension will be installed again without its data: folder={}", folder, error);
            return false;
        }
    }
}
