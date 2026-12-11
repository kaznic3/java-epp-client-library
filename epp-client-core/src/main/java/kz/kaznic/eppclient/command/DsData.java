package kz.kaznic.eppclient.command;

import java.util.Locale;

/**
 * RFC 5910 secDNS:dsData: a DS record (RFC 4034 section 5) for the delegation. Digest types: 1
 * SHA-1, 2 SHA-256 (RFC 4509), 3 GOST R 34.11-94 (RFC 5933), 4 SHA-384 (RFC 6605). The optional key
 * data carries the DNSKEY the DS was computed from.
 *
 * @param keyTag DNSKEY key tag calculated for the DNSSEC key.
 * @param algorithm DNSSEC algorithm number.
 * @param digestType Digest algorithm number.
 * @param digest Digest of the DNSKEY record in hexadecimal form.
 * @param keyData Optional DNSKEY public key data accompanying the DS digest.
 */
public record DsData(int keyTag, int algorithm, int digestType, String digest, KeyData keyData) {
    /**
     * Validates numeric fields and normalizes the digest to uppercase hexadecimal without
     * whitespace. Known digest types must have their defined digest length.
     *
     * @throws IllegalArgumentException if a numeric field or digest is invalid
     */
    public DsData {
        DnssecRules.unsignedShort(keyTag, "keyTag");
        DnssecRules.algorithm(algorithm);
        if (digestType < 1 || digestType > 255)
            throw new IllegalArgumentException("digestType must be 1..255");
        digest = CommandValidation.required(digest, "digest").replaceAll("\\s", "");
        if (!digest.matches("(?i)([0-9a-f]{2})+"))
            throw new IllegalArgumentException("digest must be hexadecimal");
        digest = digest.toUpperCase(Locale.ROOT);
        int expected = DnssecRules.digestHexLength(digestType);
        if (expected > 0 && digest.length() != expected)
            throw new IllegalArgumentException(
                    "digest type "
                            + digestType
                            + " requires "
                            + expected
                            + " hex characters, got "
                            + digest.length());
    }

    /**
     * Creates DS data without embedding its DNSKEY.
     *
     * @param keyTag unsigned 16-bit DNSKEY key tag
     * @param algorithm DNSSEC algorithm number
     * @param digestType digest algorithm number from 1 to 255
     * @param digest nonempty hexadecimal digest, with optional whitespace
     * @throws IllegalArgumentException if a numeric field or digest is invalid
     */
    public DsData(int keyTag, int algorithm, int digestType, String digest) {
        this(keyTag, algorithm, digestType, digest, null);
    }
}
