package kz.newt.eppclient;

import kz.newt.eppclient.command.ContactDisclosure;
import kz.newt.eppclient.command.ContactDisclosureField;
import kz.newt.eppclient.command.ContactPostalType;
import kz.newt.eppclient.command.ContactPhone;
import kz.newt.eppclient.command.ContactStatus;
import kz.newt.eppclient.command.ContactTransferOperation;
import kz.newt.eppclient.command.PostalInfo;
import kz.newt.eppclient.protocol.EppTemplateRenderer;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.namespace.NamespaceContext;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Evidence(level = Evidence.Level.NORMATIVE,
        source = "RFC 5733",
        section = "2.4, 2.5, 2.9, 3.1 and 3.2",
        capturedOrReviewed = "2026-08-14")
class ContactRfc5733Test {
    private final EppCommandFactory commands =
            EppCommandFactories.forSpecification(EppSpecification.KAZNIC_2025_01_01);
    private final EppTemplateRenderer renderer = new EppTemplateRenderer();

    @Test
    void createRendersBothPostalFormsPhoneExtensionsAuthRoidAndDisclosureInSchemaOrder() throws Exception {
        var command = commands.contactCreate()
                .id("sh8013")
                .addPostalInfo(internationalPostal())
                .addPostalInfo(localizedPostal())
                .voice("+1.7035555555", "1234")
                .fax("+1.7035555556", "99")
                .email("jdoe@example.com")
                .authInfo("2fooBAR", "SH8013-REP")
                .disclosure(ContactDisclosure.restrict(Set.of(
                        ContactDisclosureField.NAME_LOCALIZED,
                        ContactDisclosureField.VOICE,
                        ContactDisclosureField.EMAIL)))
                .build();

        Document document = parse(renderer.command(command));
        Map<String, String> ns = namespaces();
        assertEquals(2d, xpath(document, "count(/epp:epp/epp:command/epp:create/contact:create/contact:postalInfo)",
                XPathConstants.NUMBER, ns));
        assertEquals(2d, xpath(document,
                "count(/epp:epp/epp:command/epp:create/contact:create/contact:postalInfo[@type='int']/contact:addr/contact:street)",
                XPathConstants.NUMBER, ns));
        assertEquals("Иван Иванов", xpath(document,
                "string(/epp:epp/epp:command/epp:create/contact:create/contact:postalInfo[@type='loc']/contact:name)",
                XPathConstants.STRING, ns));
        assertEquals("1234", xpath(document,
                "string(/epp:epp/epp:command/epp:create/contact:create/contact:voice/@x)",
                XPathConstants.STRING, ns));
        assertEquals("SH8013-REP", xpath(document,
                "string(/epp:epp/epp:command/epp:create/contact:create/contact:authInfo/contact:pw/@roid)",
                XPathConstants.STRING, ns));
        assertEquals("0", xpath(document,
                "string(/epp:epp/epp:command/epp:create/contact:create/contact:disclose/@flag)",
                XPathConstants.STRING, ns));
        assertEquals(1d, xpath(document,
                "count(/epp:epp/epp:command/epp:create/contact:create/contact:disclose/contact:name[@type='loc'])",
                XPathConstants.NUMBER, ns));
    }

    @Test
    void updateSupportsAllRfcContactChangeGroups() throws Exception {
        var command = commands.contactUpdate()
                .id("sh8013")
                .addStatus(ContactStatus.CLIENT_DELETE_PROHIBITED, "Customer request", "en-US")
                .removeStatus(ContactStatus.CLIENT_TRANSFER_PROHIBITED)
                .addPostalInfo(internationalPostal())
                .addPostalInfo(localizedPostal())
                .voice("+1.7034444444", "42")
                .clearFax()
                .email("john.doe@example.com")
                .newAuthInfo("newSecret", "SH8013-REP")
                .disclosure(ContactDisclosure.allow(Set.of(
                        ContactDisclosureField.ADDRESS_INTERNATIONAL,
                        ContactDisclosureField.FAX)))
                .build();

        Document document = parse(renderer.command(command));
        Map<String, String> ns = namespaces();
        assertEquals(1d, xpath(document,
                "count(/epp:epp/epp:command/epp:update/contact:update/contact:add/contact:status[@s='clientDeleteProhibited'])",
                XPathConstants.NUMBER, ns));
        assertEquals("en-US", xpath(document,
                "string(/epp:epp/epp:command/epp:update/contact:update/contact:add/contact:status/@lang)",
                XPathConstants.STRING, ns));
        assertEquals("Customer request", xpath(document,
                "string(/epp:epp/epp:command/epp:update/contact:update/contact:add/contact:status)",
                XPathConstants.STRING, ns));
        assertEquals(1d, xpath(document,
                "count(/epp:epp/epp:command/epp:update/contact:update/contact:rem/contact:status[@s='clientTransferProhibited'])",
                XPathConstants.NUMBER, ns));
        assertEquals(2d, xpath(document,
                "count(/epp:epp/epp:command/epp:update/contact:update/contact:chg/contact:postalInfo)",
                XPathConstants.NUMBER, ns));
        assertEquals("42", xpath(document,
                "string(/epp:epp/epp:command/epp:update/contact:update/contact:chg/contact:voice/@x)",
                XPathConstants.STRING, ns));
        assertEquals(1d, xpath(document,
                "count(/epp:epp/epp:command/epp:update/contact:update/contact:chg/contact:fax[not(text())])",
                XPathConstants.NUMBER, ns));
        assertEquals("1", xpath(document,
                "string(/epp:epp/epp:command/epp:update/contact:update/contact:chg/contact:disclose/@flag)",
                XPathConstants.STRING, ns));
    }

    @Test
    void queryAndTransformCommandsCoverEveryContactOperation() throws Exception {
        Document check = parse(renderer.command(commands.contactCheck()
                .addId("sh8013").addId("sah8013").build()));
        assertEquals(2d, xpath(check,
                "count(/epp:epp/epp:command/epp:check/contact:check/contact:id)",
                XPathConstants.NUMBER, namespaces()));

        Document info = parse(renderer.command(commands.contactInfo()
                .id("sh8013").authInfo("2fooBAR", "SH8013-REP").build()));
        assertEquals("SH8013-REP", xpath(info,
                "string(/epp:epp/epp:command/epp:info/contact:info/contact:authInfo/contact:pw/@roid)",
                XPathConstants.STRING, namespaces()));

        assertDoesNotThrow(() -> parse(renderer.command(commands.contactDelete().id("sh8013").build())));
        for (ContactTransferOperation operation : ContactTransferOperation.values()) {
            Document transfer = parse(renderer.command(commands.contactTransfer()
                    .operation(operation).id("sh8013").authInfo("2fooBAR", "SH8013-REP").build()));
            assertEquals(operation.value(), xpath(transfer,
                    "string(/epp:epp/epp:command/epp:transfer/@op)",
                    XPathConstants.STRING, namespaces()));
        }
    }

    @Test
    void postalAndDisclosureBoundariesAreEnforcedBeforeRendering() {
        assertThrows(IllegalArgumentException.class, () -> new PostalInfo.Builder()
                .type(ContactPostalType.INTERNATIONAL)
                .name("Иван Иванов").organization("Организация").street("Улица 1")
                .city("Алматы").province("Алматы").postalCode("050000").country("KZ").build());
        assertDoesNotThrow(ContactRfc5733Test::localizedPostal);
        assertThrows(IllegalArgumentException.class, () -> new PostalInfo.Builder()
                .name("John Doe").organization("Example Inc.")
                .streets(java.util.List.of("one", "two", "three", "four"))
                .city("Dulles").province("VA").postalCode("20166").country("US").build());
        assertThrows(IllegalArgumentException.class, () -> new ContactDisclosure(false, Set.of()));
        assertThrows(IllegalArgumentException.class, () ->
                new kz.newt.eppclient.command.ContactStatusChange(
                        ContactStatus.CLIENT_UPDATE_PROHIBITED, null, "en"));
        assertThrows(IllegalArgumentException.class, () -> new ContactPhone("+123.12345678901234"));
        assertThrows(IllegalArgumentException.class, () -> commands.contactCheck().addId("ab"));
        assertThrows(IllegalArgumentException.class, () -> commands.contactCreate()
                .id("sh8013").addPostalInfo(internationalPostal()).addPostalInfo(internationalPostal())
                .email("jdoe@example.com").authInfo("2fooBAR").build());
        assertThrows(IllegalArgumentException.class, () -> commands.contactUpdate()
                .id("sh8013").voice("+1.7035555555").clearVoice().build());
    }

    private static PostalInfo internationalPostal() {
        return new PostalInfo.Builder()
                .type(ContactPostalType.INTERNATIONAL)
                .name("John Doe")
                .organization("Example Inc.")
                .street("123 Example Dr.")
                .addStreet("Suite 100")
                .city("Dulles")
                .province("VA")
                .postalCode("20166-6503")
                .country("US")
                .build();
    }

    private static PostalInfo localizedPostal() {
        return new PostalInfo.Builder()
                .type(ContactPostalType.LOCALIZED)
                .name("Иван Иванов")
                .organization("ТОО Организация")
                .street("улица Абая, 43")
                .city("Семей")
                .province("Абай")
                .postalCode("071400")
                .country("KZ")
                .build();
    }

    private static Document parse(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            return factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
        } catch (Exception exception) {
            throw new AssertionError(exception);
        }
    }

    private static Object xpath(Document document, String expression, javax.xml.namespace.QName type,
                                Map<String, String> namespaces) throws Exception {
        var xpath = XPathFactory.newInstance().newXPath();
        xpath.setNamespaceContext(new NamespaceContext() {
            @Override public String getNamespaceURI(String prefix) {
                return namespaces.getOrDefault(prefix, XMLConstants.NULL_NS_URI);
            }
            @Override public String getPrefix(String namespaceURI) { return null; }
            @Override public Iterator<String> getPrefixes(String namespaceURI) {
                return namespaces.entrySet().stream().filter(entry -> entry.getValue().equals(namespaceURI))
                        .map(Map.Entry::getKey).iterator();
            }
        });
        return xpath.evaluate(expression, document, type);
    }

    private static Map<String, String> namespaces() {
        return Map.of("epp", EppXml.EPP_URI, "contact", EppXml.CONTACT_URI);
    }
}
