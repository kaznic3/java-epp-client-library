package kz.newt.eppclient.command;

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
    public static final int ZONE_KEY = 0x0100;
    public static final int SECURE_ENTRY_POINT = 0x0001;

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

    public byte[] publicKeyBytes() {
        return Base64.getDecoder().decode(publicKey);
    }
}
