package to.sparkapp.app.updates;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.util.Base64;
import java.util.HexFormat;

/** Signs test installers with a throwaway key, in the format of the Gradle task createInstaller. */
final class SignedInstaller {
    private final KeyPair keys;

    SignedInstaller() throws GeneralSecurityException {
        keys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
    }

    String publicKey() {
        return Base64.getEncoder().encodeToString(keys.getPublic().getEncoded());
    }

    /** The installer with its signature at the end. */
    byte[] sign(String version, byte[] content) throws GeneralSecurityException, IOException {
        var checksum = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        var statement = "version %s\nsize %d\nsha256 %s\n".formatted(version, content.length, checksum);
        var signer = Signature.getInstance("Ed25519");
        signer.initSign(keys.getPrivate());
        signer.update(statement.getBytes());

        var signed = new ByteArrayOutputStream();
        signed.write(content);
        signed.write(("\nSPARK-SIGNATURE\n" + statement + "signature ").getBytes());
        signed.write(Base64.getEncoder().encode(signer.sign()));
        signed.write('\n');

        return signed.toByteArray();
    }
}
