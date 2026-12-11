package kz.kaznic.eppclient.command;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** DS records and key tags computed from a DNSKEY, checked against RFC 4034 and RFC 4509. */
class DnssecToolsTest {
    /** DNSKEY of dskey.example.com from RFC 4034 section 5.4 and RFC 4509 section 2.3. */
    static final KeyData RFC_KEY =
            new KeyData(
                    256,
                    3,
                    5,
                    "AQOeiiR0GOMYkDshWoSKz9Xz fwJr1AYtsmx3TGkJaNXVbfi/ 2pHm822aJ5iI9BMzNXxeYCmZ"
                            + " DRD99WYwYqUSdjMmmAphXdvx egXd/M5+X7OrzKBaMbCVdFLU"
                            + " Uh6DhweJBjEVv5f2wwjM9Xzc nOf+EPbtG9DMBmADjFDc2w/r ljwvFw==");

    @Test
    void keyTagMatchesRfc4034() {
        assertEquals(60485, DnssecTools.keyTag(RFC_KEY));
    }

    @Test
    void sha1DigestMatchesRfc4034() {
        DsData ds = DnssecTools.ds("dskey.example.com", RFC_KEY, 1);

        assertEquals(60485, ds.keyTag());
        assertEquals(5, ds.algorithm());
        assertEquals(1, ds.digestType());
        assertEquals("2BB183AF5F22588179A53B0A98631FAD1A292118", ds.digest());
        assertSame(RFC_KEY, ds.keyData());
    }

    @Test
    void sha256DigestMatchesRfc4509() {
        DsData ds = DnssecTools.ds("DSKEY.example.com", RFC_KEY, 2);

        assertEquals(
                "D4B7D520E7BB5F0F67674A0CCEB1E3E0614B93C4F9E99B8383F6A1E4469DA50A", ds.digest());
    }

    @Test
    void sha384DigestHasTheExpectedLength() {
        assertEquals(96, DnssecTools.ds("example.kz", RFC_KEY, 4).digest().length());
    }

    @Test
    void gostAndUnknownDigestTypesAreRefused() {
        assertThrows(
                UnsupportedOperationException.class,
                () -> DnssecTools.ds("example.kz", RFC_KEY, 3));
        assertThrows(
                IllegalArgumentException.class, () -> DnssecTools.ds("example.kz", RFC_KEY, 9));
    }

    @Test
    void ownerNameIsValidated() {
        assertThrows(
                IllegalArgumentException.class, () -> DnssecTools.ds("bad_name.kz", RFC_KEY, 2));
    }

    @Test
    void canonicalNameIsLengthPrefixedLabels() {
        assertArrayEquals(
                new byte[] {2, 'a', 'b', 2, 'k', 'z', 0}, DnssecTools.canonicalName("ab.kz"));
    }

    @Test
    void dsDigestIsUpperCasedAndWhitespaceIsRemoved() {
        String digest = "e2d3c916f6deeac73294e8268fb58850 \n44a833fc5459588f4a9184cfc41a5766";

        DsData ds = new DsData(12345, 13, 2, digest);

        assertEquals(
                "E2D3C916F6DEEAC73294E8268FB5885044A833FC5459588F4A9184CFC41A5766", ds.digest());
    }

    @Test
    void dsDigestLengthMustMatchTheDigestType() {
        IllegalArgumentException failure =
                assertThrows(IllegalArgumentException.class, () -> new DsData(1, 8, 2, "ABCD"));

        assertEquals("digest type 2 requires 64 hex characters, got 4", failure.getMessage());
        // Unknown digest types only need an even number of hex digits.
        assertEquals("ABCD", new DsData(1, 8, 200, "abcd").digest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"XYZ0", "ABC", ""})
    void dsDigestMustBeHex(String digest) {
        assertThrows(IllegalArgumentException.class, () -> new DsData(1, 8, 200, digest));
    }

    @Test
    void dsNumericFieldsAreRangeChecked() {
        String sha1 = "2BB183AF5F22588179A53B0A98631FAD1A292118";
        assertThrows(IllegalArgumentException.class, () -> new DsData(-1, 8, 1, sha1));
        assertThrows(IllegalArgumentException.class, () -> new DsData(65_536, 8, 1, sha1));
        assertThrows(IllegalArgumentException.class, () -> new DsData(1, 0, 1, sha1));
        assertThrows(IllegalArgumentException.class, () -> new DsData(1, 255, 1, sha1));
        assertThrows(IllegalArgumentException.class, () -> new DsData(1, 8, 0, sha1));
        assertThrows(IllegalArgumentException.class, () -> new DsData(1, 8, 256, sha1));
        assertEquals(65_535, new DsData(65_535, 254, 1, sha1).keyTag());
    }

    @Test
    void keyDataRequiresZoneKeyFlagProtocolThreeAndBase64() {
        String key = "AwEAAQ==";
        assertEquals(257, new KeyData(257, 3, 13, key).flags());
        assertThrows(IllegalArgumentException.class, () -> new KeyData(1, 3, 13, key));
        assertThrows(IllegalArgumentException.class, () -> new KeyData(70_000, 3, 13, key));
        assertThrows(IllegalArgumentException.class, () -> new KeyData(256, 4, 13, key));
        assertThrows(IllegalArgumentException.class, () -> new KeyData(256, 3, 0, key));
        assertThrows(IllegalArgumentException.class, () -> new KeyData(256, 3, 13, "not base64!"));
        assertThrows(IllegalArgumentException.class, () -> new KeyData(256, 3, 13, " "));
    }

    @Test
    void keyDataPublicKeyLosesWhitespace() {
        KeyData key = new KeyData(256, 3, 13, " AwEA\nAQ== ");

        assertEquals("AwEAAQ==", key.publicKey());
        assertArrayEquals(new byte[] {3, 1, 0, 1}, key.publicKeyBytes());
    }

    @Test
    void secDnsCreateNeedsExactlyOneInterface() {
        DsData ds = DnssecTools.ds("example.kz", RFC_KEY, 2);

        assertEquals(1, SecDnsCreate.ds(ds).dsData().size());
        assertThrows(IllegalArgumentException.class, SecDnsCreate::ds);
        assertThrows(
                IllegalArgumentException.class,
                () -> new SecDnsCreate(null, java.util.List.of(ds), java.util.List.of(RFC_KEY)));
        assertThrows(
                IllegalArgumentException.class,
                () -> new SecDnsCreate(0, java.util.List.of(ds), java.util.List.of()));
    }

    @Test
    void secDnsUpdateRules() {
        DsData ds = DnssecTools.ds("example.kz", RFC_KEY, 2);
        java.util.List<DsData> one = java.util.List.of(ds);
        java.util.List<KeyData> key = java.util.List.of(RFC_KEY);
        java.util.List<DsData> noDs = java.util.List.of();
        java.util.List<KeyData> noKeys = java.util.List.of();

        assertEquals(one, SecDnsUpdate.addDs(ds).addDs());
        assertEquals(one, SecDnsUpdate.removeDs(ds).removeDs());
        assertEquals(true, SecDnsUpdate.removeAllRecords().removeAll());
        assertThrows(
                IllegalArgumentException.class,
                () -> new SecDnsUpdate(false, true, one, noKeys, noDs, noKeys, null));
        assertThrows(
                IllegalArgumentException.class,
                () -> new SecDnsUpdate(false, false, noDs, noKeys, one, key, null));
        assertThrows(
                IllegalArgumentException.class,
                () -> new SecDnsUpdate(true, false, noDs, noKeys, noDs, noKeys, null));
        assertEquals(
                600, new SecDnsUpdate(false, false, noDs, noKeys, noDs, noKeys, 600).maxSigLife());
    }
}
