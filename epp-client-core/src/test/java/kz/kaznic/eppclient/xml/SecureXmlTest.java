package kz.kaznic.eppclient.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/** Hardened parsing: no DOCTYPE, no entities, no external resources. */
class SecureXmlTest {
    private static final String CHECK =
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><command><check>"
                    + "<domain:check xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\">"
                    + "<domain:name>example.kz</domain:name></domain:check></check>"
                    + "<clTRID>ABC-1</clTRID></command></epp>";

    @Test
    void ordinaryEppXmlIsParsedNamespaceAware() {
        Document document = SecureXml.parse(CHECK);

        Element root = document.getDocumentElement();
        assertEquals(EppWire.EPP, root.getNamespaceURI());
        assertEquals("epp", root.getLocalName());
        var names = document.getElementsByTagNameNS(DomainWire.DOMAIN, "name");
        assertEquals(1, names.getLength());
        assertEquals("example.kz", names.item(0).getTextContent());
    }

    @Test
    void externalEntityIsRejected() throws Exception {
        // A real file the entity would expand to if the DOCTYPE were honoured; kept in target/.
        Path directory = Files.createDirectories(Path.of("target", "test-xxe"));
        Path secret = Files.writeString(directory.resolve("secret.txt"), "top-secret");
        String xml =
                "<?xml version=\"1.0\"?><!DOCTYPE epp [<!ENTITY xxe SYSTEM \""
                        + secret.toUri()
                        + "\">]><epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\">&xxe;</epp>";

        IllegalArgumentException failure =
                assertThrows(IllegalArgumentException.class, () -> SecureXml.parse(xml));

        assertEquals("Unsafe or invalid XML", failure.getMessage());
        assertFalse(String.valueOf(failure.getCause()).contains("top-secret"));
    }

    @Test
    void billionLaughsIsRejected() {
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\"?><!DOCTYPE lolz [");
        xml.append("<!ENTITY lol0 \"lol\">");
        for (int i = 1; i < 10; i++) {
            xml.append("<!ENTITY lol").append(i).append(" \"");
            for (int j = 0; j < 10; j++) xml.append("&lol").append(i - 1).append(';');
            xml.append("\">");
        }
        xml.append("]><lolz>&lol9;</lolz>");

        assertThrows(IllegalArgumentException.class, () -> SecureXml.parse(xml.toString()));
    }

    @Test
    void internalDoctypeWithoutEntitiesIsRejectedToo() {
        String xml = "<!DOCTYPE epp><epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"/>";

        assertThrows(IllegalArgumentException.class, () -> SecureXml.parse(xml));
    }

    @Test
    void externalDtdIsNotFetched() {
        String xml =
                "<!DOCTYPE epp SYSTEM \"http://127.0.0.1:9/epp.dtd\">"
                        + "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"/>";

        assertThrows(IllegalArgumentException.class, () -> SecureXml.parse(xml));
    }

    @Test
    void xincludeIsNotProcessed() {
        String xml =
                "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\""
                        + " xmlns:xi=\"http://www.w3.org/2001/XInclude\">"
                        + "<xi:include href=\"file:///etc/passwd\" parse=\"text\"/></epp>";

        Document document = SecureXml.parse(xml);

        // The include element stays a plain element; nothing was pulled in.
        assertEquals(
                1,
                document.getElementsByTagNameNS("http://www.w3.org/2001/XInclude", "include")
                        .getLength());
    }

    @Test
    void realisticNestingDepthIsParsed() {
        String xml = "<a>".repeat(40) + "</a>".repeat(40);

        assertEquals("a", SecureXml.parse(xml).getDocumentElement().getNodeName());
    }

    @Test
    void absurdNestingDepthIsRejectedWithoutStackOverflow() {
        // SecureXml sets no depth limit itself; the JDK's jdk.xml.maxElementDepth default applies.
        String xml = "<a>".repeat(100_000) + "</a>".repeat(100_000);

        assertThrows(IllegalArgumentException.class, () -> SecureXml.parse(xml));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not xml", "<epp>", "<a></b>", "<a/><b/>"})
    void malformedXmlIsRejected(String xml) {
        assertThrows(IllegalArgumentException.class, () -> SecureXml.parse(xml));
    }

    @Test
    void serializeAddsDeclarationAndCompactFormAddsNoWhitespace() {
        Document document = SecureXml.parse("<a><b>1</b><c/></a>");

        String formatted = SecureXml.serialize(document);
        String compact = SecureXml.serializeCompact(document);

        assertTrue(formatted.startsWith("<?xml"), formatted);
        assertTrue(compact.startsWith("<?xml"), compact);
        assertTrue(compact.endsWith("<a><b>1</b><c/></a>"), compact);
    }

    @Test
    void newDocumentIsEmptyAndNamespaceAware() {
        Document document = SecureXml.newDocument();
        document.appendChild(document.createElementNS(EppWire.EPP, "epp"));

        assertEquals(EppWire.EPP, document.getDocumentElement().getNamespaceURI());
    }

    @Test
    void rewriteNamespacesMovesElementsAndAttributesKeepingPrefixes() {
        String xml =
                "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\" xmlns:old=\"urn:old\">"
                        + "<old:value old:flag=\"1\">x</old:value></epp>";

        String rewritten = SecureXml.rewriteNamespaces(xml, Map.of("urn:old", "urn:new"));

        Document document = SecureXml.parse(rewritten);
        Element value = (Element) document.getElementsByTagNameNS("urn:new", "value").item(0);
        assertEquals("old:value", value.getNodeName());
        assertEquals("1", value.getAttributeNS("urn:new", "flag"));
        assertEquals(0, document.getElementsByTagNameNS("urn:old", "value").getLength());
    }

    @Test
    void rewriteWithoutReplacementsReturnsTheInputUnchanged() {
        String xml = "not even parsed";

        assertSame(xml, SecureXml.rewriteNamespaces(xml, Map.of()));
    }
}
