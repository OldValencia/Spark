package to.sparkapp.app.browser;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import com.fasterxml.jackson.databind.JsonNode;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;
import to.sparkapp.app.config.AppPreferences;
import to.sparkapp.app.extensions.ExtensionEntry;
import to.sparkapp.app.extensions.ExtensionManager;
import to.sparkapp.app.extensions.ExtensionRelocation;
import to.sparkapp.app.extensions.ExtensionStore;
import to.sparkapp.app.support.JavaFxTestRuntime;

/** An extension used from the old settings folder keeps its data in the new one, also after an update. */
@Tag("native")
@Timeout(90)
class ExtensionDataRelocationTest {
    private static final String WRITE = """
            (async()=>{localStorage.mine='page';await chrome.storage.local.set({mine:'extension'});
            await new Promise((done,fail)=>{const open=indexedDB.open('mine',1);
            open.onupgradeneeded=()=>open.result.createObjectStore('data').put('database','key');
            open.onsuccess=()=>{open.result.close();done()};open.onerror=fail});return true})()""";
    private static final String READ = """
            (async()=>{const stored=(await chrome.storage.local.get('mine')).mine;
            const row=await new Promise((done,fail)=>{const open=indexedDB.open('mine');
            open.onsuccess=()=>{const names=open.result.objectStoreNames;
            if(!names.contains('data')){done(null);return}
            const get=open.result.transaction('data').objectStore('data').get('key');
            get.onsuccess=()=>done(get.result)};open.onerror=fail});
            return [localStorage.mine,stored,row,await (await fetch('place.txt')).text()].join()})()""";

    @TempDir(cleanup = CleanupMode.NEVER)
    Path previousRoot;

    @Test
    void dataSurvivesTheMoveAndTheNextUpdate() throws Exception {
        JavaFxTestRuntime.start();
        var root = new ExtensionStore().root();
        var folder = Files.createTempDirectory(root, "extension-data-").getFileName();
        var previous = Files.createDirectories(previousRoot.resolve(folder));
        var copy = root.resolve(folder);
        fixture(previous, "old");
        fixture(copy, "new");

        var browser = new WebviewManager(new AppPreferences());
        var manager = new ExtensionManager();
        browser.init("about:blank", 0, 0, 0, 600, 400);
        var owner = JavaFxTestRuntime.call(ExtensionDataRelocationTest::owner);
        try {
            var original = browser.getExtensions().install(previous).get(25, TimeUnit.SECONDS);
            assertTrue(inPopup(owner, original.id(), WRITE).asBoolean());
            assertEquals("page,extension,database,old", inPopup(owner, original.id(), READ).asText());

            Files.writeString(root.resolve(".spark-index.json"), """
                    {"%s":{"id":"%s","fingerprint":"meta:1","enabled":true,"removed":false}}
                    """.formatted(folder, original.id()));
            new ExtensionRelocation(previousRoot, root).prepare();

            var entry = find(manager.refresh(browser).get(25, TimeUnit.SECONDS), copy);
            assertEquals(original.id(), entry.id());
            assertEquals("page,extension,database,new", inPopup(owner, entry.id(), READ).asText());

            entry = find(manager.importArchive(browser, update()).get(25, TimeUnit.SECONDS), copy);
            assertEquals("2.0", entry.manifest().version());
            assertEquals(original.id(), entry.id());
            assertEquals("page,extension,database,update", inPopup(owner, entry.id(), READ).asText());
            manager.remove(browser, entry).get(25, TimeUnit.SECONDS);
        } finally {
            JavaFxTestRuntime.call(() -> {
                owner.close();
                return null;
            });
            var stopped = new CompletableFuture<Void>();
            browser.shutdown(() -> stopped.complete(null));
            stopped.get(10, TimeUnit.SECONDS);
        }
    }

    private static void fixture(Path directory, String place) throws Exception {
        for (var file : files("1.0", place).entrySet()) {
            Files.writeString(directory.resolve(file.getKey()), file.getValue());
        }
    }

    private Path update() throws Exception {
        var archive = previousRoot.resolve("update.zip");
        try (var zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            for (var file : files("2.0", "update").entrySet()) {
                zip.putNextEntry(new ZipEntry(file.getKey()));
                zip.write(file.getValue().getBytes());
            }
        }

        return archive;
    }

    private static Map<String, String> files(String version, String place) {
        return Map.of("manifest.json", """
                        {"manifest_version":3,"name":"Data relocation fixture","version":"%s","permissions":["storage"],
                         "background":{"service_worker":"worker.js"},"action":{"default_popup":"popup.html"}}
                        """.formatted(version),
                "popup.html", "<!doctype html><body style='width:200px;height:100px'>Fixture</body>",
                "worker.js", "chrome.runtime.onInstalled.addListener(()=>{});",
                "place.txt", place);
    }

    private static ExtensionEntry find(List<ExtensionEntry> entries, Path folder) {
        var entry = entries.stream().filter(item -> item.manifest().directory().equals(folder)).findFirst().orElseThrow();
        assertTrue(entry.installed(), entry.error());

        return entry;
    }

    private static JsonNode inPopup(Stage owner, String id, String expression) throws Exception {
        var popup = JavaFxTestRuntime.call(() -> {
            var created = new ExtensionPopup();
            created.open(owner, "Data relocation fixture", id, "popup.html", 1);
            return created;
        });
        try {
            var deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
            while (popup.getBrowser() == null
                    || !evaluate(popup, "location.protocol + document.readyState").asText().equals("chrome-extension:complete")) {
                assertTrue(System.nanoTime() < deadline, "The extension popup did not load");
                new CountDownLatch(1).await(50, TimeUnit.MILLISECONDS);
            }

            return evaluate(popup, expression);
        } finally {
            JavaFxTestRuntime.call(() -> {
                popup.getWindow().close();
                return null;
            });
        }
    }

    private static JsonNode evaluate(ExtensionPopup popup, String expression) throws Exception {
        var view = popup.getBrowser();
        var result = new CompletableFuture<JsonNode>();
        var parameters = Map.of("expression", expression, "awaitPromise", true, "returnByValue", true);
        view.dispatch(() -> new BrowserDevTools(view.windows().activeContext().getCore())
                .send("Runtime.evaluate", parameters)
                .whenComplete((value, error) -> {
                    if (error == null) {
                        result.complete(value);
                    } else {
                        result.completeExceptionally(error);
                    }
                }));
        var value = result.get(10, TimeUnit.SECONDS);
        assertFalse(value.has("exceptionDetails"), value.toString());

        return value.path("result").path("value");
    }

    private static Stage owner() {
        var stage = new Stage();
        stage.setScene(new Scene(new StackPane(), 600, 500));
        stage.setX(-20000);
        stage.setY(-20000);
        stage.show();

        return stage;
    }
}
