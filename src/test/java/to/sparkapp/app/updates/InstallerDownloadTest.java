package to.sparkapp.app.updates;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.concurrent.CancellationException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstallerDownloadTest {
    private static final byte[] INSTALLER = "installer".getBytes();

    @TempDir
    Path folder;

    @Test
    void anInstallerInsideAnArchiveIsUnpacked() throws Exception {
        var archive = zip("Spark-0.4.1.exe");
        var progress = new ArrayList<Double>();

        var saved = download().save(installer("Spark-Windows-Installer.zip", archive, sha256(archive)),
                new ByteArrayInputStream(archive), progress::add);

        assertArrayEquals(INSTALLER, Files.readAllBytes(saved));
        assertEquals(1.0, progress.getLast());

        try (var files = Files.list(saved.getParent())) {
            assertEquals(1, files.count(), "The archive is not kept");
        }
    }

    @Test
    void aPlainInstallerIsKeptAsItIs() throws Exception {
        var saved = download().save(installer("Spark-0.4.1.exe", INSTALLER, sha256(INSTALLER)),
                new ByteArrayInputStream(INSTALLER), part -> {
                });

        assertArrayEquals(INSTALLER, Files.readAllBytes(saved));
    }

    @Test
    void aFileWithAnotherChecksumIsDeleted() {
        assertThrows(IOException.class, () -> download().save(installer("Spark-0.4.1.exe", INSTALLER, "00"),
                new ByteArrayInputStream(INSTALLER), part -> {
                }));
        assertNothingLeft();
    }

    @Test
    void anArchiveWithoutExactlyOneInstallerIsRefused() throws Exception {
        for (var archive : new byte[][]{zip("readme.txt"), zip("a.exe", "b.exe")}) {
            assertThrows(IOException.class, () -> download().save(installer("a.zip", archive, sha256(archive)),
                    new ByteArrayInputStream(archive), part -> {
                    }));
            assertNothingLeft();
        }
    }

    @Test
    void aCancelledDownloadLeavesNothing() {
        var download = download();
        download.cancel();

        assertThrows(CancellationException.class,
                () -> download.save(installer("Spark-0.4.1.exe", INSTALLER, sha256(INSTALLER)),
                        new ByteArrayInputStream(INSTALLER), part -> {
                        }));
        assertNothingLeft();
    }

    private InstallerDownload download() {
        return new InstallerDownload(folder.resolve("update"));
    }

    private void assertNothingLeft() {
        assertFalse(Files.exists(folder.resolve("update")));
    }

    private static Release.Installer installer(String name, byte[] content, String checksum) {
        return new Release.Installer(name, "https://github.com/x", content.length, checksum);
    }

    private static String sha256(byte[] content) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
    }

    private static byte[] zip(String... names) throws IOException {
        var bytes = new ByteArrayOutputStream();

        try (var zip = new ZipOutputStream(bytes)) {
            for (var name : names) {
                zip.putNextEntry(new ZipEntry(name));
                zip.write(INSTALLER);
            }
        }

        return bytes.toByteArray();
    }
}
