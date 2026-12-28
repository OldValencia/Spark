package to.sparkapp.app.updates;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CancellationException;
import java.util.function.DoubleConsumer;

import lombok.RequiredArgsConstructor;

/** Downloads a release's Windows installer and checks that Spark's author has signed it. */
@RequiredArgsConstructor
public final class InstallerDownload {
    private static final String INSTALLER = "Spark-Setup.exe";

    private final Path directory;
    private volatile boolean cancelled;

    public InstallerDownload() {
        this(Path.of(System.getProperty("java.io.tmpdir"), "Spark-update"));
    }

    /** Stops the download; {@link #fetch} then fails with a {@link CancellationException}. */
    public void cancel() {
        cancelled = true;
    }

    /**
     * Downloads the installer.
     *
     * @param progress receives the downloaded part, from 0 to 1
     * @return the installer, ready to run
     */
    public Path fetch(Release release, DoubleConsumer progress) throws IOException, InterruptedException {
        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
                .followRedirects(Redirect.NORMAL).build()) {
            try (var body = open(client, release.installer().address())) {
                return save(release, body, releaseKey(), progress);
            }
        }
    }

    private static InputStream open(HttpClient client, String address) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create(address)).timeout(Duration.ofSeconds(30)).build();
        var response = client.send(request, BodyHandlers.ofInputStream());

        if (response.statusCode() != 200) {
            response.body().close();

            throw new IOException("The download answered with status " + response.statusCode());
        }

        return response.body();
    }

    /** The public half of the key the installers are signed with. */
    private static String releaseKey() throws IOException {
        try (var key = InstallerDownload.class.getResourceAsStream("/release-key.pub")) {
            if (key == null) {
                throw new IOException("This Spark was built without the key that checks updates");
            }

            return new String(key.readAllBytes(), StandardCharsets.US_ASCII).strip();
        }
    }

    Path save(Release release, InputStream body, String publicKey, DoubleConsumer progress) throws IOException {
        deleteLeftovers();
        Files.createDirectories(directory);

        var target = directory.resolve(INSTALLER);

        try {
            copy(body, target, release.installer().size(), progress);

            var signature = InstallerSignature.verify(target, publicKey);

            if (!signature.isFor(release)) {
                throw new IOException("Release " + release.tag() + " holds the installer of " + signature.version());
            }

            return target;
        } catch (IOException | RuntimeException failure) {
            deleteLeftovers();
            throw failure;
        }
    }

    /** Removes the files of an earlier update. */
    public void deleteLeftovers() throws IOException {
        // Versions before 0.4.4 also downloaded archives.
        Files.deleteIfExists(directory.resolve("download.zip"));
        Files.deleteIfExists(directory.resolve(INSTALLER));
        Files.deleteIfExists(directory);
    }

    private void copy(InputStream body, Path target, long size, DoubleConsumer progress) throws IOException {
        var buffer = new byte[64 * 1024];
        var copied = 0L;

        try (var file = Files.newOutputStream(target)) {
            for (var read = body.read(buffer); read >= 0; read = body.read(buffer)) {
                if (cancelled) {
                    throw new CancellationException("The download was cancelled");
                }

                copied += read;

                if (copied > size) {
                    throw new IOException("The download is larger than the published installer");
                }

                file.write(buffer, 0, read);
                progress.accept((double) copied / size);
            }
        }
    }
}
