package kz.kaznic.eppclient.profile.v1;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import kz.kaznic.eppclient.profile.EppGreeting;
import kz.kaznic.eppclient.xml.ContactWire;
import kz.kaznic.eppclient.xml.DomainWire;
import kz.kaznic.eppclient.xml.HostWire;
import kz.kaznic.eppclient.xml.StandardExtensions;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Shared greetings, sample data and DOM helpers of the .KZ profile tests. */
final class KzFixtures {
    static final String EPP = "urn:ietf:params:xml:ns:epp-1.0";
    static final String KZ_LAW_1 = "urn:kaznic:params:xml:ns:kz-law-ext-1.0";

    private KzFixtures() {}

    static EppGreeting greeting(String... extensions) {
        return new EppGreeting(
                "KZ test",
                Set.of("1.0"),
                Set.of("en"),
                Set.of(ContactWire.CONTACT, DomainWire.DOMAIN, HostWire.HOST),
                Set.of(extensions));
    }

    /** A greeting that advertises every extension the profile implements. */
    static EppGreeting fullGreeting() {
        return greeting(
                ContactExtensionWire.NAMESPACE,
                LawExtensionWire.NAMESPACE,
                ServerLocationWire.NAMESPACE,
                AccountWire.NAMESPACE,
                StandardExtensions.SEC_DNS,
                StandardExtensions.RGP);
    }

    /** An EPP response envelope around the given children of {@code <response>}. */
    static String response(String children) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><response>"
                + children
                + "<trID><clTRID>cl-1</clTRID><svTRID>sv-1</svTRID></trID></response></epp>";
    }

    /** A minimal DER SEQUENCE of 22 bytes: enough for the CMS sanity checks. */
    static byte[] der() {
        byte[] bytes = new byte[22];
        bytes[0] = 0x30;
        bytes[1] = 20;
        for (int i = 2; i < bytes.length; i++) bytes[i] = (byte) (i * 7);
        return bytes;
    }

    static String derBase64() {
        return Base64.getEncoder().encodeToString(der());
    }

    /** Parses XML namespace-aware; fails the test when it is not well-formed. */
    static Document parse(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            return factory.newDocumentBuilder()
                    .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new AssertionError("Not well-formed XML: " + xml, exception);
        }
    }

    static List<Element> elements(Document document, String namespace, String localName) {
        NodeList nodes = document.getElementsByTagNameNS(namespace, localName);
        List<Element> result = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) result.add((Element) nodes.item(i));
        return result;
    }

    static List<Element> children(Element parent, String namespace, String localName) {
        NodeList nodes = parent.getElementsByTagNameNS(namespace, localName);
        List<Element> result = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) result.add((Element) nodes.item(i));
        return result;
    }

    /** The single element with this name; fails when there is none or more than one. */
    static Element element(Document document, String namespace, String localName) {
        List<Element> found = elements(document, namespace, localName);
        assertEquals(1, found.size(), "elements {" + namespace + "}" + localName);
        return found.getFirst();
    }

    static List<String> texts(Document document, String namespace, String localName) {
        return elements(document, namespace, localName).stream()
                .map(Element::getTextContent)
                .toList();
    }
}
