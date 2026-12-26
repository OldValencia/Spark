package to.sparkapp.app.browser;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import com.fasterxml.jackson.databind.JsonNode;
import com.sun.jna.Pointer;

import lombok.RequiredArgsConstructor;

/** The Chrome extensions installed in the browser profile, managed through one open browser. */
@RequiredArgsConstructor
public final class InstalledExtensions {
    private static final int CHANGE_TIMEOUT_SECONDS = 30;
    private static final int QUERY_TIMEOUT_SECONDS = 5;

    private final BrowserOperations operations;

    public CompletableFuture<List<BrowserExtension>> list() {
        return operations.run(core -> new BrowserExtensions(core).list(), CHANGE_TIMEOUT_SECONDS);
    }

    public CompletableFuture<BrowserExtension> install(Path directory) {
        return operations.run(core -> new BrowserExtensions(core).install(directory), CHANGE_TIMEOUT_SECONDS);
    }

    public CompletableFuture<Void> setEnabled(String id, boolean enabled) {
        return operations.run(core -> new BrowserExtensions(core).setEnabled(id, enabled), CHANGE_TIMEOUT_SECONDS);
    }

    public CompletableFuture<Void> remove(String id) {
        return operations.run(core -> new BrowserExtensions(core).remove(id), CHANGE_TIMEOUT_SECONDS);
    }

    /** The id of the browser window whose page an extension's popup acts on. */
    public CompletableFuture<Integer> contextWindow() {
        return operations.run(InstalledExtensions::activeWindowId, QUERY_TIMEOUT_SECONDS);
    }

    /** The browser engine version, such as 157.0.4341.42, sent to extension update services. */
    public CompletableFuture<String> browserVersion() {
        return operations.run(core -> new BrowserDevTools(core).send("Browser.getVersion", Map.of())
                .thenApply(InstalledExtensions::engineVersion), QUERY_TIMEOUT_SECONDS);
    }

    private static CompletableFuture<Integer> activeWindowId(Pointer core) {
        return new BrowserDevTools(core).send("Browser.getWindowForTarget", Map.of()).thenApply(value -> {
            var windowId = value.path("windowId");

            if (!windowId.canConvertToInt()) {
                throw new IllegalStateException("The active browser window is unavailable");
            }

            return windowId.asInt();
        });
    }

    private static String engineVersion(JsonNode answer) {
        var product = answer.path("product").asText("");
        var version = product.substring(product.indexOf('/') + 1);

        if (!version.matches("[0-9.]+")) {
            throw new IllegalStateException("The browser version is unavailable");
        }

        return version;
    }
}
