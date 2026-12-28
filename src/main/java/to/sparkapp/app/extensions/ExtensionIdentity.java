package to.sparkapp.app.extensions;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * The browser keeps an extension's data under its ID, which is a hash of the manifest's "key" or, without one, of
 * the folder's path. A key made of the old path therefore keeps the ID, and the data, in another folder.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class ExtensionIdentity {
    private static final String MANIFEST = "manifest.json";
    private static final String KEY = "key";
    private static final int ID_BYTES = 16;
    private static final ObjectMapper JSON = new ObjectMapper();

    /** Makes the copy keep the ID it had in the previous folder; returns false when that is not possible. */
    static boolean keep(String id, Path previous, Path copy) throws IOException {
        var manifest = manifest(copy);
        if (manifest.hasNonNull(KEY)) {
            return id.equals(idOfKey(manifest.path(KEY).asText()));
        }

        var key = Base64.getEncoder().encodeToString(previous.toString().getBytes(StandardCharsets.UTF_16LE));
        if (!id.equals(idOfKey(key))) {
            return false;
        }

        writeKey(copy, manifest, key);
        return true;
    }

    /** A new version comes without the key that Spark added, so it takes over the key of the installed one. */
    static void carryOver(Path installed, Path updated) throws IOException {
        var key = manifest(installed).path(KEY);
        if (key.isTextual()) {
            writeKey(updated, manifest(updated), key.asText());
        }
    }

    private static void writeKey(Path directory, ObjectNode manifest, String key) throws IOException {
        manifest.put(KEY, key);
        ExtensionFiles.writeAtomically(directory.resolve(MANIFEST),
                JSON.writerWithDefaultPrettyPrinter().writeValueAsString(manifest));
        new ExtensionPreparationMarker(directory).refreshHash(MANIFEST);
    }

    private static ObjectNode manifest(Path directory) throws IOException {
        if (JSON.readTree(directory.resolve(MANIFEST).toFile()) instanceof ObjectNode manifest) {
            return manifest;
        }

        throw new IOException("The extension manifest is not a JSON object");
    }

    /** The first half of the hash, written with the letters a–p instead of hexadecimal digits. */
    private static String idOfKey(String key) {
        byte[] bytes;
        try {
            bytes = Base64.getMimeDecoder().decode(key);
        } catch (IllegalArgumentException error) {
            // The browser rejects such a key too, so the extension has no ID to keep.
            return "";
        }

        var hash = sha256(bytes);
        var id = new StringBuilder();
        for (var index = 0; index < ID_BYTES; index++) {
            id.append((char) ('a' + ((hash[index] >> 4) & 0xF)));
            id.append((char) ('a' + (hash[index] & 0xF)));
        }

        return id.toString();
    }

    private static byte[] sha256(byte[] bytes) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(bytes);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }
}
