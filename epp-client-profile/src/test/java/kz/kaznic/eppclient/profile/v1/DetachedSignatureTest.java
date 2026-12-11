package kz.kaznic.eppclient.profile.v1;

import static kz.kaznic.eppclient.profile.v1.KzFixtures.der;
import static kz.kaznic.eppclient.profile.v1.KzFixtures.derBase64;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Parsing of externally produced CMS signatures and the kz-law-ext digitalSignature. */
class DetachedSignatureTest {
    private static String pem(String label) {
        String body = derBase64();
        return "-----BEGIN "
                + label
                + "-----\r\n"
                + body.substring(0, 16)
                + "\r\n"
                + body.substring(16)
                + "\r\n-----END "
                + label
                + "-----\r\n";
    }

    @Test
    void derBytesBecomeCanonicalBase64() {
        assertEquals(derBase64(), DetachedSignature.readBase64(der()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"CMS", "PKCS7"})
    void pemIsUnwrapped(String label) {
        assertEquals(
                derBase64(),
                DetachedSignature.readBase64(pem(label).getBytes(StandardCharsets.US_ASCII)));
    }

    @Test
    void plainBase64WithWhitespaceIsCompacted() {
        String spaced = " " + derBase64().replaceAll("(.{4})", "$1\n\t") + " ";

        assertEquals(derBase64(), DetachedSignature.normalizeBase64(spaced));
        assertEquals(
                derBase64(),
                DetachedSignature.readBase64(spaced.getBytes(StandardCharsets.US_ASCII)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "hello world!", "not*base64", "AAAA", "MA=="})
    void garbageIsRejected(String value) {
        assertThrows(
                IllegalArgumentException.class, () -> DetachedSignature.normalizeBase64(value));
        assertThrows(
                IllegalArgumentException.class,
                () -> DetachedSignature.readBase64(value.getBytes(StandardCharsets.US_ASCII)));
    }

    @Test
    void base64OfSomethingOtherThanASequenceIsRejected() {
        byte[] notSequence = der();
        notSequence[0] = 0x31;

        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () ->
                                DetachedSignature.normalizeBase64(
                                        Base64.getEncoder().encodeToString(notSequence)));

        assertTrue(failure.getMessage().contains("not a DER-encoded CMS"), failure.getMessage());
        assertThrows(IllegalArgumentException.class, () -> DetachedSignature.normalizeBase64(null));
        assertThrows(
                IllegalArgumentException.class, () -> DetachedSignature.readBase64((byte[]) null));
    }

    @Test
    void oversizedInputIsRejectedBeforeDecoding() {
        byte[] huge = new byte[DetachedSignature.MAX_FILE_BYTES + 1];
        huge[0] = 0x30;
        String hugeText = "A".repeat(4 * ((DetachedSignature.MAX_FILE_BYTES + 2) / 3) + 4);

        assertThrows(IllegalArgumentException.class, () -> DetachedSignature.readBase64(huge));
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> DetachedSignature.normalizeBase64(hugeText));
        assertTrue(failure.getMessage().contains("1 MiB"), failure.getMessage());
    }

    @Test
    void filesAreReadWithinTheLimit(@TempDir Path directory) throws IOException {
        Path der = Files.write(directory.resolve("sig.p7s"), der());
        Path pem = Files.writeString(directory.resolve("sig.pem"), pem("CMS"));
        Path huge = directory.resolve("huge.p7s");
        byte[] content = new byte[DetachedSignature.MAX_FILE_BYTES + 1];
        Arrays.fill(content, (byte) 0x30);
        Files.write(huge, content);

        assertEquals(derBase64(), DetachedSignature.readBase64(der));
        assertEquals(derBase64(), DetachedSignature.readBase64(pem));
        IOException failure =
                assertThrows(IOException.class, () -> DetachedSignature.readBase64(huge));
        assertEquals("CMS signature file exceeds 1 MiB", failure.getMessage());
    }

    @Test
    void signatureHashIsSha256OfTheCanonicalBase64Text() {
        assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                DetachedSignature.sha256Hex("abc".getBytes(StandardCharsets.US_ASCII)));
        assertEquals(
                DetachedSignature.sha256Hex(derBase64().getBytes(StandardCharsets.US_ASCII)),
                DetachedSignature.signatureHash(" " + derBase64() + "\n"));
    }

    @Test
    void digitalSignatureNormalisesAndHidesTheCmsValue() {
        var signature =
                new DigitalSignature(
                        DigitalSignature.ActionType.REGISTRANT_IDENTITY_VERIFICATION,
                        DigitalSignature.DocSpec.REGISTRANT_IDENTITY_CONFIRMATION_V1,
                        DigitalSignature.SignerRole.REGISTRAR,
                        derBase64().substring(0, 8) + "\n" + derBase64().substring(8));

        assertEquals(derBase64(), signature.base64Cms());
        assertEquals(DetachedSignature.signatureHash(derBase64()), signature.sha256());
        String text = signature.toString();
        assertFalse(text.contains(derBase64()), text);
        assertTrue(text.contains("sha256=" + signature.sha256()), text);
        assertTrue(text.contains("signerRole=REGISTRAR"), text);
        assertEquals("REGISTRANT-IDENTITY-VERIFICATION", signature.actionType().wire());
        assertEquals(
                "DOC-SPEC-REGISTRANT-IDENTITY-CONFIRMATION-V1",
                signature.docSpecAlgorithm().wire());
    }

    @Test
    void digitalSignatureRejectsMissingPartsAndGarbage() {
        assertThrows(
                NullPointerException.class,
                () ->
                        new DigitalSignature(
                                null,
                                DigitalSignature.DocSpec.REGISTRANT_IDENTITY_CONFIRMATION_V1,
                                DigitalSignature.SignerRole.REGISTRAR,
                                derBase64()));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new DigitalSignature(
                                DigitalSignature.ActionType.REGISTRANT_IDENTITY_VERIFICATION,
                                DigitalSignature.DocSpec.REGISTRANT_IDENTITY_CONFIRMATION_V1,
                                DigitalSignature.SignerRole.NEW_REGISTRANT,
                                "garbage"));
    }
}
