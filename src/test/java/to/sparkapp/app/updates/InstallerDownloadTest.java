package to.sparkapp.app.updates;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.CancellationException;
import java.util.function.DoubleConsumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstallerDownloadTest {
    @TempDir
    Path folder;

    private final SignedInstaller author = new SignedInstaller();
    private final byte[] installer = author.sign("0.4.4", "installer".getBytes());

    InstallerDownloadTest() throws Exception {
    }

    @Test
    void theSignedInstallerIsKept() throws Exception {
        var progress = new ArrayList<Double>();

        var saved = save(download(), "0.4.4", installer, installer.length, progress::add);

        assertArrayEquals(installer, Files.readAllBytes(saved));
        assertEquals(1.0, progress.getLast());
    }

    @Test
    void anUnsignedFileIsDeleted() {
        assertRefused("0.4.4", "installer".getBytes(), 9);
    }

    @Test
    void anOldInstallerInANewReleaseIsDeleted() {
        assertRefused("9.9.9", installer, installer.length);
    }

    @Test
    void aFileLargerThanPublishedIsDeleted() {
        assertRefused("0.4.4", installer, installer.length - 1);
    }

    @Test
    void aCancelledDownloadLeavesNothing() {
        var download = download();
        download.cancel();

        assertThrows(CancellationException.class, () -> save(download, "0.4.4", installer, installer.length, part -> {
        }));
        assertNothingLeft();
    }

    private void assertRefused(String tag, byte[] content, long size) {
        assertThrows(IOException.class, () -> save(download(), tag, content, size, part -> {
        }));
        assertNothingLeft();
    }

    private Path save(InstallerDownload download, String tag, byte[] content, long size, DoubleConsumer progress)
            throws IOException {
        var release = new Release(tag, "", new Release.Installer("", size));

        return download.save(release, new ByteArrayInputStream(content), author.publicKey(), progress);
    }

    private InstallerDownload download() {
        return new InstallerDownload(folder.resolve("update"));
    }

    private void assertNothingLeft() {
        assertFalse(Files.exists(folder.resolve("update")));
    }
}
