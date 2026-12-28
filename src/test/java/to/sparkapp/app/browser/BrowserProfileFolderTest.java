package to.sparkapp.app.browser;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Tag("native")
@Timeout(90)
class BrowserProfileFolderTest {
    private static final String VARIABLE = "WEBVIEW2_USER_DATA_FOLDER";
    private static final String PAGE = """
            <!doctype html><title>Profile probe</title><script>
            window.remembered = document.cookie + '|' + localStorage.getItem('mark');
            document.cookie = 'mark=kept; max-age=3600';
            localStorage.setItem('mark', 'kept');
            </script>""";

    /** Beside the shared test profile, where the cleanup of native tests looks for remaining browsers. */
    private final Path home = Path.of(System.getenv(VARIABLE)).resolveSibling("home-" + UUID.randomUUID());
    private final Path roaming = home.resolve("AppData/Roaming");
    private final Path previous = roaming.resolve("Spark.exe");
    private final Path current = home.resolve("AppData/Local/OldValencia/Spark/browser");

    private HttpServer server;

    @BeforeEach
    void startServer() throws Exception {
        Files.createDirectories(roaming);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            var bytes = PAGE.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/html");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void signInsSurviveTheMoveFromRoaming() throws Exception {
        var first = visit("first", previous.toString());
        assertTrue(first.contains("REMEMBERED |null"), first);
        assertTrue(Files.isDirectory(previous.resolve("EBWebView")));

        var second = visit("second", "");
        assertTrue(second.contains("REMEMBERED mark=kept|kept"), second);
        assertTrue(Files.isDirectory(current.resolve("EBWebView")));

        try (var left = Files.list(roaming)) {
            assertFalse(left.findAny().isPresent(), "Nothing may stay or appear in Roaming");
        }
    }

    private String visit(String name, String profile) throws Exception {
        var url = "http://127.0.0.1:" + server.getAddress().getPort() + "/";

        return new BrowserProbeProcess(BrowserProfileProbe.class, home.resolve(name + ".log"))
                .run(Map.of(VARIABLE, profile, "APPDATA", roaming.toString()), List.of("-Duser.home=" + home), url);
    }
}
