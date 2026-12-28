package to.sparkapp.app.extensions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import to.sparkapp.app.extensions.ExtensionStore.Saved;

/** Prepares extension folders that were copied to another place. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ExtensionRelocation {
    private static final ObjectMapper JSON = new ObjectMapper();

    /**
     * The browser ties an extension's ID to its folder and would go on loading it from the old place. Without
     * the ID the next synchronization installs the copy, restores its enabled state and removes the old one.
     */
    public static void forgetBrowserIds(Path root) throws IOException {
        var index = root.resolve(ExtensionStore.INDEX);

        if (!Files.isRegularFile(index)) {
            return;
        }

        var saved = JSON.readValue(index.toFile(), new TypeReference<Map<String, Saved>>() {});
        saved.replaceAll((folder, state) -> new Saved(null, "", state.enabled(), state.removed()));
        ExtensionFiles.writeAtomically(index, JSON.writeValueAsString(saved));
    }
}
