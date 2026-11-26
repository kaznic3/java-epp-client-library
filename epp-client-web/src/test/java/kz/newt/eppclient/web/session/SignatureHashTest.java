package kz.newt.eppclient.web.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import kz.newt.eppclient.kaznic.v2026.DetachedSignature;
import kz.newt.eppclient.kaznic.v2026.DigitalSignature;
import org.junit.jupiter.api.Test;

class SignatureHashTest {
    /** DER SEQUENCE { signedData OID, [0] { INTEGER 1 } }: 18 bytes, enough for the CMS checks. */
    private static final String CMS = "MBAGCSqGSIb3DQEHAqADAgEB";

    /** SHA-256 of the ASCII text {@link #CMS} (sha256sum of the Base64 string). */
    private static final String TEXT_HASH =
            "abf6d0b692e9e4ecbe870d5fd8f6a36707f5ec2a024144606f9c082acfa6842a";

    /** SHA-256 of the decoded DER bytes: what the client wrongly showed before. */
    private static final String DER_HASH =
            "6072dc8b1c3dfa9b379fe72cde2c4290b24ad1050cf85c673f2719da91dc3d37";

    @Test
    void signatureHashIsTakenOverTheBase64TextLikeTheRegistryDoes() {
        // testepp.nic.kz returned signatureHash = SHA-256 of the uploaded Base64 text (26.11.2026).
        assertEquals(TEXT_HASH, DetachedSignature.signatureHash(CMS));
        assertEquals(DER_HASH, DetachedSignature.sha256Hex(Base64.getDecoder().decode(CMS)));
        assertNotEquals(DER_HASH, DetachedSignature.signatureHash(CMS));
    }

    @Test
    void whitespaceAndPemWrappingDoNotChangeTheHash() {
        String wrapped = "MBAGCSqGSIb3\r\nDQEHAqADAgEB\n";
        assertEquals(TEXT_HASH, DetachedSignature.signatureHash(wrapped));
        String pem = "-----BEGIN CMS-----\n" + wrapped + "-----END CMS-----\n";
        String uploaded = DetachedSignature.readBase64(pem.getBytes(StandardCharsets.US_ASCII));
        assertEquals(TEXT_HASH, DetachedSignature.signatureHash(uploaded));
        String der = DetachedSignature.readBase64(Base64.getDecoder().decode(CMS));
        assertEquals(TEXT_HASH, DetachedSignature.signatureHash(der));
    }

    @Test
    void digitalSignatureReportsTheRegistrySignatureHash() {
        DigitalSignature signature =
                new DigitalSignature(
                        DigitalSignature.ActionType.REGISTRANT_IDENTITY_VERIFICATION,
                        DigitalSignature.DocSpec.values()[0],
                        DigitalSignature.SignerRole.values()[0],
                        " " + CMS + "\n");
        assertEquals(TEXT_HASH, signature.sha256());
    }
}
