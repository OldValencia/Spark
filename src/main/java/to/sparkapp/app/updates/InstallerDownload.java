package to.sparkapp.app.updates;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.concurrent.CancellationException;
import java.util.function.DoubleConsumer;
import java.util.zip.ZipFile;

import lombok.RequiredArgsConstructor;

/** Downloads a release's Windows installer and checks it against the checksum GitHub publishes. */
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
    public Path fetch(Release.Installer installer, DoubleConsumer progress) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create(installer.address())).timeout(Duration.ofSeconds(30)).build();

        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
                .followRedirects(Redirect.NORMAL).build()) {
            var response = client.send(request, BodyHandlers.ofInputStream());

            try (var body = response.body()) {
                if (response.statusCode() != 200) {
                    throw new IOException("The download answered with status " + response.statusCode());
                }

                return save(installer, body, progress);
            }
        }
    }

    Path save(Release.Installer installer, InputStream body, DoubleConsumer progress) throws IOException {
        deleteLeftovers();
        Files.createDirectories(directory);

        var target = directory.resolve(INSTALLER);
        var downloaded = installer.isArchive() ? directory.resolve("download.zip") : target;

        try {
            var checksum = copy(body, downloaded, installer.size(), progress);

            if (!checksum.equalsIgnoreCase(installer.sha256())) {
                throw new IOException("The downloaded installer does not match its published checksum");
            }

            if (installer.isArchive()) {
                unpack(downloaded, target);
                Files.delete(downloaded);
            }

            return target;
        } catch (IOException | RuntimeException failure) {
            deleteLeftovers();
            throw failure;
        }
    }

    /** Removes the files of an earlier update. */
    public void deleteLeftovers() throws IOException {
        Files.deleteIfExists(directory.resolve("download.zip"));
        Files.deleteIfExists(directory.resolve(INSTALLER));
        Files.deleteIfExists(directory);
    }

    private String copy(InputStream body, Path target, long size, DoubleConsumer progress) throws IOException {
        var digest = sha256();
        var buffer = new byte[64 * 1024];
        var copied = 0L;

        try (var file = new DigestOutputStream(Files.newOutputStream(target), digest)) {
            for (var read = body.read(buffer); read >= 0; read = body.read(buffer)) {
                if (cancelled) {
                    throw new CancellationException("The download was cancelled");
                }

                file.write(buffer, 0, read);
                copied += read;
                progress.accept(size > 0 ? Math.min(1, (double) copied / size) : 0);
            }
        }

        return HexFormat.of().formatHex(digest.digest());
    }

    private static void unpack(Path archive, Path target) throws IOException {
        try (var zip = new ZipFile(archive.toFile())) {
            var installers = zip.stream().filter(entry -> entry.getName().toLowerCase().endsWith(".exe")).toList();

            if (installers.size() != 1) {
                throw new IOException("The archive must hold one installer, but has " + installers.size());
            }

            try (var installer = zip.getInputStream(installers.getFirst())) {
                Files.copy(installer, target);
            }
        }
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException(missing);
        }
    }
}
