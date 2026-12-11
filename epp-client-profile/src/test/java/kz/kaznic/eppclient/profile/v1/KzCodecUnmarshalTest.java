package kz.kaznic.eppclient.profile.v1;

import static kz.kaznic.eppclient.profile.v1.KzFixtures.fullGreeting;
import static kz.kaznic.eppclient.profile.v1.KzFixtures.response;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import kz.kaznic.eppclient.EppClientException;
import kz.kaznic.eppclient.EppMessageQueue;
import kz.kaznic.eppclient.EppReply;
import kz.kaznic.eppclient.command.ResidenceDetails;
import kz.kaznic.eppclient.response.CheckResult;
import kz.kaznic.eppclient.response.ContactInfoResult;
import kz.kaznic.eppclient.response.CreatedResult;
import kz.kaznic.eppclient.response.DomainInfoResult;
import kz.kaznic.eppclient.response.PendingActionResult;
import kz.kaznic.eppclient.response.PollResult;
import kz.kaznic.eppclient.xml.EppCodec;
import org.junit.jupiter.api.Test;

/** Typical registry replies decoded by the .KZ codec. */
class KzCodecUnmarshalTest {
    private static final EppCodec CODEC = new Profile().codec();
    private static final String DOMAIN = "xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\"";
    private static final String OK = "<result code=\"1000\"><msg>Command completed</msg></result>";
    private static final String DIGEST = "AB".repeat(32);

    private final CommandFactory commands = new Profile().commands();

    private static String domainInfo(String extension) {
        return response(
                OK
                        + "<resData><domain:infData "
                        + DOMAIN
                        + "><domain:name>EXAMPLE.KZ</domain:name><domain:roid>D1-KZ</domain:roid>"
                        + "<domain:status s=\"ok\"/><domain:registrant>reg-001</domain:registrant>"
                        + "<domain:contact type=\"admin\">adm-001</domain:contact>"
                        + "<domain:ns><domain:hostObj>ns1.example.kz</domain:hostObj>"
                        + "<domain:hostObj>ns2.example.kz</domain:hostObj></domain:ns>"
                        + "<domain:clID>registrar</domain:clID>"
                        + "<domain:crDate>2020-01-02T03:04:05.6Z</domain:crDate>"
                        + "<domain:exDate>2027-01-02T03:04:05.0Z</domain:exDate>"
                        + "</domain:infData></resData>"
                        + extension);
    }

    private static String pollMessage(String payload) {
        return response(
                "<result code=\"1301\"><msg>Command completed; ack to dequeue</msg></result>"
                        + "<msgQ count=\"3\" id=\"101\"><qDate>2026-11-01T10:00:00Z</qDate>"
                        + "<msg>Registry notice</msg></msgQ>"
                        + "<resData>"
                        + payload
                        + "</resData>");
    }

    private EppReply<DomainInfoResult> decodeDomainInfo(String xml) throws EppClientException {
        return CODEC.unmarshal(
                xml, commands.domainInfo().name("example.kz").build(), fullGreeting());
    }

    private PollResult poll(String xml) throws EppClientException {
        return CODEC.unmarshal(xml, commands.poll().request().build(), fullGreeting()).data();
    }

    @Test
    void domainInfoExposesRegistryExtensions() throws Exception {
        String xml =
                domainInfo(
                        "<extension>"
                                + "<kz-law-ext:infData xmlns:kz-law-ext=\"urn:kaznic:params:xml:ns:kz-law-ext-2.0\">"
                                + "<kz-law-ext:registration-purpose> Online shop </kz-law-ext:registration-purpose>"
                                + "<kz-law-ext:digitalSignatures>"
                                + "<kz-law-ext:digitalSignature actionType=\"REGISTRANT-IDENTITY-VERIFICATION\">"
                                + "<kz-law-ext:signatureHash docSpecAlg=\"DOC-SPEC-REGISTRANT-IDENTITY-CONFIRMATION-V1\""
                                + " signerRole=\"CURRENT_REGISTRANT\"> 0a1b2c3d </kz-law-ext:signatureHash>"
                                + "</kz-law-ext:digitalSignature></kz-law-ext:digitalSignatures>"
                                + "</kz-law-ext:infData>"
                                + "<srvloc:infData xmlns:srvloc=\"urn:kaznic:params:xml:ns:srvloc-1.0\">"
                                + "<srvloc:street>Abai 10</srvloc:street><srvloc:city>Almaty</srvloc:city>"
                                + "<srvloc:sp>Almaty</srvloc:sp></srvloc:infData>"
                                + "<secDNS:infData xmlns:secDNS=\"urn:ietf:params:xml:ns:secDNS-1.1\">"
                                + "<secDNS:dsData><secDNS:keyTag>12345</secDNS:keyTag><secDNS:alg>13</secDNS:alg>"
                                + "<secDNS:digestType>2</secDNS:digestType><secDNS:digest>"
                                + DIGEST
                                + "</secDNS:digest></secDNS:dsData></secDNS:infData>"
                                + "<rgp:infData xmlns:rgp=\"urn:ietf:params:xml:ns:rgp-1.0\">"
                                + "<rgp:rgpStatus s=\"addPeriod\"/></rgp:infData>"
                                + "</extension>");

        EppReply<DomainInfoResult> reply = decodeDomainInfo(xml);
        DomainInfoResult info = reply.data();

        assertEquals(1000, reply.result().code());
        assertEquals("EXAMPLE.KZ", info.name());
        assertEquals("reg-001", info.registrant());
        assertEquals(List.of(new DomainInfoResult.Contact("admin", "adm-001")), info.contacts());
        assertEquals(List.of("ns1.example.kz", "ns2.example.kz"), info.nameservers());
        assertEquals("2020-01-02T03:04:05.6Z", info.createdAtText());
        assertEquals(Instant.parse("2020-01-02T03:04:05.600Z"), info.createdAt());
        assertEquals("Online shop", info.legalInfo().registrationPurpose());
        assertEquals(
                List.of(
                        new DomainInfoResult.SignatureHash(
                                "REGISTRANT-IDENTITY-VERIFICATION",
                                "DOC-SPEC-REGISTRANT-IDENTITY-CONFIRMATION-V1",
                                "CURRENT_REGISTRANT",
                                "0a1b2c3d")),
                info.legalInfo().signatures());
        assertEquals(
                new ServerLocation("Abai 10", "Almaty", "Almaty"),
                info.extension(ServerLocation.class).orElseThrow());
        assertEquals(12345, info.secDns().dsData().getFirst().keyTag());
        assertEquals(DIGEST, info.secDns().dsData().getFirst().digest());
        assertEquals(List.of("addPeriod"), info.rgpStatuses());
        assertFalse(reply.redactedXml().contains("0a1b2c3d"), reply.redactedXml());
    }

    @Test
    void kzLawOnePointZeroInfoDataIsReadToo() throws Exception {
        String xml =
                domainInfo(
                        "<extension><law:infData xmlns:law=\"http://www.nic.kz/kz-law-ext-1.0\">"
                                + "<law:registration-purpose>Blog</law:registration-purpose>"
                                + "</law:infData></extension>");

        DomainInfoResult info = decodeDomainInfo(xml).data();

        assertEquals("Blog", info.legalInfo().registrationPurpose());
        assertTrue(info.legalInfo().signatures().isEmpty());
    }

    @Test
    void domainInfoWithoutExtensionsHasNoLegalInfo() throws Exception {
        DomainInfoResult info = decodeDomainInfo(domainInfo("")).data();

        assertNull(info.legalInfo());
        assertNull(info.secDns());
        assertTrue(info.extensions().isEmpty());
    }

    @Test
    void incompleteServerLocationIsSkipped() throws Exception {
        String xml =
                domainInfo(
                        "<extension><srvloc:infData xmlns:srvloc=\"urn:kaznic:params:xml:ns:srvloc-1.0\">"
                                + "<srvloc:street>Abai 10</srvloc:street><srvloc:sp>Almaty</srvloc:sp>"
                                + "</srvloc:infData></extension>");

        EppReply<DomainInfoResult> reply = decodeDomainInfo(xml);

        assertTrue(reply.data().extension(ServerLocation.class).isEmpty());
        assertTrue(reply.redactedXml().contains("Abai 10"));
    }

    @Test
    void domainInfoForAnotherNameIsRejected() {
        EppClientException failure =
                assertThrows(
                        EppClientException.class,
                        () ->
                                CODEC.unmarshal(
                                        domainInfo(""),
                                        commands.domainInfo().name("other.kz").build(),
                                        fullGreeting()));

        assertTrue(failure.getMessage().contains("does not match"), failure.getMessage());
    }

    @Test
    void contactInfoReadsResidenceDetailsFromAnAliasNamespace() throws Exception {
        String xml =
                response(
                        OK
                                + "<resData><contact:infData xmlns:contact=\"urn:ietf:params:xml:ns:contact-1.0\">"
                                + "<contact:id>REG-001</contact:id><contact:roid>C1-KZ</contact:roid>"
                                + "<contact:status s=\"linked\"/>"
                                + "<contact:postalInfo type=\"loc\"><contact:name>Иван</contact:name>"
                                + "<contact:addr><contact:city>Алматы</contact:city><contact:cc>KZ</contact:cc>"
                                + "</contact:addr></contact:postalInfo>"
                                + "<contact:postalInfo type=\"int\"><contact:name>Ivan Petrov</contact:name>"
                                + "<contact:addr><contact:street>Abai 10</contact:street>"
                                + "<contact:city>Almaty</contact:city><contact:pc>050000</contact:pc>"
                                + "<contact:cc>KZ</contact:cc></contact:addr></contact:postalInfo>"
                                + "<contact:voice>+7.7012345678</contact:voice>"
                                + "<contact:email>ivan@example.kz</contact:email>"
                                + "<contact:clID>registrar</contact:clID>"
                                + "</contact:infData></resData>"
                                + "<extension><ext:infData xmlns:ext=\"http://www.nic.kz/contact-ext-1.0\">"
                                + "<ext:residenceDetails country=\"KZ\"><ext:externalIdType>IIN</ext:externalIdType>"
                                + "<ext:externalIdValue>880101300123</ext:externalIdValue>"
                                + "</ext:residenceDetails></ext:infData></extension>");

        EppReply<ContactInfoResult> reply =
                CODEC.unmarshal(xml, commands.contactInfo().id("reg-001").build(), fullGreeting());
        ContactInfoResult contact = reply.data();

        assertEquals("REG-001", contact.id());
        assertEquals("Ivan Petrov", contact.name());
        assertEquals(List.of("Abai 10"), contact.streets());
        assertEquals("Almaty", contact.city());
        assertEquals("registrar", contact.sponsoringClientId());
        assertTrue(contact.linked());
        assertEquals(new ResidenceDetails("KZ", "IIN", "880101300123"), contact.residenceDetails());
        assertFalse(reply.redactedXml().contains("880101300123"), reply.redactedXml());
    }

    @Test
    void domainCheckReportsAvailabilityAndReason() throws Exception {
        String xml =
                response(
                        OK
                                + "<resData><domain:chkData "
                                + DOMAIN
                                + "><domain:cd><domain:name avail=\"1\">example.kz</domain:name></domain:cd>"
                                + "<domain:cd><domain:name avail=\"0\">TAKEN.KZ</domain:name>"
                                + "<domain:reason>In use</domain:reason></domain:cd>"
                                + "</domain:chkData></resData>");

        CheckResult result =
                CODEC.unmarshal(
                                xml,
                                commands.domainCheck().name("example.kz").name("taken.kz").build(),
                                fullGreeting())
                        .data();

        assertEquals(2, result.items().size());
        assertTrue(result.items().get(0).available());
        assertFalse(result.items().get(1).available());
        assertEquals("In use", result.items().get(1).reason());
    }

    @Test
    void contactCheckComparesHandlesWithoutCase() throws Exception {
        String xml =
                response(
                        OK
                                + "<resData><contact:chkData xmlns:contact=\"urn:ietf:params:xml:ns:contact-1.0\">"
                                + "<contact:cd><contact:id avail=\"false\">REG-001</contact:id></contact:cd>"
                                + "</contact:chkData></resData>");

        CheckResult result =
                CODEC.unmarshal(xml, commands.contactCheck().id("reg-001").build(), fullGreeting())
                        .data();

        assertFalse(result.items().getFirst().available());
    }

    @Test
    void domainCreateReturnsTheCreationData() throws Exception {
        String xml =
                response(
                        OK
                                + "<resData><domain:creData "
                                + DOMAIN
                                + "><domain:name>example.kz</domain:name>"
                                + "<domain:crDate>2026-11-01T10:00:00Z</domain:crDate>"
                                + "<domain:exDate>2027-11-01T10:00:00Z</domain:exDate>"
                                + "</domain:creData></resData>");
        var create =
                commands.domainCreate()
                        .name("example.kz")
                        .registrant("reg-001")
                        .authInfo("Auth-Secret-71")
                        .build();

        CreatedResult created = CODEC.unmarshal(xml, create, fullGreeting()).data();

        assertEquals("example.kz", created.id());
        assertEquals(Instant.parse("2027-11-01T10:00:00Z"), created.expiresAt());
    }

    @Test
    void errorReplyHasNoData() throws Exception {
        String xml = response("<result code=\"2303\"><msg>Object does not exist</msg></result>");

        EppReply<DomainInfoResult> reply = decodeDomainInfo(xml);

        assertFalse(reply.isSuccess());
        assertEquals("Object does not exist", reply.result().message());
        assertNull(reply.data());
    }

    @Test
    void registryStatusChangeNoticeIsDecoded() throws Exception {
        String xml =
                pollMessage(
                        "<domain:chgData "
                                + DOMAIN
                                + "><domain:name> example.kz </domain:name>"
                                + "<domain:opDate>2026-11-01T09:00:00Z</domain:opDate>"
                                + "<domain:op><domain:add><domain:status s=\"serverHold\"> Court order </domain:status>"
                                + "</domain:add><domain:rem><domain:status s=\"clientHold\"/></domain:rem>"
                                + "</domain:op></domain:chgData>");

        PollResult poll = poll(xml);

        assertEquals(3, poll.count());
        assertEquals("101", poll.messageId());
        assertEquals("Registry notice", poll.message());
        assertTrue(poll.rawObjectXml().contains("chgData"), poll.rawObjectXml());
        assertEquals(
                new RegistryNotice.DomainChange(
                        "example.kz",
                        Instant.parse("2026-11-01T09:00:00Z"),
                        List.of(new RegistryNotice.Status("serverHold", "Court order")),
                        List.of(new RegistryNotice.Status("clientHold", ""))),
                poll.data());
    }

    @Test
    void registryDeletionNoticeKeepsAMalformedDateOut() throws Exception {
        String xml =
                pollMessage(
                        "<domain:delData "
                                + DOMAIN
                                + "><domain:name>gone.kz</domain:name>"
                                + "<domain:opDate>yesterday</domain:opDate></domain:delData>");

        RegistryNotice notice = assertInstanceOf(RegistryNotice.class, poll(xml).data());

        assertEquals(new RegistryNotice.DomainDeletion("gone.kz", null), notice);
        assertNull(notice.operationDate());
    }

    @Test
    void changeNoticeWithoutOperationHasNoStatuses() throws Exception {
        String xml =
                pollMessage(
                        "<domain:chgData "
                                + DOMAIN
                                + "><domain:name>example.kz</domain:name></domain:chgData>");

        var change = assertInstanceOf(RegistryNotice.DomainChange.class, poll(xml).data());

        assertTrue(change.added().isEmpty());
        assertTrue(change.removed().isEmpty());
        assertNull(change.operationDate());
    }

    @Test
    void standardPendingActionNoticeStillDecodes() throws Exception {
        String xml =
                pollMessage(
                        "<domain:panData "
                                + DOMAIN
                                + "><domain:name paResult=\"1\">example.kz</domain:name>"
                                + "<domain:paTRID><clTRID>ABC-1</clTRID><svTRID>XYZ-1</svTRID></domain:paTRID>"
                                + "<domain:paDate>2026-11-01T09:59:00Z</domain:paDate></domain:panData>");

        var pending = assertInstanceOf(PendingActionResult.class, poll(xml).data());

        assertEquals("example.kz", pending.name());
        assertTrue(pending.success());
        assertEquals("XYZ-1", pending.serverTransactionId());
    }

    @Test
    void emptyQueueIsNotAnError() throws Exception {
        String xml = response("<result code=\"1300\"><msg>No messages</msg></result>");

        EppReply<PollResult> reply =
                CODEC.unmarshal(xml, commands.poll().request().build(), fullGreeting());

        assertEquals(1300, reply.result().code());
        assertEquals(0, reply.data().count());
        assertNull(reply.messageQueue());
    }

    @Test
    void queueStateOfAnyReplyIsExposed() throws Exception {
        String xml = response(OK + "<msgQ count=\"2\" id=\"900\"/>");

        var reply =
                CODEC.unmarshal(
                        xml, commands.domainDelete().name("example.kz").build(), fullGreeting());

        assertEquals(new EppMessageQueue(2, "900", null, ""), reply.messageQueue());
    }

    @Test
    void accountInfoReplyIsDecodedFromEitherNamespace() throws Exception {
        String body =
                "<account:balance>150000.00</account:balance>"
                        + "<account:creditLimit>0</account:creditLimit>"
                        + "<account:lockedAmount>2500.50</account:lockedAmount>"
                        + "<account:lockedDomains><account:lockedDomain>"
                        + "<account:domain> example.kz </account:domain><account:period>1</account:period>"
                        + "<account:amount>2500.50</account:amount>"
                        + "</account:lockedDomain></account:lockedDomains>";
        var command = commands.accountInfo().all().build();

        for (String namespace : List.of(AccountWire.NAMESPACE, AccountWire.REQUEST_NAMESPACE)) {
            String xml =
                    response(
                            OK
                                    + "<resData><account:infData xmlns:account=\""
                                    + namespace
                                    + "\">"
                                    + body
                                    + "</account:infData></resData>");

            AccountInfoResult account = CODEC.unmarshal(xml, command, fullGreeting()).data();

            assertEquals(new BigDecimal("150000.00"), account.balance());
            assertEquals(BigDecimal.ZERO, account.creditLimit());
            assertEquals(new BigDecimal("2500.50"), account.lockedAmount());
            assertEquals(
                    List.of(
                            new AccountInfoResult.LockedDomain(
                                    "example.kz", 1, new BigDecimal("2500.50"))),
                    account.lockedDomains());
        }
    }

    @Test
    void accountInfoFailureAndMissingDataAreHandled() throws Exception {
        var command = commands.accountInfo().build();

        EppReply<AccountInfoResult> refused =
                CODEC.unmarshal(
                        response("<result code=\"2101\"><msg>Unimplemented command</msg></result>"),
                        command,
                        fullGreeting());

        assertNull(refused.data());
        assertThrows(
                EppClientException.class,
                () -> CODEC.unmarshal(response(OK), command, fullGreeting()));
    }

    @Test
    void sessionRepliesAreDecodedWithoutACommand() throws Exception {
        EppReply<Void> reply =
                CODEC.unmarshalSession(
                        response(
                                "<result code=\"2500\"><msg>Command failed; server closing</msg></result>"));

        assertFalse(reply.isSuccess());
        assertTrue(reply.endsSession());
    }
}
