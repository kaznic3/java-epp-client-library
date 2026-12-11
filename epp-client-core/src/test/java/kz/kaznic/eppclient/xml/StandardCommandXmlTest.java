package kz.kaznic.eppclient.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import kz.kaznic.eppclient.EppClientException;
import kz.kaznic.eppclient.command.CommandExtension;
import kz.kaznic.eppclient.command.ContactCreate;
import kz.kaznic.eppclient.command.ContactRules;
import kz.kaznic.eppclient.command.ContactUpdate;
import kz.kaznic.eppclient.command.Disclose;
import kz.kaznic.eppclient.command.DomainHostAttribute;
import kz.kaznic.eppclient.command.DomainInfo;
import kz.kaznic.eppclient.command.DomainTransfer;
import kz.kaznic.eppclient.command.DsData;
import kz.kaznic.eppclient.command.EppCommand;
import kz.kaznic.eppclient.command.EppCommandFactory;
import kz.kaznic.eppclient.command.HostAddress;
import kz.kaznic.eppclient.command.KeyData;
import kz.kaznic.eppclient.command.PostalInfo;
import kz.kaznic.eppclient.command.RgpRestore;
import kz.kaznic.eppclient.command.SecDnsCreate;
import kz.kaznic.eppclient.command.SecDnsUpdate;
import kz.kaznic.eppclient.command.TransferAction;
import kz.kaznic.eppclient.profile.EppGreeting;
import kz.kaznic.eppclient.testing.TestProfile;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Typed commands marshalled by the common codec into RFC 5730-5733, 5910 and 3915 XML. */
class StandardCommandXmlTest {
    private static final EppCodec CODEC = TestProfile.DEFAULT.codec();
    private static final EppCommandFactory COMMANDS = TestProfile.DEFAULT.commands();
    private static final EppGreeting GREETING = TestProfile.greeting();
    private static final String DOMAIN = DomainWire.DOMAIN;
    private static final String CONTACT = ContactWire.CONTACT;
    private static final String HOST = HostWire.HOST;
    private static final String SEC_DNS = StandardExtensions.SEC_DNS;
    private static final String RGP = StandardExtensions.RGP;
    private static final DsData DS =
            new DsData(
                    12345,
                    13,
                    2,
                    "E2D3C916F6DEEAC73294E8268FB5885044A833FC5459588F4A9184CFC41A5766");

    private static Document marshal(EppCommand<?> command) throws EppClientException {
        return marshal(command, GREETING);
    }

    /** Marshals, re-parses with the hardened parser and checks the common envelope. */
    private static Document marshal(EppCommand<?> command, EppGreeting greeting)
            throws EppClientException {
        String xml = CODEC.marshal(command, greeting);
        Document document = SecureXml.parse(xml);
        Element root = document.getDocumentElement();
        assertEquals(EppWire.EPP, root.getNamespaceURI());
        assertEquals("epp", root.getLocalName());
        List<Element> commands = children(root);
        assertEquals(1, commands.size(), xml);
        assertEquals("command", commands.getFirst().getLocalName());
        List<Element> parts = children(commands.getFirst());
        Element clTRID = parts.getLast();
        assertEquals("clTRID", clTRID.getLocalName(), xml);
        assertEquals(EppWire.EPP, clTRID.getNamespaceURI());
        assertTrue(clTRID.getTextContent().startsWith("epp-"), clTRID.getTextContent());
        return document;
    }

    private static List<Element> children(Element parent) {
        List<Element> result = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling())
            if (node instanceof Element element) result.add(element);
        return result;
    }

    private static List<String> childNames(Element parent) {
        return children(parent).stream().map(Element::getLocalName).toList();
    }

    private static Element one(Document document, String namespace, String name) {
        var nodes = document.getElementsByTagNameNS(namespace, name);
        assertEquals(1, nodes.getLength(), "number of " + name + " elements");
        return (Element) nodes.item(0);
    }

    private static List<String> texts(Document document, String namespace, String name) {
        var nodes = document.getElementsByTagNameNS(namespace, name);
        List<String> values = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) values.add(nodes.item(i).getTextContent());
        return values;
    }

    /** The EPP verb element (check, info, ...) directly inside command. */
    private static Element verb(Document document) {
        Element command = one(document, EppWire.EPP, "command");
        return children(command).getFirst();
    }

    @Test
    void everyCommandGetsAFreshClientTransactionId() throws EppClientException {
        var check = COMMANDS.domainCheck().name("example.kz").build();

        String first = one(marshal(check), EppWire.EPP, "clTRID").getTextContent();
        String second = one(marshal(check), EppWire.EPP, "clTRID").getTextContent();

        assertNotEquals(first, second);
    }

    @Test
    void domainCheckListsEveryName() throws EppClientException {
        Document document = marshal(COMMANDS.domainCheck().name("a.kz").name("Пример.рф").build());

        assertEquals("check", verb(document).getLocalName());
        assertEquals(DOMAIN, one(document, DOMAIN, "check").getNamespaceURI());
        assertEquals(List.of("a.kz", "xn--e1afmkfd.xn--p1ai"), texts(document, DOMAIN, "name"));
    }

    @Test
    void domainInfoCarriesHostsFilterAndOptionalAuthInfo() throws EppClientException {
        Document plain = marshal(COMMANDS.domainInfo().name("example.kz").build());
        Document withAuth =
                marshal(
                        COMMANDS.domainInfo()
                                .name("example.kz")
                                .hosts(DomainInfo.Hosts.NONE)
                                .authInfo("info-pw")
                                .build());

        assertEquals("all", one(plain, DOMAIN, "name").getAttribute("hosts"));
        assertEquals(0, plain.getElementsByTagNameNS(DOMAIN, "authInfo").getLength());
        assertEquals("none", one(withAuth, DOMAIN, "name").getAttribute("hosts"));
        assertEquals("info-pw", one(withAuth, DOMAIN, "pw").getTextContent());
    }

    @Test
    void domainCreateFollowsTheSchemaOrder() throws EppClientException {
        Document document =
                marshal(
                        COMMANDS.domainCreate()
                                .name("example.kz")
                                .years(2)
                                .nameserver("ns1.example.kz")
                                .nameserver("ns2.example.kz")
                                .registrant("reg-001")
                                .contact("admin", "adm-001")
                                .contact("tech", "tech-001")
                                .authInfo("create-pw")
                                .build());

        Element create = one(document, DOMAIN, "create");
        assertEquals(
                List.of("name", "period", "ns", "registrant", "contact", "contact", "authInfo"),
                childNames(create));
        Element period = one(document, DOMAIN, "period");
        assertEquals("2", period.getTextContent());
        assertEquals("y", period.getAttribute("unit"));
        assertEquals(
                List.of("ns1.example.kz", "ns2.example.kz"), texts(document, DOMAIN, "hostObj"));
        Element admin = (Element) document.getElementsByTagNameNS(DOMAIN, "contact").item(0);
        assertEquals("admin", admin.getAttribute("type"));
        assertEquals("adm-001", admin.getTextContent());
        assertEquals("create-pw", one(document, DOMAIN, "pw").getTextContent());
        assertEquals(0, document.getElementsByTagNameNS(EppWire.EPP, "extension").getLength());
    }

    @Test
    void minimalDomainCreateOmitsOptionalElements() throws EppClientException {
        Document document =
                marshal(COMMANDS.domainCreate().name("example.kz").authInfo("pw-1").build());

        assertEquals(List.of("name", "authInfo"), childNames(one(document, DOMAIN, "create")));
    }

    @Test
    void domainCreateWithHostAttributesAndMonths() throws EppClientException {
        Document document =
                marshal(
                        COMMANDS.domainCreate()
                                .name("example.kz")
                                .months(6)
                                .hostAttribute(
                                        new DomainHostAttribute(
                                                "ns1.example.kz",
                                                List.of(
                                                        new HostAddress("192.0.2.1", "v4"),
                                                        new HostAddress("2001:db8::1", "v6"))))
                                .authInfo("pw-1")
                                .build());

        assertEquals("m", one(document, DOMAIN, "period").getAttribute("unit"));
        assertEquals("ns1.example.kz", one(document, DOMAIN, "hostName").getTextContent());
        var addresses = document.getElementsByTagNameNS(DOMAIN, "hostAddr");
        assertEquals(2, addresses.getLength());
        assertEquals("v6", ((Element) addresses.item(1)).getAttribute("ip"));
        assertEquals(0, document.getElementsByTagNameNS(DOMAIN, "hostObj").getLength());
    }

    @Test
    void domainCreateWithSecDnsAddsTheExtension() throws EppClientException {
        Document document =
                marshal(
                        COMMANDS.domainCreate()
                                .name("example.kz")
                                .authInfo("pw-1")
                                .extension(SecDnsCreate.ds(DS))
                                .build());

        Element extension = one(document, EppWire.EPP, "extension");
        Element create = children(extension).getFirst();
        assertEquals(SEC_DNS, create.getNamespaceURI());
        assertEquals("create", create.getLocalName());
        assertEquals(
                List.of("keyTag", "alg", "digestType", "digest"),
                childNames(one(document, SEC_DNS, "dsData")));
        assertEquals("12345", one(document, SEC_DNS, "keyTag").getTextContent());
        assertEquals("13", one(document, SEC_DNS, "alg").getTextContent());
        assertEquals(DS.digest(), one(document, SEC_DNS, "digest").getTextContent());
        // The extension follows the verb and precedes clTRID.
        assertEquals(
                List.of("create", "extension", "clTRID"),
                childNames(one(document, EppWire.EPP, "command")));
    }

    @Test
    void secDnsKeyDataInterfaceIsMarshalled() throws EppClientException {
        KeyData key = new KeyData(257, 3, 13, "AwEAAQ==");
        Document document =
                marshal(
                        COMMANDS.domainCreate()
                                .name("example.kz")
                                .authInfo("pw-1")
                                .extension(new SecDnsCreate(3600, List.of(), List.of(key)))
                                .build());

        assertEquals("3600", one(document, SEC_DNS, "maxSigLife").getTextContent());
        assertEquals(
                List.of("flags", "protocol", "alg", "pubKey"),
                childNames(one(document, SEC_DNS, "keyData")));
        assertEquals("257", one(document, SEC_DNS, "flags").getTextContent());
    }

    @Test
    void extensionsRequireTheServerToAdvertiseThem() {
        EppGreeting plain =
                new EppGreeting("s", Set.of("1.0"), Set.of("en"), Set.of(DOMAIN), Set.of());
        var create =
                COMMANDS.domainCreate()
                        .name("example.kz")
                        .authInfo("pw-1")
                        .extension(SecDnsCreate.ds(DS))
                        .build();
        var restore =
                COMMANDS.domainUpdate().name("example.kz").extension(RgpRestore.request()).build();

        EppClientException secDns =
                assertThrows(EppClientException.class, () -> CODEC.marshal(create, plain));
        assertTrue(secDns.getMessage().contains("secDNS-1.1"), secDns.getMessage());
        EppClientException rgp =
                assertThrows(EppClientException.class, () -> CODEC.marshal(restore, plain));
        assertTrue(rgp.getMessage().contains("rgp-1.0"), rgp.getMessage());
    }

    @Test
    void misplacedOrUnknownExtensionsAreRefused() {
        var misplaced =
                COMMANDS.domainUpdate().name("example.kz").extension(SecDnsCreate.ds(DS)).build();
        CommandExtension custom = new CommandExtension() {};
        var unknown = COMMANDS.domainUpdate().name("example.kz").extension(custom).build();

        EppClientException first =
                assertThrows(EppClientException.class, () -> CODEC.marshal(misplaced, GREETING));
        assertEquals("SecDnsCreate cannot be used with domain:update", first.getMessage());
        EppClientException second =
                assertThrows(EppClientException.class, () -> CODEC.marshal(unknown, GREETING));
        assertTrue(second.getMessage().startsWith("Profile 1 cannot encode"), second.getMessage());
    }

    @Test
    void domainUpdateHasAddRemAndChgSections() throws EppClientException {
        Document document =
                marshal(
                        COMMANDS.domainUpdate()
                                .name("example.kz")
                                .addNameserver("ns3.example.kz")
                                .addContact("tech", "tech-002")
                                .addStatus("clientHold")
                                .removeNameserver("ns1.example.kz")
                                .removeStatus("clientUpdateProhibited")
                                .registrant("reg-002")
                                .authInfo("new-auth")
                                .build());

        Element update = one(document, DOMAIN, "update");
        assertEquals(List.of("name", "add", "rem", "chg"), childNames(update));
        Element add = one(document, DOMAIN, "add");
        assertEquals(List.of("ns", "contact", "status"), childNames(add));
        assertEquals(
                List.of("clientHold", "clientUpdateProhibited"),
                List.of(
                        ((Element) document.getElementsByTagNameNS(DOMAIN, "status").item(0))
                                .getAttribute("s"),
                        ((Element) document.getElementsByTagNameNS(DOMAIN, "status").item(1))
                                .getAttribute("s")));
        Element change = one(document, DOMAIN, "chg");
        assertEquals(List.of("registrant", "authInfo"), childNames(change));
        assertEquals("new-auth", one(document, DOMAIN, "pw").getTextContent());
    }

    @Test
    void rgpRestoreRequestSendsAnEmptyChangeAndTheExtension() throws EppClientException {
        Document document =
                marshal(
                        COMMANDS.domainUpdate()
                                .name("example.kz")
                                .extension(RgpRestore.request())
                                .build());

        Element change = one(document, DOMAIN, "chg");
        assertTrue(childNames(change).isEmpty());
        assertEquals(RGP, one(document, RGP, "update").getNamespaceURI());
        assertEquals("request", one(document, RGP, "restore").getAttribute("op"));
        assertEquals(0, document.getElementsByTagNameNS(RGP, "report").getLength());
    }

    @Test
    void rgpRestoreReportCarriesTheReport() throws EppClientException {
        RgpRestore.Report report =
                new RgpRestore.Report(
                        "pre-data",
                        "post-data",
                        Instant.parse("2026-01-01T00:00:00Z"),
                        Instant.parse("2026-01-05T00:00:00Z"),
                        "Registrant error",
                        List.of("statement one", "statement two"),
                        "");
        Document document =
                marshal(
                        COMMANDS.domainUpdate()
                                .name("example.kz")
                                .extension(RgpRestore.report(report))
                                .build());

        assertEquals("report", one(document, RGP, "restore").getAttribute("op"));
        assertEquals("pre-data", one(document, RGP, "preData").getTextContent());
        assertEquals("2026-01-01T00:00:00Z", one(document, RGP, "delTime").getTextContent());
        assertEquals(List.of("statement one", "statement two"), texts(document, RGP, "statement"));
        assertEquals(0, document.getElementsByTagNameNS(RGP, "other").getLength());
    }

    @Test
    void secDnsUpdateRemovesAllAndAddsUrgently() throws EppClientException {
        SecDnsUpdate change =
                new SecDnsUpdate(true, true, List.of(), List.of(), List.of(DS), List.of(), null);
        Document document =
                marshal(COMMANDS.domainUpdate().name("example.kz").extension(change).build());

        Element update = one(document, SEC_DNS, "update");
        assertEquals("true", update.getAttribute("urgent"));
        assertEquals(List.of("rem", "add"), childNames(update));
        assertEquals("true", one(document, SEC_DNS, "all").getTextContent());
        assertEquals(1, document.getElementsByTagNameNS(SEC_DNS, "dsData").getLength());
    }

    @Test
    void domainRenewTransferAndDelete() throws EppClientException {
        Document renew =
                marshal(
                        COMMANDS.domainRenew()
                                .name("example.kz")
                                .currentExpiration(LocalDate.of(2027, 1, 2))
                                .years(1)
                                .build());
        Document transfer =
                marshal(
                        COMMANDS.domainTransfer()
                                .action(TransferAction.REQUEST)
                                .name("example.kz")
                                .authInfo("transfer-pw")
                                .authInfoRoid("C1-KZ")
                                .build());
        Document query =
                marshal(
                        new DomainTransfer(
                                TestProfile.DEFAULT,
                                TransferAction.QUERY,
                                "example.kz",
                                null,
                                null));
        Document delete = marshal(COMMANDS.domainDelete().name("example.kz").build());

        assertEquals("2027-01-02", one(renew, DOMAIN, "curExpDate").getTextContent());
        assertEquals(
                List.of("name", "curExpDate", "period"), childNames(one(renew, DOMAIN, "renew")));
        assertEquals("request", verb(transfer).getAttribute("op"));
        assertEquals("C1-KZ", one(transfer, DOMAIN, "pw").getAttribute("roid"));
        assertEquals("query", verb(query).getAttribute("op"));
        assertEquals(0, query.getElementsByTagNameNS(DOMAIN, "authInfo").getLength());
        assertEquals("delete", verb(delete).getLocalName());
        assertEquals("example.kz", one(delete, DOMAIN, "name").getTextContent());
    }

    @Test
    void contactCreateWritesPostalInfoAndDisclose() throws EppClientException {
        ContactCreate create =
                new ContactCreate.Builder(TestProfile.DEFAULT, ContactRules.standard())
                        .id("contact-01")
                        .name("John Doe")
                        .organization("ACME")
                        .street("1 Main St")
                        .city("Almaty")
                        .postalCode("050000")
                        .country("KZ")
                        .localPostalInfo(
                                new PostalInfo(
                                        "loc",
                                        "Джон",
                                        null,
                                        List.of("ул. 1"),
                                        "Алматы",
                                        null,
                                        null,
                                        "KZ"))
                        .voice("+7.7272000000")
                        .email("john@example.kz")
                        .authInfo("contact-pw")
                        .disclose(
                                new Disclose(
                                        false,
                                        EnumSet.of(Disclose.Field.VOICE, Disclose.Field.NAME_LOC)))
                        .build();

        Document document = marshal(create);

        Element contact = one(document, CONTACT, "create");
        assertEquals(
                List.of("id", "postalInfo", "postalInfo", "voice", "email", "authInfo", "disclose"),
                childNames(contact));
        var postal = document.getElementsByTagNameNS(CONTACT, "postalInfo");
        assertEquals("int", ((Element) postal.item(0)).getAttribute("type"));
        assertEquals("loc", ((Element) postal.item(1)).getAttribute("type"));
        // The third contact:name is the empty disclose element.
        assertEquals(List.of("John Doe", "Джон", ""), texts(document, CONTACT, "name"));
        assertEquals(List.of("name", "org", "addr"), childNames((Element) postal.item(0)));
        assertEquals("+7.7272000000", children(contact).get(3).getTextContent());
        assertEquals(0, document.getElementsByTagNameNS(CONTACT, "fax").getLength());
        assertEquals("contact-pw", one(document, CONTACT, "pw").getTextContent());
        Element disclose = one(document, CONTACT, "disclose");
        assertEquals("0", disclose.getAttribute("flag"));
        assertEquals(List.of("name", "voice"), childNames(disclose));
        assertEquals("loc", children(disclose).getFirst().getAttribute("type"));
    }

    @Test
    void contactUpdateChangesFieldsAndCanClearAuthInfo() throws EppClientException {
        ContactUpdate update =
                COMMANDS.contactUpdate()
                        .id("contact-01")
                        .addStatus("clientDeleteProhibited")
                        .email("new@example.kz")
                        .authInfo("")
                        .build();

        Document document = marshal(update);

        assertEquals(List.of("id", "add", "chg"), childNames(one(document, CONTACT, "update")));
        assertEquals("clientDeleteProhibited", one(document, CONTACT, "status").getAttribute("s"));
        assertEquals("new@example.kz", one(document, CONTACT, "email").getTextContent());
        Element auth = one(document, CONTACT, "authInfo");
        assertEquals(List.of("null"), childNames(auth));
    }

    @Test
    void contactCheckInfoDeleteAndTransfer() throws EppClientException {
        Document check = marshal(COMMANDS.contactCheck().id("c-1001").id("c-1002").build());
        Document info = marshal(COMMANDS.contactInfo().id("c-1001").authInfo("info-pw").build());
        Document delete = marshal(COMMANDS.contactDelete().id("c-1001").build());
        Document transfer =
                marshal(
                        COMMANDS.contactTransfer()
                                .action(TransferAction.APPROVE)
                                .id("c-1001")
                                .build());

        assertEquals(List.of("c-1001", "c-1002"), texts(check, CONTACT, "id"));
        assertEquals("info-pw", one(info, CONTACT, "pw").getTextContent());
        assertEquals("delete", verb(delete).getLocalName());
        assertEquals("approve", verb(transfer).getAttribute("op"));
        assertEquals(0, transfer.getElementsByTagNameNS(CONTACT, "authInfo").getLength());
    }

    @Test
    void hostCreateAndUpdate() throws EppClientException {
        Document create =
                marshal(
                        COMMANDS.hostCreate()
                                .name("ns1.example.kz")
                                .address("192.0.2.1", "v4")
                                .address("2001:db8::1", "v6")
                                .build());
        Document update =
                marshal(
                        COMMANDS.hostUpdate()
                                .name("ns1.example.kz")
                                .addAddress("192.0.2.2", "v4")
                                .removeStatus("clientDeleteProhibited")
                                .newName("ns2.example.kz")
                                .build());

        var addresses = create.getElementsByTagNameNS(HOST, "addr");
        assertEquals(2, addresses.getLength());
        assertEquals("v4", ((Element) addresses.item(0)).getAttribute("ip"));
        assertEquals("2001:db8::1", addresses.item(1).getTextContent());
        assertEquals(List.of("name", "add", "rem", "chg"), childNames(one(update, HOST, "update")));
        assertEquals(List.of("ns1.example.kz", "ns2.example.kz"), texts(update, HOST, "name"));
    }

    @Test
    void hostCheckInfoAndDelete() throws EppClientException {
        assertEquals(
                List.of("ns1.example.kz", "ns2.example.kz"),
                texts(
                        marshal(
                                COMMANDS.hostCheck()
                                        .name("ns1.example.kz")
                                        .name("NS2.example.kz")
                                        .build()),
                        HOST,
                        "name"));
        assertEquals(
                "info",
                verb(marshal(COMMANDS.hostInfo().name("ns1.example.kz").build())).getLocalName());
        assertEquals(
                "delete",
                verb(marshal(COMMANDS.hostDelete().name("ns1.example.kz").build())).getLocalName());
    }

    @Test
    void pollRequestAndAcknowledgement() throws EppClientException {
        Element request = verb(marshal(COMMANDS.poll().request().build()));
        Element ack = verb(marshal(COMMANDS.poll().acknowledge("12345").build()));

        assertEquals("poll", request.getLocalName());
        assertEquals("req", request.getAttribute("op"));
        assertFalse(request.hasAttribute("msgID"));
        assertEquals("ack", ack.getAttribute("op"));
        assertEquals("12345", ack.getAttribute("msgID"));
    }

    @Test
    void commandOfAnotherProfileIsNotMarshalled() {
        var foreign =
                new kz.kaznic.eppclient.command.DomainDelete(TestProfile.of("v2"), "example.kz");

        assertThrows(EppClientException.class, () -> CODEC.marshal(foreign, GREETING));
    }

    @Test
    void sessionMessagesAreWellFormed() {
        Document hello = SecureXml.parse(SessionXml.hello());
        Document commandHello = SecureXml.parse(SessionXml.commandHello());
        Document logout = SecureXml.parse(SessionXml.logout());
        Document login =
                SecureXml.parse(
                        SessionXml.login(
                                "registrar", "pw-1", List.of(DOMAIN, CONTACT), List.of(SEC_DNS)));

        assertEquals(List.of("hello"), childNames(hello.getDocumentElement()));
        assertEquals(1, commandHello.getElementsByTagNameNS(EppWire.EPP, "hello").getLength());
        assertTrue(one(logout, EppWire.EPP, "clTRID").getTextContent().startsWith("logout-"));
        assertEquals(1, logout.getElementsByTagNameNS(EppWire.EPP, "logout").getLength());
        assertTrue(one(login, EppWire.EPP, "clTRID").getTextContent().startsWith("login-"));
        assertEquals(
                List.of("clID", "pw", "options", "svcs"),
                childNames(one(login, EppWire.EPP, "login")));
        assertEquals("1.0", one(login, EppWire.EPP, "version").getTextContent());
        assertEquals("en", one(login, EppWire.EPP, "lang").getTextContent());
        assertEquals(List.of(DOMAIN, CONTACT), texts(login, EppWire.EPP, "objURI"));
        assertEquals(List.of(SEC_DNS), texts(login, EppWire.EPP, "extURI"));
    }

    @Test
    void loginWithPasswordChangeAddsNewPwOnlyWhenGiven() {
        Document change =
                SecureXml.parse(
                        SessionXml.login("r", "old", "new-pass", List.of(DOMAIN), List.of(), "kk"));
        Document keep =
                SecureXml.parse(SessionXml.login("r", "old", "", List.of(DOMAIN), List.of(), "en"));

        assertEquals("new-pass", one(change, EppWire.EPP, "newPW").getTextContent());
        assertEquals("kk", one(change, EppWire.EPP, "lang").getTextContent());
        assertEquals(0, change.getElementsByTagNameNS(EppWire.EPP, "svcExtension").getLength());
        assertEquals(0, keep.getElementsByTagNameNS(EppWire.EPP, "newPW").getLength());
    }
}
