package kz.kaznic.eppclient.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.w3c.dom.Document;

/** Credentials, identity values and signatures never reach diagnostic XML. */
class XmlRedactorTest {
    private static String text(Document document, String namespace, String localName) {
        return document.getElementsByTagNameNS(namespace, localName).item(0).getTextContent();
    }

    @Test
    void loginPasswordsAreMaskedAndTheClientIdIsKept() {
        String login =
                SessionXml.login(
                        "registrar-1",
                        "old-secret-1",
                        "new-secret-2",
                        List.of(DomainWire.DOMAIN),
                        List.of(),
                        "en");

        String redacted = XmlRedactor.redact(login);

        assertFalse(redacted.contains("old-secret-1"), redacted);
        assertFalse(redacted.contains("new-secret-2"), redacted);
        Document document = SecureXml.parse(redacted);
        assertEquals("***", text(document, EppWire.EPP, "pw"));
        assertEquals("***", text(document, EppWire.EPP, "newPW"));
        assertEquals("registrar-1", text(document, EppWire.EPP, "clID"));
        assertEquals(DomainWire.DOMAIN, text(document, EppWire.EPP, "objURI"));
    }

    @Test
    void authInfoPasswordIsMaskedInsideObjectNamespaces() {
        String xml =
                "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><command><info>"
                        + "<domain:info xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\">"
                        + "<domain:name>example.kz</domain:name>"
                        + "<domain:authInfo><domain:pw roid=\"R-1\">auth-secret</domain:pw>"
                        + "</domain:authInfo></domain:info></info>"
                        + "<clTRID>T-1</clTRID></command></epp>";

        String redacted = XmlRedactor.redact(xml);

        assertFalse(redacted.contains("auth-secret"), redacted);
        Document document = SecureXml.parse(redacted);
        assertEquals("***", text(document, DomainWire.DOMAIN, "pw"));
        assertEquals("example.kz", text(document, DomainWire.DOMAIN, "name"));
        assertEquals("T-1", text(document, EppWire.EPP, "clTRID"));
        // Attributes of a masked element survive; only its content is replaced.
        assertTrue(redacted.contains("roid=\"R-1\""), redacted);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "clPW",
                "pw",
                "newPW",
                "password",
                "externalIdValue",
                "signatureValue",
                "signatureHash"
            })
    void everySecretElementIsMaskedInAnyNamespace(String element) {
        String xml =
                "<root xmlns:x=\"urn:example:ext\"><x:"
                        + element
                        + ">s3cr3t-value</x:"
                        + element
                        + "><x:other>visible</x:other></root>";

        String redacted = XmlRedactor.redact(xml);

        assertFalse(redacted.contains("s3cr3t-value"), redacted);
        assertTrue(redacted.contains("***"), redacted);
        assertTrue(redacted.contains("visible"), redacted);
    }

    @Test
    void nestedSecretContentIsReplacedAsAWhole() {
        String xml = "<root><password><part>a</part><part>b</part></password></root>";

        String redacted = XmlRedactor.redact(xml);

        assertFalse(redacted.contains("<part>"), redacted);
        assertEquals("***", SecureXml.parse(redacted).getDocumentElement().getTextContent().trim());
    }

    @Test
    void documentWithoutSecretsKeepsItsContent() {
        String xml = "<root><name>example.kz</name><!-- note --><![CDATA[raw]]></root>";

        Document document = SecureXml.parse(XmlRedactor.redact(xml));

        assertEquals("example.kz", document.getElementsByTagName("name").item(0).getTextContent());
        assertTrue(document.getDocumentElement().getTextContent().contains("raw"));
    }

    @Test
    void elementNamesAreMatchedExactly() {
        String xml = "<root><pwHint>hint</pwHint><PW>upper</PW></root>";

        String redacted = XmlRedactor.redact(xml);

        assertTrue(redacted.contains("hint"), redacted);
        assertTrue(redacted.contains("upper"), redacted);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "<pw>secret", "<!DOCTYPE x><x><pw>secret</pw></x>"})
    void unparsableInputIsHiddenRatherThanEchoed(String xml) {
        assertEquals("[XML hidden: redaction failed]", XmlRedactor.redact(xml));
    }
}
