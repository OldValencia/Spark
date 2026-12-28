package to.sparkapp.app.updates;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstallerSignatureTest {
    /** Longer than the part of the file that is searched for the signature. */
    private static final byte[] CONTENT = "installer ".repeat(500).getBytes();

    @TempDir
    Path folder;

    private final SignedInstaller author = new SignedInstaller();

    InstallerSignatureTest() throws Exception {
    }

    @Test
    void theAuthorsInstallerIsAccepted() throws Exception {
        assertEquals("0.4.4", verify(author.sign("0.4.4", CONTENT)).version());
        assertEquals(5, verify(author.sign("0.4.4", "short".getBytes())).size());
    }

    @Test
    void anInstallerSignedByAnotherIsRefused() throws Exception {
        var stranger = new SignedInstaller().sign("0.4.4", CONTENT);

        assertThrows(IOException.class, () -> verify(stranger));
    }

    @Test
    void anInstallerWithoutASignatureIsRefused() {
        assertThrows(IOException.class, () -> verify(CONTENT));
        assertThrows(IOException.class, () -> verify(new byte[0]));
    }

    @Test
    void anythingChangedAfterSigningIsRefused() throws Exception {
        var signed = new String(author.sign("0.4.4", CONTENT), StandardCharsets.ISO_8859_1);

        for (var changed : new String[]{"X" + signed.substring(1), "X" + signed, signed.substring(1), signed + "X",
                signed.replace("version 0.4.4", "version 0.4.5"), signed.replace("size 5000", "size 4999"),
                signed.replace("signature ", "signature !")}) {
            assertThrows(IOException.class, () -> verify(changed.getBytes(StandardCharsets.ISO_8859_1)));
        }
    }

    @Test
    void theVersionBelongsToOneRelease() throws Exception {
        var signature = verify(author.sign("0.4.4", CONTENT));

        assertTrue(signature.isFor(new Release("0.4.4", "", null)));
        assertTrue(signature.isFor(new Release("v0.4.4", "", null)));
        assertFalse(signature.isFor(new Release("0.4.4-fix", "", null)));
    }

    private InstallerSignature verify(byte[] installer) throws IOException {
        return InstallerSignature.verify(Files.write(folder.resolve("installer.exe"), installer), author.publicKey());
    }
}
