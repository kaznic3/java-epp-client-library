package kz.newt.eppclient.command;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Derives DS data from a DNSKEY so that registrars do not have to copy digests by hand: the key tag
 * algorithm of RFC 4034 appendix B and the DS digest of RFC 4034 section 5.1.4 (owner name in
 * canonical wire form followed by the DNSKEY RDATA). GOST R 34.11-94 (digest type 3, RFC 5933) is
 * not provided by the JDK; such DS records must be computed by DNSSEC tooling and entered directly.
 */
public final class DnssecTools {
    private DnssecTools() {}

    /**
     * Computes the RFC 4034 key tag, including the special RSAMD5 algorithm.
     *
     * @param key DNSKEY fields and public key bytes
     * @return unsigned 16-bit key tag
     * @throws IllegalArgumentException if an RSAMD5 public key has fewer than three bytes
     * @throws NullPointerException if key is null
     */
    public static int keyTag(KeyData key) {
        byte[] rdata = rdata(key);
        if (key.algorithm() == 1) {
            byte[] publicKey = key.publicKeyBytes();
            if (publicKey.length < 3) throw new IllegalArgumentException("RSAMD5 key is too short");
            return ((publicKey[publicKey.length - 3] & 0xFF) << 8)
                    | (publicKey[publicKey.length - 2] & 0xFF);
        }
        long accumulator = 0;
        for (int i = 0; i < rdata.length; i++) {
            int value = rdata[i] & 0xFF;
            accumulator += (i & 1) == 1 ? value : (long) value << 8;
        }
        accumulator += (accumulator >> 16) & 0xFFFF;
        return (int) (accumulator & 0xFFFF);
    }

    /**
     * Derives a DS record by hashing the canonical owner name followed by DNSKEY RDATA.
     *
     * @param domain Unicode or ASCII owner domain name
     * @param key DNSKEY to reference in the DS record
     * @param digestType 1 for SHA-1, 2 for SHA-256, or 4 for SHA-384
     * @return DS data with an uppercase hexadecimal digest and the original key
     * @throws UnsupportedOperationException if digestType is 3 (GOST)
     * @throws IllegalArgumentException if the domain, key or digest type is invalid
     * @throws IllegalStateException if the selected digest algorithm is unavailable
     * @throws NullPointerException if key is null
     */
    public static DsData ds(String domain, KeyData key, int digestType) {
        String algorithm =
                switch (digestType) {
                    case 1 -> "SHA-1";
                    case 2 -> "SHA-256";
                    case 4 -> "SHA-384";
                    case 3 ->
                            throw new UnsupportedOperationException(
                                    "GOST R 34.11-94 digests (RFC 5933) are not available in the"
                                            + " JDK; compute the DS with DNSSEC tooling");
                    default ->
                            throw new IllegalArgumentException(
                                    "Unknown DS digest type " + digestType);
                };
        try {
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            digest.update(canonicalName(DomainNames.normalize(domain, "domain name")));
            digest.update(rdata(key));
            return new DsData(
                    keyTag(key),
                    key.algorithm(),
                    digestType,
                    HexFormat.of().withUpperCase().formatHex(digest.digest()),
                    key);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(algorithm + " is not available", exception);
        }
    }

    static byte[] rdata(KeyData key) {
        byte[] publicKey = key.publicKeyBytes();
        byte[] result = new byte[4 + publicKey.length];
        result[0] = (byte) (key.flags() >> 8);
        result[1] = (byte) key.flags();
        result[2] = (byte) key.protocol();
        result[3] = (byte) key.algorithm();
        System.arraycopy(publicKey, 0, result, 4, publicKey.length);
        return result;
    }

    static byte[] canonicalName(String asciiName) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        for (String label : asciiName.split("\\.")) {
            byte[] bytes = label.getBytes(StandardCharsets.US_ASCII);
            output.write(bytes.length);
            output.writeBytes(bytes);
        }
        output.write(0);
        return output.toByteArray();
    }
}
