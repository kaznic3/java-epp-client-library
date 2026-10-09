package kz.newt.eppclient.command;

import java.util.Map;

/** Value ranges from RFC 4034 appendix A and RFC 5933 used by the secDNS models. */
public final class DnssecRules {
    /** DNSSEC algorithm numbers and mnemonics; 12 is ECC-GOST from RFC 5933. */
    public static final Map<Integer, String> ALGORITHMS =
            Map.ofEntries(
                    Map.entry(1, "RSAMD5"),
                    Map.entry(3, "DSA"),
                    Map.entry(5, "RSASHA1"),
                    Map.entry(6, "DSA-NSEC3-SHA1"),
                    Map.entry(7, "RSASHA1-NSEC3-SHA1"),
                    Map.entry(8, "RSASHA256"),
                    Map.entry(10, "RSASHA512"),
                    Map.entry(12, "ECC-GOST"),
                    Map.entry(13, "ECDSAP256SHA256"),
                    Map.entry(14, "ECDSAP384SHA384"),
                    Map.entry(15, "ED25519"),
                    Map.entry(16, "ED448"));

    /** DS digest types: 1 SHA-1, 2 SHA-256, 3 GOST R 34.11-94 (RFC 5933), 4 SHA-384. */
    public static final Map<Integer, String> DIGEST_TYPES =
            Map.of(1, "SHA-1", 2, "SHA-256", 3, "GOST R 34.11-94", 4, "SHA-384");

    private DnssecRules() {}

    static void unsignedShort(int value, String name) {
        if (value < 0 || value > 65_535)
            throw new IllegalArgumentException(name + " must be 0..65535");
    }

    static void algorithm(int value) {
        // 0 and 255 are reserved (RFC 4034 A.1); 253/254 are private algorithms.
        if (value < 1 || value > 254)
            throw new IllegalArgumentException("DNSSEC algorithm must be 1..254");
    }

    /** Expected hex length of a DS digest, or 0 when the digest type is not known here. */
    static int digestHexLength(int digestType) {
        return switch (digestType) {
            case 1 -> 40;
            case 2, 3 -> 64;
            case 4 -> 96;
            default -> 0;
        };
    }
}
