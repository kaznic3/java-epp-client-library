package kz.kaznic.eppclient.profile.v1;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Reads and normalizes detached CMS signatures produced by an external signing application, such as
 * NCALayer or the НУЦ РК SDK. Signature generation remains external because the JDK has no GOST
 * 34.10 provider and the registrar application does not hold the registrant's private key.
 */
public final class DetachedSignature {
    /** Largest accepted CMS signature, 1 MiB. */
    public static final int MAX_FILE_BYTES = 1024 * 1024;

    private static final int MAX_BASE64_CHARS = 4 * ((MAX_FILE_BYTES + 2) / 3);

    private DetachedSignature() {}

    /**
     * Reads a signature file as DER bytes, PEM ({@code -----BEGIN CMS-----} or {@code PKCS7}) or
     * plain Base64 and returns the canonical Base64 text for kz-law-ext:signatureValue.
     *
     * @param file signature file of at most {@link #MAX_FILE_BYTES} bytes
     * @return canonical Base64 of the DER structure
     * @throws IOException if the file cannot be read or exceeds the limit
     * @throws IllegalArgumentException if the content is not a DER-encoded CMS structure
     */
    public static String readBase64(Path file) throws IOException {
        if (Files.size(file) > MAX_FILE_BYTES)
            throw new IOException("CMS signature file exceeds 1 MiB");
        byte[] bytes;
        try (var input = Files.newInputStream(file)) {
            // The size limit also applies during reading because the file may grow after
            // Files.size().
            bytes = input.readNBytes(MAX_FILE_BYTES + 1);
        }
        if (bytes.length > MAX_FILE_BYTES)
            throw new IOException("CMS signature file exceeds 1 MiB");
        return readBase64(bytes);
    }

    /**
     * Accepts the bytes of an uploaded DER, PEM or plain Base64 CMS file.
     *
     * @param bytes file content of at most {@link #MAX_FILE_BYTES} bytes
     * @return canonical Base64 of the DER structure
     * @throws IllegalArgumentException if bytes is null, too large, or not a DER-encoded CMS
     *     structure
     */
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

    /**
     * Removes whitespace and checks that the value is Base64 of a DER structure (SEQUENCE).
     *
     * @param value Base64 text, possibly with whitespace
     * @return canonical Base64 without whitespace
     * @throws IllegalArgumentException if value is blank, not Base64, too large, or does not decode
     *     to a DER SEQUENCE of at least 16 bytes
     */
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

    /**
     * Computes signatureHash the way domain:info reports it: SHA-256 of the canonical Base64 text
     * of the signature (ASCII), not of the decoded DER bytes. Verified against the registry test
     * server.
     *
     * @param base64Cms signature in Base64, possibly with whitespace
     * @return lower-case hexadecimal digest
     * @throws IllegalArgumentException if the value is not Base64 of a DER structure
     */
    public static String signatureHash(String base64Cms) {
        return sha256Hex(normalizeBase64(base64Cms).getBytes(StandardCharsets.US_ASCII));
    }

    /**
     * Computes a SHA-256 digest as lower-case hexadecimal text.
     *
     * @param value bytes to hash
     * @return lower-case hexadecimal digest
     * @throws IllegalStateException if SHA-256 is unavailable
     */
    public static String sha256Hex(byte[] value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
