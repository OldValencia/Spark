package to.sparkapp.app.updates;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.Optional;

import com.fasterxml.jackson.databind.ObjectMapper;

import to.sparkapp.app.utils.SystemUtils;

/** Asks GitHub for the latest Spark release. */
public final class Releases {
    private static final URI LATEST = URI.create("https://api.github.com/repos/oldvalencia/spark/releases/latest");

    /** The latest release when it is newer than the installed Spark. */
    public Optional<Release> newerThanInstalled() throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(LATEST).timeout(Duration.ofSeconds(10)).build();

        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build()) {
            var response = client.send(request, BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                throw new IOException("GitHub answered with status " + response.statusCode());
            }

            var release = Release.from(new ObjectMapper().readTree(response.body()));
            var installed = AppVersion.parse(SystemUtils.VERSION);

            return Optional.of(release).filter(latest -> AppVersion.parse(latest.tag()).isNewerThan(installed));
        }
    }
}
