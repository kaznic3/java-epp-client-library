package kz.kaznic.eppclient.profile.v1;

import static kz.kaznic.eppclient.profile.v1.KzFixtures.EPP;
import static kz.kaznic.eppclient.profile.v1.KzFixtures.KZ_LAW_1;
import static kz.kaznic.eppclient.profile.v1.KzFixtures.children;
import static kz.kaznic.eppclient.profile.v1.KzFixtures.derBase64;
import static kz.kaznic.eppclient.profile.v1.KzFixtures.element;
import static kz.kaznic.eppclient.profile.v1.KzFixtures.elements;
import static kz.kaznic.eppclient.profile.v1.KzFixtures.fullGreeting;
import static kz.kaznic.eppclient.profile.v1.KzFixtures.greeting;
import static kz.kaznic.eppclient.profile.v1.KzFixtures.parse;
import static kz.kaznic.eppclient.profile.v1.KzFixtures.texts;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.net.IDN;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import kz.kaznic.eppclient.EppClientException;
import kz.kaznic.eppclient.command.CommandExtension;
import kz.kaznic.eppclient.command.DomainDelete;
import kz.kaznic.eppclient.command.DomainInfo;
import kz.kaznic.eppclient.command.DsData;
import kz.kaznic.eppclient.command.EppCommand;
import kz.kaznic.eppclient.command.ResidenceDetails;
import kz.kaznic.eppclient.command.RgpRestore;
import kz.kaznic.eppclient.command.SecDnsCreate;
import kz.kaznic.eppclient.command.SecDnsUpdate;
import kz.kaznic.eppclient.command.TransferAction;
import kz.kaznic.eppclient.profile.EppGreeting;
import kz.kaznic.eppclient.xml.ContactWire;
import kz.kaznic.eppclient.xml.DomainWire;
import kz.kaznic.eppclient.xml.EppCodec;
import kz.kaznic.eppclient.xml.HostWire;
import kz.kaznic.eppclient.xml.RgpWire;
import kz.kaznic.eppclient.xml.SecDnsWire;
import kz.kaznic.eppclient.xml.XmlRedactor;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/** Commands encoded by the .KZ codec: RFC elements, registry extensions and redaction. */
class KzCodecMarshalTest {
    private static final EppCodec CODEC = new Profile().codec();
    private static final String AUTH = "Auth-Secret-71";
    private static final String IIN = "880101300123";

    private final CommandFactory commands = new Profile().commands();

    private static String xml(EppCommand<?> command, EppGreeting greeting)
            throws EppClientException {
        return CODEC.marshal(command, greeting);
    }

    private static Document document(EppCommand<?> command, EppGreeting greeting)
            throws EppClientException {
        return parse(xml(command, greeting));
    }

    private static DigitalSignature signature(DigitalSignature.SignerRole role) {
        return new DigitalSignature(
                DigitalSignature.ActionType.REGISTRANT_IDENTITY_VERIFICATION,
                DigitalSignature.DocSpec.REGISTRANT_IDENTITY_CONFIRMATION_V1,
                role,
                derBase64());
    }

    @Test
    void domainCheckListsEveryNameInTheDomainNamespace() throws Exception {
        var check = commands.domainCheck().name("Example.KZ").name("пример.қаз").build();

        Document document = document(check, fullGreeting());

        assertEquals(EPP, document.getDocumentElement().getNamespaceURI());
        assertEquals("epp", document.getDocumentElement().getLocalName());
        element(document, DomainWire.DOMAIN, "check");
        assertEquals(
                List.of("example.kz", IDN.toASCII("пример.қаз").toLowerCase(Locale.ROOT)),
                texts(document, DomainWire.DOMAIN, "name"));
        assertTrue(element(document, EPP, "clTRID").getTextContent().startsWith("epp-"));
    }

    @Test
    void domainInfoSendsTheAuthInfoButTheRedactedFormHidesIt() throws Exception {
        DomainInfo info =
                commands.domainInfo()
                        .name("example.kz")
                        .hosts(DomainInfo.Hosts.DEL)
                        .authInfo(AUTH)
                        .build();

        String xml = xml(info, fullGreeting());
        Document document = parse(xml);
        String redacted = XmlRedactor.redact(xml);

        assertEquals("del", element(document, DomainWire.DOMAIN, "name").getAttribute("hosts"));
        assertEquals(AUTH, element(document, DomainWire.DOMAIN, "pw").getTextContent());
        assertFalse(redacted.contains(AUTH), redacted);
        assertEquals("***", element(parse(redacted), DomainWire.DOMAIN, "pw").getTextContent());
    }

    @Test
    void domainCreateCarriesPurposeServerLocationAndSecDns() throws Exception {
        var create =
                commands.domainCreate()
                        .name("example.kz")
                        .years(2)
                        .nameserver("ns1.example.kz")
                        .nameserver("ns2.example.kz")
                        .registrant("reg-001")
                        .contact("admin", "adm-001")
                        .contact("tech", "tech-001")
                        .authInfo(AUTH)
                        .extension(new RegistrationPurpose("  Online \n  shop "))
                        .extension(new ServerLocation("Abai 10", "Almaty", "Almaty region"))
                        .extension(SecDnsCreate.ds(new DsData(12345, 13, 2, "ab".repeat(32))))
                        .build();

        String xml = xml(create, fullGreeting());
        Document document = parse(xml);

        Element period = element(document, DomainWire.DOMAIN, "period");
        assertEquals("y", period.getAttribute("unit"));
        assertEquals("2", period.getTextContent());
        assertEquals(
                List.of("ns1.example.kz", "ns2.example.kz"),
                texts(document, DomainWire.DOMAIN, "hostObj"));
        assertEquals(
                "reg-001", element(document, DomainWire.DOMAIN, "registrant").getTextContent());
        assertEquals(2, elements(document, DomainWire.DOMAIN, "contact").size());

        Element purpose = element(document, LawExtensionWire.NAMESPACE, "registration-purpose");
        assertEquals("Online shop", purpose.getTextContent());
        assertEquals("create", ((Element) purpose.getParentNode()).getLocalName());
        assertEquals(List.of("Abai 10"), texts(document, ServerLocationWire.NAMESPACE, "street"));
        assertEquals(List.of("Almaty"), texts(document, ServerLocationWire.NAMESPACE, "city"));
        assertEquals(List.of("Almaty region"), texts(document, ServerLocationWire.NAMESPACE, "sp"));
        element(document, ServerLocationWire.NAMESPACE, "create");
        assertEquals("12345", element(document, SecDnsWire.NAMESPACE, "keyTag").getTextContent());
        assertEquals(
                "AB".repeat(32),
                element(document, SecDnsWire.NAMESPACE, "digest").getTextContent());
        assertFalse(XmlRedactor.redact(xml).contains(AUTH));
    }

    @Test
    void registryExtensionsUseTheirStablePrefixes() throws Exception {
        var create =
                commands.domainCreate()
                        .name("example.kz")
                        .registrant("reg-001")
                        .authInfo(AUTH)
                        .extension(new RegistrationPurpose("Blog"))
                        .extension(new ServerLocation("Abai 10", "Almaty", "Almaty"))
                        .build();

        Document document = document(create, fullGreeting());

        assertEquals(
                "kz-law-ext", element(document, LawExtensionWire.NAMESPACE, "create").getPrefix());
        assertEquals(
                "srvloc", element(document, ServerLocationWire.NAMESPACE, "create").getPrefix());
    }

    @Test
    void kzLawOnePointZeroIsUsedWhenOnlyItIsAdvertised() throws Exception {
        EppGreeting greeting = greeting(ContactExtensionWire.NAMESPACE, KZ_LAW_1);
        var create =
                commands.domainCreate()
                        .name("example.kz")
                        .registrant("reg-001")
                        .authInfo(AUTH)
                        .extension(new RegistrationPurpose("Blog"))
                        .build();
        var update =
                commands.domainUpdate()
                        .name("example.kz")
                        .extension(new RegistrationPurpose("Shop"))
                        .build();

        String createXml = xml(create, greeting);
        String updateXml = xml(update, greeting);

        assertEquals(
                "Blog",
                element(parse(createXml), KZ_LAW_1, "registration-purpose").getTextContent());
        element(parse(updateXml), KZ_LAW_1, "update");
        // The root may still declare the 2.0 prefix; no element may use it.
        assertTrue(elements(parse(createXml), LawExtensionWire.NAMESPACE, "*").isEmpty());
        assertTrue(elements(parse(updateXml), LawExtensionWire.NAMESPACE, "*").isEmpty());
        assertTrue(elements(parse(updateXml), KZ_LAW_1, "digitalSignatures").isEmpty());
    }

    @Test
    void kzLawTwoPointZeroIsPreferredWhenBothAreAdvertised() throws Exception {
        var create =
                commands.domainCreate()
                        .name("example.kz")
                        .registrant("reg-001")
                        .authInfo(AUTH)
                        .extension(new RegistrationPurpose("Blog"))
                        .build();

        String xml = xml(create, greeting(KZ_LAW_1, "http://nic.kz/kz-law-ext-2.0"));

        element(parse(xml), "http://nic.kz/kz-law-ext-2.0", "create");
        assertTrue(elements(parse(xml), KZ_LAW_1, "*").isEmpty(), xml);
    }

    @Test
    void signaturesNeedKzLawTwoPointZero() {
        var update =
                commands.domainUpdate()
                        .name("example.kz")
                        .extension(signature(DigitalSignature.SignerRole.CURRENT_REGISTRANT))
                        .build();

        EppClientException failure =
                assertThrows(EppClientException.class, () -> xml(update, greeting(KZ_LAW_1)));

        assertTrue(failure.getMessage().contains("need 2.0"), failure.getMessage());
    }

    @Test
    void kzLawOnePointZeroLimitsThePurposeTo255Characters() throws Exception {
        String longPurpose = "p".repeat(256);
        var create =
                commands.domainCreate()
                        .name("example.kz")
                        .registrant("reg-001")
                        .authInfo(AUTH)
                        .extension(new RegistrationPurpose(longPurpose))
                        .build();

        assertThrows(EppClientException.class, () -> xml(create, greeting(KZ_LAW_1)));
        assertEquals(
                longPurpose,
                element(
                                document(create, fullGreeting()),
                                LawExtensionWire.NAMESPACE,
                                "registration-purpose")
                        .getTextContent());
    }

    @Test
    void purposeWithoutAdvertisedKzLawIsRefused() {
        var create =
                commands.domainCreate()
                        .name("example.kz")
                        .registrant("reg-001")
                        .authInfo(AUTH)
                        .extension(new RegistrationPurpose("Blog"))
                        .build();

        EppClientException failure =
                assertThrows(
                        EppClientException.class,
                        () -> xml(create, greeting(ContactExtensionWire.NAMESPACE)));

        assertTrue(failure.getMessage().contains("kz-law-ext"), failure.getMessage());
    }

    @Test
    void domainUpdateCarriesSignaturesThatTheRedactedFormHides() throws Exception {
        String spaced = derBase64().substring(0, 10) + "\n  " + derBase64().substring(10);
        var current =
                new DigitalSignature(
                        DigitalSignature.ActionType.REGISTRANT_IDENTITY_VERIFICATION,
                        DigitalSignature.DocSpec.REGISTRANT_IDENTITY_CONFIRMATION_V1,
                        DigitalSignature.SignerRole.CURRENT_REGISTRANT,
                        spaced);
        var update =
                commands.domainUpdate()
                        .name("example.kz")
                        .extension(new RegistrationPurpose("Blog"))
                        .extension(current)
                        .extension(signature(DigitalSignature.SignerRole.NEW_REGISTRANT))
                        .build();

        String xml = xml(update, fullGreeting());
        Document document = parse(xml);

        assertEquals(
                List.of("Blog"),
                texts(document, LawExtensionWire.NAMESPACE, "registration-purpose"));
        List<Element> signatures =
                elements(document, LawExtensionWire.NAMESPACE, "digitalSignature");
        assertEquals(2, signatures.size());
        assertEquals(
                "REGISTRANT-IDENTITY-VERIFICATION",
                signatures.getFirst().getAttribute("actionType"));
        List<Element> values = elements(document, LawExtensionWire.NAMESPACE, "signatureValue");
        assertEquals(derBase64(), values.getFirst().getTextContent());
        assertEquals(
                "DOC-SPEC-REGISTRANT-IDENTITY-CONFIRMATION-V1",
                values.getFirst().getAttribute("docSpecAlg"));
        assertEquals("CURRENT_REGISTRANT", values.get(0).getAttribute("signerRole"));
        assertEquals("NEW_REGISTRANT", values.get(1).getAttribute("signerRole"));

        String redacted = XmlRedactor.redact(xml);
        assertFalse(redacted.contains(derBase64()), redacted);
        assertEquals(
                List.of("***", "***"),
                texts(parse(redacted), LawExtensionWire.NAMESPACE, "signatureValue"));
    }

    @Test
    void domainUpdateEncodesRfcChangesAndSecDnsRemoval() throws Exception {
        var update =
                commands.domainUpdate()
                        .name("example.kz")
                        .addNameserver("ns3.example.kz")
                        .removeNameserver("ns1.example.kz")
                        .addContact("tech", "tech-002")
                        .removeStatus("clientHold")
                        .registrant("reg-002")
                        .authInfo(AUTH)
                        .extension(SecDnsUpdate.removeAllRecords())
                        .build();

        String xml = xml(update, fullGreeting());
        Document document = parse(xml);

        Element add = element(document, DomainWire.DOMAIN, "add");
        assertEquals(
                "ns3.example.kz",
                children(add, DomainWire.DOMAIN, "hostObj").getFirst().getTextContent());
        Element remove = element(document, DomainWire.DOMAIN, "rem");
        assertEquals(
                "clientHold",
                children(remove, DomainWire.DOMAIN, "status").getFirst().getAttribute("s"));
        Element change = element(document, DomainWire.DOMAIN, "chg");
        assertEquals(
                "reg-002",
                children(change, DomainWire.DOMAIN, "registrant").getFirst().getTextContent());
        assertEquals("true", element(document, SecDnsWire.NAMESPACE, "all").getTextContent());
        assertFalse(XmlRedactor.redact(xml).contains(AUTH));
    }

    @Test
    void rgpRestoreIsAnUpdateWithAnEmptyChange() throws Exception {
        var restore =
                commands.domainUpdate().name("example.kz").extension(RgpRestore.request()).build();

        Document document = document(restore, fullGreeting());

        assertEquals("request", element(document, RgpWire.NAMESPACE, "restore").getAttribute("op"));
        element(document, DomainWire.DOMAIN, "chg");
    }

    @Test
    void standardExtensionsMustBeAdvertised() {
        var restore =
                commands.domainUpdate().name("example.kz").extension(RgpRestore.request()).build();
        var signed =
                commands.domainCreate()
                        .name("example.kz")
                        .registrant("reg-001")
                        .authInfo(AUTH)
                        .extension(SecDnsCreate.ds(new DsData(1, 13, 2, "ab".repeat(32))))
                        .build();
        EppGreeting greeting = greeting(ContactExtensionWire.NAMESPACE);

        assertTrue(
                assertThrows(EppClientException.class, () -> xml(restore, greeting))
                        .getMessage()
                        .contains("rgp-1.0"));
        assertTrue(
                assertThrows(EppClientException.class, () -> xml(signed, greeting))
                        .getMessage()
                        .contains("secDNS-1.1"));
    }

    @Test
    void serverLocationMustBeAdvertisedAndUpdatesUseTheUpdateElement() throws Exception {
        var update =
                commands.domainUpdate()
                        .name("example.kz")
                        .extension(new ServerLocation("Dostyk 1", "Astana", "Astana"))
                        .build();

        assertThrows(
                EppClientException.class,
                () -> xml(update, greeting(ContactExtensionWire.NAMESPACE)));
        Document document = document(update, greeting("http://nic.kz/srvloc-1.0"));
        element(document, "http://nic.kz/srvloc-1.0", "update");
        assertEquals(List.of("Astana"), texts(document, "http://nic.kz/srvloc-1.0", "city"));
    }

    @Test
    void anExtensionMayAppearOnlyOnce() {
        var update =
                commands.domainUpdate()
                        .name("example.kz")
                        .extension(new RegistrationPurpose("One"))
                        .extension(new RegistrationPurpose("Two"))
                        .build();

        EppClientException failure =
                assertThrows(EppClientException.class, () -> xml(update, fullGreeting()));

        assertEquals(
                "Only one RegistrationPurpose is allowed in domain:update", failure.getMessage());
    }

    @Test
    void extensionsOnTheWrongCommandAreRefused() {
        var domainWithResidence =
                commands.domainUpdate()
                        .name("example.kz")
                        .extension(new ResidenceDetails("KZ", "IIN", IIN))
                        .build();
        var contactWithPurpose =
                commands.contactUpdate()
                        .id("reg-001")
                        .extension(new RegistrationPurpose("Blog"))
                        .build();
        var createWithSignature =
                commands.domainCreate()
                        .name("example.kz")
                        .registrant("reg-001")
                        .authInfo(AUTH)
                        .extension(signature(DigitalSignature.SignerRole.REGISTRAR))
                        .build();

        for (EppCommand<?> command :
                List.<EppCommand<?>>of(
                        domainWithResidence, contactWithPurpose, createWithSignature)) {
            EppClientException failure =
                    assertThrows(EppClientException.class, () -> xml(command, fullGreeting()));
            assertTrue(
                    failure.getMessage().startsWith("This registry extension cannot be used with"),
                    failure.getMessage());
        }
    }

    @Test
    void unknownExtensionTypesAreRefused() {
        record Foreign() implements CommandExtension {}
        var update = commands.domainUpdate().name("example.kz").extension(new Foreign()).build();

        EppClientException failure =
                assertThrows(EppClientException.class, () -> xml(update, fullGreeting()));

        assertTrue(failure.getMessage().contains("cannot encode Foreign"), failure.getMessage());
    }

    @Test
    void contactCreateCarriesResidenceDetailsThatTheRedactedFormHides() throws Exception {
        var create =
                commands.contactCreate()
                        .id("reg-001")
                        .name("Ivan Petrov")
                        .street("Abai 10")
                        .city("Almaty")
                        .postalCode("050000")
                        .country("kz")
                        .voice("+7.7012345678")
                        .email("ivan@example.kz")
                        .authInfo(AUTH)
                        .residenceDetails(new ResidenceDetails("kz", "iin", IIN))
                        .build();

        String xml = xml(create, fullGreeting());
        Document document = parse(xml);

        assertEquals("reg-001", element(document, ContactWire.CONTACT, "id").getTextContent());
        assertEquals(
                "int", element(document, ContactWire.CONTACT, "postalInfo").getAttribute("type"));
        assertEquals("KZ", element(document, ContactWire.CONTACT, "cc").getTextContent());
        element(document, ContactExtensionWire.NAMESPACE, "create");
        assertEquals(
                "KZ",
                element(document, ContactExtensionWire.NAMESPACE, "residenceDetails")
                        .getAttribute("country"));
        assertEquals(
                "IIN",
                element(document, ContactExtensionWire.NAMESPACE, "externalIdType")
                        .getTextContent());
        assertEquals(
                IIN,
                element(document, ContactExtensionWire.NAMESPACE, "externalIdValue")
                        .getTextContent());

        String redacted = XmlRedactor.redact(xml);
        assertFalse(redacted.contains(IIN), redacted);
        assertFalse(redacted.contains(AUTH), redacted);
        assertTrue(redacted.contains("IIN"), redacted);
    }

    @Test
    void contactUpdateUsesTheAdvertisedContactExtensionUri() throws Exception {
        var update =
                commands.contactUpdate()
                        .id("reg-001")
                        .email("new@example.kz")
                        .residenceDetails(new ResidenceDetails("RU", "INN", "7707083893"))
                        .build();
        String alias = "http://www.nic.kz/contact-ext-1.0";

        String xml = xml(update, greeting(alias));
        Document document = parse(xml);

        element(document, alias, "update");
        assertEquals("RU", element(document, alias, "residenceDetails").getAttribute("country"));
        assertTrue(elements(document, ContactExtensionWire.NAMESPACE, "*").isEmpty(), xml);
        assertEquals(
                "new@example.kz", element(document, ContactWire.CONTACT, "email").getTextContent());
        assertThrows(EppClientException.class, () -> xml(update, greeting(KZ_LAW_1)));
    }

    @Test
    void hostCreateAndUpdate() throws Exception {
        var create =
                commands.hostCreate()
                        .name("NS1.Example.KZ")
                        .address("192.0.2.1", "v4")
                        .address("2001:db8::1", "v6")
                        .build();
        var update =
                commands.hostUpdate()
                        .name("ns1.example.kz")
                        .addAddress("192.0.2.2", "v4")
                        .removeAddress("192.0.2.1", "v4")
                        .addStatus("clientDeleteProhibited")
                        .newName("ns2.example.kz")
                        .build();

        Document created = document(create, fullGreeting());
        Document updated = document(update, fullGreeting());

        assertEquals("ns1.example.kz", element(created, HostWire.HOST, "name").getTextContent());
        List<Element> addresses = elements(created, HostWire.HOST, "addr");
        assertEquals(
                List.of("v4", "v6"), addresses.stream().map(a -> a.getAttribute("ip")).toList());
        assertEquals(
                "192.0.2.2",
                children(element(updated, HostWire.HOST, "add"), HostWire.HOST, "addr")
                        .getFirst()
                        .getTextContent());
        assertEquals(
                "ns2.example.kz",
                children(element(updated, HostWire.HOST, "chg"), HostWire.HOST, "name")
                        .getFirst()
                        .getTextContent());
    }

    @Test
    void domainRenewTransferAndDelete() throws Exception {
        var renew =
                commands.domainRenew()
                        .name("example.kz")
                        .currentExpiration(LocalDate.of(2027, 1, 15))
                        .years(1)
                        .build();
        var transfer =
                commands.domainTransfer()
                        .action(TransferAction.REQUEST)
                        .name("example.kz")
                        .authInfo(AUTH)
                        .years(1)
                        .build();
        var delete = commands.domainDelete().name("example.kz").build();

        Document renewed = document(renew, fullGreeting());
        String transferXml = xml(transfer, fullGreeting());
        Document deleted = document(delete, fullGreeting());

        assertEquals(
                "2027-01-15", element(renewed, DomainWire.DOMAIN, "curExpDate").getTextContent());
        assertEquals("1", element(renewed, DomainWire.DOMAIN, "period").getTextContent());
        assertEquals("request", element(parse(transferXml), EPP, "transfer").getAttribute("op"));
        assertEquals(AUTH, element(parse(transferXml), DomainWire.DOMAIN, "pw").getTextContent());
        assertFalse(XmlRedactor.redact(transferXml).contains(AUTH));
        assertEquals("example.kz", element(deleted, DomainWire.DOMAIN, "name").getTextContent());
        element(deleted, DomainWire.DOMAIN, "delete");
    }

    @Test
    void pollRequestAndAcknowledgement() throws Exception {
        Element request =
                element(document(commands.poll().request().build(), fullGreeting()), EPP, "poll");
        Element ack =
                element(
                        document(commands.poll().acknowledge("4242").build(), fullGreeting()),
                        EPP,
                        "poll");

        assertEquals("req", request.getAttribute("op"));
        assertFalse(request.hasAttribute("msgID"));
        assertEquals("ack", ack.getAttribute("op"));
        assertEquals("4242", ack.getAttribute("msgID"));
    }

    @Test
    void accountInfoAsksOnlyForTheRequestedItemsEvenWithoutAdvertisement() throws Exception {
        var some =
                commands.accountInfo()
                        .item(AccountInfo.Item.LOCKED_DOMAINS)
                        .item(AccountInfo.Item.BALANCE)
                        .build();
        EppGreeting greeting = greeting(ContactExtensionWire.NAMESPACE);

        Document document = document(some, greeting);
        Element info = element(document, AccountWire.REQUEST_NAMESPACE, "info");

        assertEquals(EPP, info.getParentNode().getNamespaceURI());
        assertEquals("account", info.getPrefix());
        assertEquals(1, elements(document, AccountWire.REQUEST_NAMESPACE, "balance").size());
        assertEquals(1, elements(document, AccountWire.REQUEST_NAMESPACE, "lockedDomains").size());
        assertTrue(elements(document, AccountWire.REQUEST_NAMESPACE, "creditLimit").isEmpty());
        assertTrue(elements(document, AccountWire.NAMESPACE, "info").isEmpty());

        Document all = document(commands.accountInfo().all().build(), fullGreeting());
        assertEquals(
                4,
                element(all, AccountWire.REQUEST_NAMESPACE, "info")
                        .getElementsByTagName("*")
                        .getLength());
        Document defaults = document(commands.accountInfo().build(), fullGreeting());
        assertFalse(element(defaults, AccountWire.REQUEST_NAMESPACE, "info").hasChildNodes());
    }

    @Test
    void accountInfoCopiesItsItems() {
        var items = new java.util.HashSet<>(List.of(AccountInfo.Item.BALANCE));
        AccountInfo info = new AccountInfo(new Profile(), items);
        items.add(AccountInfo.Item.CREDIT_LIMIT);

        assertEquals(java.util.Set.of(AccountInfo.Item.BALANCE), info.items());
        assertTrue(new AccountInfo(new Profile(), null).items().isEmpty());
        assertEquals("account:info", info.operation());
        assertThrows(NullPointerException.class, () -> new AccountInfo(null, null));
        assertThrows(NullPointerException.class, () -> commands.accountInfo().item(null));
    }

    @Test
    void commandsOfAnotherProfileAreRefused() {
        kz.kaznic.eppclient.profile.Profile other =
                (kz.kaznic.eppclient.profile.Profile)
                        Proxy.newProxyInstance(
                                kz.kaznic.eppclient.profile.Profile.class.getClassLoader(),
                                new Class<?>[] {kz.kaznic.eppclient.profile.Profile.class},
                                (proxy, method, args) ->
                                        switch (method.getName()) {
                                            case "version" -> "1";
                                            default ->
                                                    method.isDefault()
                                                            ? InvocationHandler.invokeDefault(
                                                                    proxy, method, args)
                                                            : null;
                                        });
        var foreign = new DomainDelete(other, "example.kz");

        assertThrows(EppClientException.class, () -> xml(foreign, fullGreeting()));
    }
}
