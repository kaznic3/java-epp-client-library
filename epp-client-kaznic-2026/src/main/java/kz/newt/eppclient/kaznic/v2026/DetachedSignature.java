package kz.newt.eppclient.kaznic.v2026;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Handling of the detached CMS signature produced outside the client (NCALayer, the НУЦ РК SDK or
 * another tool holding the signer's certificate). GOST signing itself is not done here: the JDK has
 * no GOST 34.10 provider and the registrant's key never belongs on the registrar's side.
 */
public final class DetachedSignature {
    public static final int MAX_FILE_BYTES = 1024 * 1024;
    private static final int MAX_BASE64_CHARS = 4 * ((MAX_FILE_BYTES + 2) / 3);

    private DetachedSignature() {}

    /**
     * Reads a signature file as DER bytes, PEM ({@code -----BEGIN CMS-----} or {@code PKCS7}) or
     * plain Base64 and returns the canonical Base64 text for kz-law-ext:signatureValue.
     */
    public static String readBase64(Path file) throws IOException {
        if (Files.size(file) > MAX_FILE_BYTES)
            throw new IOException("CMS signature file exceeds 1 MiB");
        byte[] bytes;
        try (var input = Files.newInputStream(file)) {
            // Recheck during the read: the file may have grown after Files.size().
            bytes = input.readNBytes(MAX_FILE_BYTES + 1);
        }
        if (bytes.length > MAX_FILE_BYTES)
            throw new IOException("CMS signature file exceeds 1 MiB");
        return readBase64(bytes);
    }

    /** Accepts the bytes of an uploaded DER, PEM or plain Base64 CMS file. */
    public static String readBase64(byte[] bytes) {
        if (bytes == null || bytes.length > MAX_FILE_BYTES)
            throw new IllegalArgumentException("CMS signature exceeds 1 MiB");
        if (bytes.length > 0 && (bytes[0] & 0xFF) == 0x30) {
            return normalizeBase64(Base64.getEncoder().encodeToString(bytes));
        }
        String text = new String(bytes, StandardCharsets.US_ASCII);
        String body = text.replaceAll("-----(BEGIN|END) [A-Z0-9 ]+-----", "");
        return normalizeBase64(body);
    }

    /** Removes whitespace and checks that the value is Base64 of a DER structure (SEQUENCE). */
    public static String normalizeBase64(String value) {
        if (value != null && value.length() > MAX_BASE64_CHARS)
            throw new IllegalArgumentException("signatureValue exceeds the 1 MiB CMS limit");
        if (value == null || value.isBlank())
            throw new IllegalArgumentException("signatureValue must not be empty");
        String compact = value.replaceAll("\\s", "");
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(compact);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("signatureValue must be Base64", exception);
        }
        if (decoded.length > MAX_FILE_BYTES)
            throw new IllegalArgumentException("signatureValue exceeds the 1 MiB CMS limit");
        if (decoded.length < 16 || (decoded[0] & 0xFF) != 0x30)
            throw new IllegalArgumentException(
                    "signatureValue is not a DER-encoded CMS SignedData structure");
        return Base64.getEncoder().encodeToString(decoded);
    }

    public static String sha256Hex(byte[] value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
