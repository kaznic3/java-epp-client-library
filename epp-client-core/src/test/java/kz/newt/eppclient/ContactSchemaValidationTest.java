package kz.newt.eppclient;

import kz.newt.eppclient.command.ContactDisclosure;
import kz.newt.eppclient.command.ContactDisclosureField;
import kz.newt.eppclient.command.ContactPostalType;
import kz.newt.eppclient.command.ContactResidenceDetails;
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
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Проверяет отрендеренный contact XML по официальным XSD из IANA XML Registry
 * и по нормализованной копии формальной схемы contact-ext 1.0. Расширение epp
 * <extension> в epp-1.0.xsd описано как any strict, поэтому блок
 * contact-ext:create/update валидируется той же цепочкой схем.
 */
@Evidence(level = Evidence.Level.NORMATIVE,
        source = "IANA XML Registry (epp-1.0, eppcom-1.0, contact-1.0) and "
                + "docs/references/kaznic/contact-ext-1.0.txt section 6 normalized copy",
        section = "fixtures/xsd, corrections listed in fixture-manifest.json",
        capturedOrReviewed = "2026-08-14")
class ContactSchemaValidationTest {
    /** ИИН/БИН с корректной контрольной цифрой, безопасное тестовое значение. */
    static final String VALID_KZ_ID = "123456789013";

    private static final Schema SCHEMA = loadSchema();
    private final EppTemplateRenderer renderer = new EppTemplateRenderer();
    private final EppCommandFactory commands2025 =
            EppCommandFactories.forSpecification(EppSpecification.KAZNIC_2025_01_01);
    private final kz.newt.eppclient.spec.v20260601.KazNicCommandFactory commands2026 =
            EppCommandFactories.kazNic2026();

    @Test
    void standardContactCommandsValidateAgainstIanaSchemas() {
        validate(renderer.command(commands2025.contactCheck().addId("sh8013").addId("sah8013").build()));
        validate(renderer.command(commands2025.contactInfo()
                .id("sh8013").authInfo("2fooBAR", "SH8013-REP").build()));
        validate(renderer.command(commands2025.contactDelete().id("sh8013").build()));
        for (ContactTransferOperation operation : ContactTransferOperation.values()) {
            validate(renderer.command(commands2025.contactTransfer()
                    .operation(operation).id("sh8013").authInfo("2fooBAR", "SH8013-REP").build()));
        }
        validate(renderer.command(commands2025.contactCreate()
                .id("sh8013")
                .addPostalInfo(internationalPostal())
                .addPostalInfo(localizedPostal())
                .voice("+1.7035555555", "1234")
                .fax("+1.7035555556")
                .email("jdoe@example.com")
                .authInfo("2fooBAR", "SH8013-REP")
                .disclosure(ContactDisclosure.restrict(Set.of(
                        ContactDisclosureField.VOICE, ContactDisclosureField.EMAIL)))
                .build()));
        validate(renderer.command(commands2025.contactUpdate()
                .id("sh8013")
                .addStatus(ContactStatus.CLIENT_DELETE_PROHIBITED)
                .removeStatus(ContactStatus.CLIENT_TRANSFER_PROHIBITED)
                .postalInfo(internationalPostal())
                .voice("+1.7034444444")
                .clearFax()
                .email("john.doe@example.com")
                .newAuthInfo("newSecret")
                .build()));
    }

    @Test
    void kaznic2026CommandsValidateIncludingTheResidenceExtension() {
        validate(renderer.command(commands2026.contactCreate()
                .id("org8013")
                .addPostalInfo(internationalPostal())
                .addPostalInfo(localizedPostal())
                .voice("+7.7172000000", "12")
                .fax("+7.7172000001")
                .email("org@example.kz")
                .authInfo("2fooBAR")
                .residenceDetails(new ContactResidenceDetails("KZ", "BIN", VALID_KZ_ID))
                .build()));
        validate(renderer.command(commands2026.contactUpdate()
                .id("org8013")
                .postalInfo(localizedPostal())
                .replaceResidenceDetails(new ContactResidenceDetails("KZ", "IIN", VALID_KZ_ID))
                .build()));
        validate(renderer.command(commands2026.contactUpdate()
                .id("org8013")
                .residenceDetails("US", "SSN", "123-45-6789")
                .build()));
    }

    @Test
    void residenceDetailsElementOrderFollowsTheNormalizedSchema() throws Exception {
        Document document = parse(renderer.command(commands2026.contactUpdate()
                .id("org8013")
                .residenceDetails("KZ", "IIN", VALID_KZ_ID)
                .build()));
        Map<String, String> ns = Map.of("epp", EppXml.EPP_URI,
                "contact-ext", EppXml.CONTACT_EXTENSION_URI);
        assertEquals("KZ", xpath(document,
                "string(/epp:epp/epp:command/epp:extension/contact-ext:update"
                        + "/contact-ext:residenceDetails/@country)", XPathConstants.STRING, ns));
        assertEquals(1d, xpath(document,
                "count(/epp:epp/epp:command/epp:extension/contact-ext:update/contact-ext:residenceDetails"
                        + "/contact-ext:externalIdType[following-sibling::contact-ext:externalIdValue])",
                XPathConstants.NUMBER, ns));
        assertEquals("IIN", xpath(document,
                "string(/epp:epp/epp:command/epp:extension/contact-ext:update"
                        + "/contact-ext:residenceDetails/contact-ext:externalIdType)",
                XPathConstants.STRING, ns));
    }

    private static void validate(String xml) {
        try {
            SCHEMA.newValidator().validate(
                    new javax.xml.transform.dom.DOMSource(parse(xml)));
        } catch (Exception exception) {
            throw new AssertionError("XML does not validate against the normative schemas:\n"
                    + xml, exception);
        }
    }

    private static Schema loadSchema() {
        try {
            SchemaFactory factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            String[] resources = {"/fixtures/xsd/eppcom-1.0.xsd", "/fixtures/xsd/epp-1.0.xsd",
                    "/fixtures/xsd/contact-1.0.xsd", "/fixtures/xsd/contact-ext-1.0-normalized.xsd"};
            StreamSource[] sources = new StreamSource[resources.length];
            for (int index = 0; index < resources.length; index++) {
                var stream = ContactSchemaValidationTest.class.getResourceAsStream(resources[index]);
                if (stream == null) throw new AssertionError("Missing schema resource " + resources[index]);
                sources[index] = new StreamSource(stream, resources[index]);
            }
            return factory.newSchema(sources);
        } catch (Exception exception) {
            throw new AssertionError("Cannot compile the normative schema set", exception);
        }
    }

    private static PostalInfo internationalPostal() {
        return new PostalInfo.Builder()
                .type(ContactPostalType.INTERNATIONAL)
                .name("John Doe").organization("Example Inc.")
                .street("123 Example Dr.").addStreet("Suite 100")
                .city("Dulles").province("VA").postalCode("20166-6503").country("US")
                .build();
    }

    private static PostalInfo localizedPostal() {
        return new PostalInfo.Builder()
                .type(ContactPostalType.LOCALIZED)
                .name("Иван Иванов").organization("ТОО Организация")
                .street("улица Абая, 43")
                .city("Семей").province("Абай").postalCode("071400").country("KZ")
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
}
