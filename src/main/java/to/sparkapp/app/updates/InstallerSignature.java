package to.sparkapp.app.updates;

import java.io.EOFException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * What the last lines of an installer say about the bytes before them, signed with the author's key by the Gradle task
 * {@code createInstaller}. The version is signed too, so an old installer cannot come back as a newer release.
 *
 * @param version the {@code app.version} the installer was built with, which is the release's tag as well
 * @param size    the number of bytes before those lines
 * @param sha256  their checksum in hexadecimal
 */
record InstallerSignature(String version, long size, String sha256) {
    private static final String MARKER = "\nSPARK-SIGNATURE\n";
    private static final int LONGEST = 1024;
    private static final Pattern FORMAT = Pattern.compile(
            "(version (\\S{1,100})\\nsize (\\d{1,12})\\nsha256 ([0-9a-f]{64})\\n)signature (\\S+)\\s*");

    /**
     * Checks a whole installer.
     *
     * @param publicKey the author's public key in Base64
     * @throws IOException when the installer is damaged, not signed, or signed by someone else
     */
    static InstallerSignature verify(Path installer, String publicKey) throws IOException {
        try (var file = new RandomAccessFile(installer.toFile(), "r")) {
            var tail = new byte[(int) Math.min(LONGEST, file.length())];
            file.seek(file.length() - tail.length);
            file.readFully(tail);

            var text = new String(tail, StandardCharsets.ISO_8859_1);
            var start = text.lastIndexOf(MARKER);

            if (start < 0) {
                throw new IOException("The installer is not signed");
            }

            var signature = read(text.substring(start + MARKER.length()), publicKey);
            var size = file.length() - tail.length + start;

            if (signature.size() != size || !signature.sha256().equals(checksum(installer, size))) {
                throw new IOException("The installer was changed after it was signed");
            }

            return signature;
        }
    }

    private static InstallerSignature read(String text, String publicKey) throws IOException {
        var match = FORMAT.matcher(text);

        if (!match.matches()) {
            throw new IOException("The installer's signature is damaged");
        }

        if (!isSigned(match.group(1), match.group(5), publicKey)) {
            throw new IOException("The installer is not signed by Spark's author");
        }

        return new InstallerSignature(match.group(2), Long.parseLong(match.group(3)), match.group(4));
    }

    boolean isFor(Release release) {
        return version.equals(release.tag().replaceFirst("^v(?=\\d)", ""));
    }

    private static String checksum(Path file, long size) throws IOException {
        try (var content = Files.newInputStream(file)) {
            var digest = MessageDigest.getInstance("SHA-256");
            var buffer = new byte[64 * 1024];
            var left = size;

            while (left > 0) {
                var read = content.read(buffer, 0, (int) Math.min(buffer.length, left));

                if (read < 0) {
                    throw new EOFException("The installer became shorter while it was read");
                }

                digest.update(buffer, 0, read);
                left -= read;
            }

            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException(missing);
        }
    }

    private static boolean isSigned(String statement, String signature, String publicKey) throws IOException {
        try {
            var key = new X509EncodedKeySpec(Base64.getDecoder().decode(publicKey));
            var verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(KeyFactory.getInstance("Ed25519").generatePublic(key));
            verifier.update(statement.getBytes(StandardCharsets.UTF_8));

            return verifier.verify(Base64.getDecoder().decode(signature));
        } catch (GeneralSecurityException | IllegalArgumentException unreadable) {
            throw new IOException("The installer's signature cannot be checked", unreadable);
        }
    }
}
