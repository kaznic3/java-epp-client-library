package kz.nic.epp.kz2026.law;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class KzLawExtensionTest {
    @Test
    void rendersDigitalSignatureAndValidatesHash() {
        var extension = new KzLawExtension("Domain registration", List.of(
                new KzLawExtension.DigitalSignature("REGISTRANT-IDENTITY-CONFIRMATION",
                        "DOC-SPEC-REGISTRANT-IDENTITY-CONFIRMATION-V1", "CURRENT_REGISTRANT", "AQI=")), List.of());
        String xml = extension.toXml("create");
        assertTrue(xml.contains("digitalSignature"));
        assertTrue(extension.validationErrors().isEmpty());

        var response = new KzLawExtension(null, List.of(), List.of(
                new KzLawExtension.SignatureHash("REGISTRANT-IDENTITY-CONFIRMATION", "DOC", "REGISTRAR",
                        "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")));
        assertTrue(response.toResponseXml().contains("signatureHash"));
        assertTrue(response.validationErrors().isEmpty());
    }
}
