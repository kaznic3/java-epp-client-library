package kz.newt.eppclient;

import kz.newt.eppclient.protocol.EppTemplateRenderer;
import kz.newt.eppclient.command.*;
import org.junit.jupiter.api.Test;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import javax.xml.namespace.NamespaceContext;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import java.io.StringReader;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Iterator;

import static org.junit.jupiter.api.Assertions.*;

@Evidence(level = Evidence.Level.NORMATIVE, source = "RFC 5730/5731/5732/5733 and project KazNIC extensions",
        section = "Command syntax and element ordering", capturedOrReviewed = "2026-08-13")
class EppTemplateRendererTest {
    private final EppTemplateRenderer renderer = new EppTemplateRenderer();

    @Test
    void everyFactoryCommandHasAWellFormedTemplate() throws Exception {
        for (EppSpecification specification : EppSpecification.values()) {
            EppCommandFactory factory = EppCommandFactories.forSpecification(specification);
            PostalInfo postal = postal("Test Person", "Example LLC");
            List<EppCommand<?>> commands = List.of(
                    contactCreate(factory, postal),
                    factory.contactCheck().addId("CONTACT-1").build(),
                    factory.contactUpdate().id("CONTACT-1").email("new@example.kz").build(),
                    factory.contactDelete().id("CONTACT-1").build(),
                    factory.contactInfo().id("CONTACT-1").build(),
                    factory.contactTransfer().operation(ContactTransferOperation.QUERY)
                            .id("CONTACT-1").authInfo("secret").build(),
                    factory.domainCheck().addName("example.kz").build(),
                    factory.domainCreate().name("example.kz").registrant("CONTACT-1")
                            .addNameServer("ns1.example.kz").authInfo("secret").build(),
                    factory.domainUpdate().name("example.kz").newAuthInfo("new-secret").build(),
                    factory.domainDelete().name("example.kz").build(),
                    factory.domainInfo().name("example.kz").build(),
                    factory.domainRenew().name("example.kz")
                            .currentExpirationDate(LocalDate.of(2027, 1, 1)).build(),
                    factory.domainTransfer().operation(DomainTransferOperation.QUERY)
                            .name("example.kz").authInfo("secret").build(),
                    factory.domainRestoreRequest().name("example.kz").build(),
                    factory.hostCheck().addName("ns1.example.kz").build(),
                    factory.hostCreate().name("ns1.example.kz")
                            .addAddress(IpVersion.V4, "192.0.2.1").build(),
                    factory.hostUpdate().name("ns1.example.kz")
                            .addStatus(HostStatus.CLIENT_UPDATE_PROHIBITED).build(),
                    factory.hostDelete().name("ns1.example.kz").build(),
                    factory.hostInfo().name("ns1.example.kz").build(),
                    factory.accountInfo().build(), factory.pollRequest(), factory.pollAck("123")
            );
            for (EppCommand<?> command : commands) {
                assertWellFormed(renderer.command(command), command.operation());
            }
        }
    }

    @Test
    void controlStructuresLeaveNoBlankLinesInTheWireXml() {
        for (EppSpecification specification : EppSpecification.values()) {
            EppCommandFactory factory = EppCommandFactories.forSpecification(specification);
            List<EppCommand<?>> commands = List.of(
                    contactCreate(factory, postal("Test Person", "Example LLC")),
                    factory.contactUpdate().id("CONTACT-1").email("new@example.kz").build(),
                    factory.contactUpdate().id("CONTACT-1").clearVoice().clearFax()
                            .disclosure(ContactDisclosure.restrict(java.util.Set.of(
                                    ContactDisclosureField.VOICE, ContactDisclosureField.EMAIL)))
                            .build(),
                    factory.contactCheck().addId("CONTACT-1").build(),
                    factory.domainCreate().name("example.kz").registrant("CONTACT-1")
                            .addNameServer("ns1.example.kz").authInfo("secret").build(),
                    factory.domainUpdate().name("example.kz")
                            .dnsSec(new DnsSecUpdate.Builder().removeAll().build()).build(),
                    factory.domainUpdate().name("example.kz")
                            .dnsSec(new DnsSecUpdate.Builder()
                                    .addDsData(new DnsSecDsData(12345, 12, 3, "AABB", null)).build())
                            .build(),
                    factory.hostCreate().name("ns1.example.kz")
                            .addAddress(IpVersion.V4, "192.0.2.1").build(),
                    factory.accountInfo().build(),
                    factory.pollRequest());
            for (EppCommand<?> command : commands) {
                String xml = renderer.command(command);
                assertTrue(xml.lines().noneMatch(String::isBlank),
                        () -> "@if/@for оставили пустые строки в " + command.operation() + ":\n" + xml);
            }
        }
    }

    @Test
    void oneCommandKeepsItsTransactionIdAcrossCanonicalAndNegotiatedPreviews() {
        var factory = EppCommandFactories.forSpecification(EppSpecification.KAZNIC_2026_06_01);
        EppCommand<?> command = factory.domainInfo().name("example.kz").build();

        String canonical = renderer.command(command);
        String negotiated = new EppTemplateRenderer().command(command, EppNamespaces.canonical());
        assertEquals(canonical, negotiated);

        EppCommand<?> separateCommand = factory.domainInfo().name("example.kz").build();
        assertNotEquals(canonical, renderer.command(separateCommand));
    }

    @Test
    void contactResidenceCanBeCreatedAndUpdatedIn2026() throws Exception {
        var factory = new kz.newt.eppclient.spec.v20260601.KazNicCommandFactory();
        var create = factory.contactCreate().id("ORG-1").postalInfo(postal("Legal Representative", "Example LLC"))
                .email("org@example.kz").voice("+7.7172000000").fax("+7.7000000000").authInfo("secret")
                .residenceDetails("KZ", "BIN", validBin("12345678901"))
                .build();
        String createXml = renderer.command(create);
        assertTrue(createXml.contains("<contact:org>Example LLC</contact:org>"));
        assertTrue(createXml.contains("<contact:name>Legal Representative</contact:name>"));
        assertTrue(createXml.contains("<contact:fax>+7.7000000000</contact:fax>"));
        assertTrue(createXml.contains("<contact-ext:create"));
        assertWellFormed(createXml, "contact create residence");

        var update = factory.contactUpdate().id("ORG-1")
                .residenceDetails("US", "SSN", "123-45-6789")
                .build();
        String updateXml = renderer.command(update);
        assertTrue(updateXml.contains("<contact-ext:update"));
        assertTrue(updateXml.contains("country=\"US\""));
        assertWellFormed(updateXml, "contact update residence");
        assertEquals(java.util.Set.of(EppXml.CONTACT_EXTENSION_URI), update.requiredExtensionUris());
    }

    private static ContactCreate contactCreate(EppCommandFactory factory, PostalInfo postal) {
        ContactCreate.Builder<?> builder = factory.contactCreate().id("CONTACT-1").postalInfo(postal)
                .email("test@example.kz").voice("+7.7172000000").fax("+7.7172000001").authInfo("secret");
        if (builder instanceof kz.newt.eppclient.spec.v20260601.ContactCreate.Builder current) {
            current.residenceDetails("KZ", "BIN", validBin("12345678901"));
        }
        return builder.build();
    }

    @Test
    void invalidKazakhstanExternalIdIsRejected() {
        var factory = new kz.newt.eppclient.spec.v20260601.KazNicCommandFactory();
        assertThrows(IllegalArgumentException.class, () -> factory.contactUpdate().id("CONTACT-1")
                .residenceDetails("KZ", "IIN", "123456789012").build());
    }

    @Test
    void kazNicDomainExtensionsUseSpecificationSpecificUris() throws Exception {
        var create2025 = new kz.newt.eppclient.spec.v20250101.KazNicCommandFactory().domainCreate()
                .name("example.kz").registrant("CONTACT-1").authInfo("secret")
                .serverLocation(new ServerLocation("Abai 43", "Semey", "Abai"))
                .registrationPurpose("Company website").build();
        String oldXml = renderer.command(create2025);
        assertTrue(oldXml.contains(EppXml.KZ_LAW_EXTENSION_1_URI));
        assertTrue(oldXml.contains(EppXml.SERVER_LOCATION_EXTENSION_URI));
        assertWellFormed(oldXml, "2025 domain extensions");

        var update2026 = new kz.newt.eppclient.spec.v20260601.KazNicCommandFactory().domainUpdate()
                .name("example.kz").registrationPurpose("New purpose")
                .addDigitalSignature(DomainSignerRole.CURRENT_REGISTRANT, "AQID")
                .build();
        String newXml = renderer.command(update2026);
        assertTrue(newXml.contains(EppXml.KZ_LAW_EXTENSION_2_URI));
        assertTrue(newXml.contains("signerRole=\"CURRENT_REGISTRANT\""));
        assertTrue(newXml.contains("<kz-law-ext:signatureValue"));
        assertWellFormed(newXml, "2026 domain signature");
    }

    @Test
    void negotiatedAliasesAreRenderedDirectlyAndExtensionOrderIsStable() throws Exception {
        var command = new kz.newt.eppclient.spec.v20260601.KazNicCommandFactory().domainCreate()
                .name("operator.kz").registrant("CONTACT-1").authInfo("secret")
                .serverLocation(new ServerLocation("Street", "City", "Region"))
                .registrationPurpose("Registry test")
                .dnsSec(new DnsSecCreate.Builder().addKeyData(
                        new DnsSecKeyData(257, 3, 13, "AQID")).build()).build();
        EppNamespaces namespaces = EppNamespaces.of(Map.of(
                EppXml.SERVER_LOCATION_EXTENSION_URI, "http://www.nic.kz/srvloc-1.0",
                EppXml.KZ_LAW_EXTENSION_2_URI, "http://www.nic.kz/kz-law-ext-2.0",
                EppXml.DNSSEC_EXTENSION_URI, EppXml.DNSSEC_EXTENSION_URI));
        Document document = parse(renderer.command(command, namespaces));
        Element extension = (Element) xpath(document, "/epp:epp/epp:command/epp:extension",
                XPathConstants.NODE, Map.of("epp", EppXml.EPP_URI));
        List<Element> children = new java.util.ArrayList<>();
        for (var node = extension.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element) children.add(element);
        }
        assertEquals(List.of("create", "create", "create"),
                children.stream().map(Element::getLocalName).toList());
        assertEquals(List.of("http://www.nic.kz/srvloc-1.0",
                        "http://www.nic.kz/kz-law-ext-2.0", EppXml.DNSSEC_EXTENSION_URI),
                children.stream().map(Element::getNamespaceURI).toList());
        assertEquals(1d, xpath(document, "count(/epp:epp/epp:command/epp:create/domain:create)",
                XPathConstants.NUMBER, Map.of("epp", EppXml.EPP_URI, "domain", EppXml.DOMAIN_URI)));
    }

    @Test
    void addingAndRemovingSameValueIsRejected() {
        var factory = new kz.newt.eppclient.spec.v20260601.KazNicCommandFactory();
        assertThrows(IllegalArgumentException.class, () -> factory.domainUpdate().name("example.kz")
                .addNameServer("ns1.example.kz").removeNameServer("ns1.example.kz").build());
        assertThrows(IllegalArgumentException.class, () -> factory.hostUpdate().name("ns1.example.kz")
                .addAddress(IpVersion.V4, "192.0.2.1")
                .removeAddress(IpVersion.V4, "192.0.2.1").build());
    }

    private static PostalInfo postal(String name, String organization) {
        return new PostalInfo.Builder().name(name).organization(organization).street("Abai 43")
                .city("Semey").province("Abai").postalCode("071400").country("KZ").build();
    }

    private static String validBin(String firstElevenDigits) {
        int[][] weights = {
                {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11},
                {3, 4, 5, 6, 7, 8, 9, 10, 11, 1, 2}
        };
        int checksum = weighted(firstElevenDigits, weights[0]);
        if (checksum == 10) checksum = weighted(firstElevenDigits, weights[1]);
        if (checksum == 10) throw new IllegalArgumentException("Test prefix cannot form a BIN");
        return firstElevenDigits + checksum;
    }

    private static int weighted(String value, int[] weights) {
        int sum = 0;
        for (int index = 0; index < weights.length; index++) {
            sum += (value.charAt(index) - '0') * weights[index];
        }
        return sum % 11;
    }

    private static void assertWellFormed(String xml, String message) throws Exception {
        assertDoesNotThrow(() -> parse(xml), message);
    }

    private static Document parse(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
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
