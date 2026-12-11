package kz.kaznic.eppclient.command;

import java.util.Base64;

/**
 * RFC 5910 secDNS:keyData: the DNSKEY RDATA of RFC 4034 section 2. The Zone Key flag (bit 7, value
 * 256) must be set; 257 also sets the Secure Entry Point bit (KSK). The protocol is always 3.
 *
 * @param flags DNSKEY flags value.
 * @param protocol DNSKEY protocol value.
 * @param algorithm DNSKEY algorithm value.
 * @param publicKey Base64-encoded DNSKEY public key.
 */
public record KeyData(int flags, int protocol, int algorithm, String publicKey) {
    /** Zone Key flag (bit 7); required in every DNSKEY sent to the registry. */
    public static final int ZONE_KEY = 0x0100;

    /** Secure Entry Point flag (bit 15), set for a key signing key. */
    public static final int SECURE_ENTRY_POINT = 0x0001;

    /**
     * Validates the DNSKEY fields and removes whitespace from the public key.
     *
     * @throws IllegalArgumentException if the flags lack the Zone Key bit, the protocol is not 3,
     *     the algorithm is invalid, or the key is not nonempty Base64
     */
    public KeyData {
        DnssecRules.unsignedShort(flags, "flags");
        if ((flags & ZONE_KEY) == 0)
            throw new IllegalArgumentException("DNSKEY flags must have the Zone Key bit (256)");
        if (protocol != 3)
            throw new IllegalArgumentException("DNSKEY protocol must be 3 (RFC 4034 2.1.2)");
        DnssecRules.algorithm(algorithm);
        publicKey = CommandValidation.required(publicKey, "pubKey").replaceAll("\\s", "");
        try {
            if (Base64.getDecoder().decode(publicKey).length == 0)
                throw new IllegalArgumentException("pubKey is empty");
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("pubKey must be Base64", exception);
        }
    }

    /**
     * Decodes the public key.
     *
     * @return new array with the raw key bytes
     */
    public byte[] publicKeyBytes() {
        return Base64.getDecoder().decode(publicKey);
    }
}
