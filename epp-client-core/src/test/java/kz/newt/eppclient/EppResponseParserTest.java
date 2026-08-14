package kz.newt.eppclient;

import kz.newt.eppclient.command.AccountField;
import kz.newt.eppclient.response.EppResponses;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Evidence(level = Evidence.Level.NORMATIVE, source = "docs/references/rfc and docs/references/kaznic",
        section = "EPP object responses, Account 1.0, RFC 3915 and RFC 5910 examples",
        capturedOrReviewed = "2026-08-13")
class EppResponseParserTest {
    private final EppCommandFactory commands = EppCommandFactories.forSpecification(EppSpecification.KAZNIC_2026_06_01);

    @Test
    void greetingIsParsedByNamespaceAndRejectsDoctype() {
        EppGreeting greeting = EppXml.greeting("""
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><greeting><svID>KazNIC</svID>
                <svDate>2026-06-01T00:00:00Z</svDate><svcMenu><version>1.0</version><lang>en</lang>
                <objURI>urn:ietf:params:xml:ns:domain-1.0</objURI><svcExtension>
                <extURI>urn:kaznic:params:xml:ns:kz-law-ext-2.0</extURI></svcExtension></svcMenu></greeting></epp>
                """);
        assertEquals("KazNIC", greeting.serverId());
        assertEquals(Instant.parse("2026-06-01T00:00:00Z"), greeting.serverDate());
        assertEquals(1, greeting.extensionUris().size());
        assertThrows(IllegalArgumentException.class, () -> EppXml.greeting("""
                <!DOCTYPE epp [<!ENTITY x SYSTEM "file:///etc/passwd">]>
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><greeting><svID>&x;</svID></greeting></epp>
                """));
    }

    @Test
    @Evidence(level = Evidence.Level.SERVER_CAPTURED,
            source = "epp-client-core/src/test/resources/fixtures/kaznic-greeting-2026-08-13.xml",
            section = "Exact testepp.nic.kz:3121 greeting frame",
            capturedOrReviewed = "2026-08-13", redactions = {})
    void capturedKaznicGreetingPreservesServerOrderAndChoosesTheFirstAdvertisedAlias() throws Exception {
        try (var input = getClass().getResourceAsStream("/fixtures/kaznic-greeting-2026-08-13.xml")) {
            assertNotNull(input);
            EppGreeting greeting = EppXml.greeting(new String(input.readAllBytes(), StandardCharsets.UTF_8));
            assertEquals("KazNIC Registry EPP server", greeting.serverId());
            assertEquals(Instant.parse("2026-08-13T10:52:42.905Z"), greeting.serverDate());
            assertEquals(List.of(EppXml.DOMAIN_URI, EppXml.CONTACT_URI, EppXml.HOST_URI),
                    greeting.objectUris());
            assertFalse(greeting.extensionUris().contains(EppXml.ACCOUNT_EXTENSION_URI));

            EppCapabilities capabilities = EppCapabilities.advertised(greeting);
            assertEquals(EppXml.SERVER_LOCATION_EXTENSION_URI,
                    capabilities.selectedExtensionUris().get(EppXml.SERVER_LOCATION_EXTENSION_URI));
            assertEquals(EppXml.KZ_LAW_EXTENSION_2_URI,
                    capabilities.selectedExtensionUris().get(EppXml.KZ_LAW_EXTENSION_2_URI));
            assertEquals(EppXml.CONTACT_EXTENSION_URI,
                    capabilities.selectedExtensionUris().get(EppXml.CONTACT_EXTENSION_URI));
        }
    }

    @Test
    void contactInfoIncludesResidenceDetails() {
        var command = commands.contactInfo().id("C-1").build();
        EppReply<EppResponses.ContactInfo> reply = EppXml.reply(response("""
                <contact:infData xmlns:contact="urn:ietf:params:xml:ns:contact-1.0">
                  <contact:id>C-1</contact:id><contact:roid>R-1</contact:roid>
                  <contact:status s="clientUpdateProhibited" lang="ru">Ручная проверка</contact:status>
                  <contact:postalInfo type="int"><contact:name>Alice</contact:name><contact:org>Org</contact:org>
                    <contact:addr><contact:street>Abai 1</contact:street><contact:city>Almaty</contact:city>
                    <contact:sp>Almaty</contact:sp><contact:pc>050000</contact:pc><contact:cc>KZ</contact:cc></contact:addr>
                  </contact:postalInfo><contact:voice x="101">+7.7270000000</contact:voice><contact:fax>+7.7270000001</contact:fax>
                  <contact:email>a@example.kz</contact:email><contact:clID>client</contact:clID>
                  <contact:crID>creator</contact:crID><contact:crDate>2026-06-01T00:00:00Z</contact:crDate>
                  <contact:authInfo><contact:pw roid="R-OTHER">object-secret</contact:pw></contact:authInfo>
                  <contact:disclose flag="0"><contact:name type="loc"/><contact:voice/><contact:email/></contact:disclose>
                </contact:infData>
                """, """
                <contact-ext:infData xmlns:contact-ext="urn:kaznic:params:xml:ns:contact-ext-1.0">
                  <contact-ext:residenceDetails country="KZ"><contact-ext:externalIdType>IIN</contact-ext:externalIdType>
                  <contact-ext:externalIdValue>123456789012</contact-ext:externalIdValue></contact-ext:residenceDetails>
                </contact-ext:infData>
                """), command);
        EppResponses.ContactInfo data = reply.data().orElseThrow();
        assertEquals("C-1", data.id());
        assertEquals("ru", data.statuses().getFirst().language());
        assertEquals("Ручная проверка", data.statuses().getFirst().reason());
        assertEquals("IIN", data.residenceDetails().externalIdType());
        assertEquals("+7.7270000000", data.voice().number());
        assertEquals("101", data.voice().extension());
        assertEquals("object-secret", data.authInfo().password());
        assertEquals("R-OTHER", data.authInfo().roid());
        assertFalse(data.disclosure().allow());
        assertEquals(java.util.Set.of(
                kz.newt.eppclient.command.ContactDisclosureField.NAME_LOCALIZED,
                kz.newt.eppclient.command.ContactDisclosureField.VOICE,
                kz.newt.eppclient.command.ContactDisclosureField.EMAIL), data.disclosure().fields());
        assertFalse(reply.redactedXml().contains("object-secret"));
        assertTrue(reply.redactedXml().contains("***"));
    }

    @Test
    void domainInfoCombinesKaznicRgpAndDnssecExtensions() {
        var command = commands.domainInfo().name("example.kz").build();
        EppReply<EppResponses.DomainInfo> reply = EppXml.reply(response("""
                <domain:infData xmlns:domain="urn:ietf:params:xml:ns:domain-1.0"><domain:name>example.kz</domain:name>
                <domain:roid>D-1</domain:roid><domain:status s="ok"/><domain:registrant>C-1</domain:registrant>
                <domain:contact type="tech">C-2</domain:contact><domain:ns><domain:hostObj>ns1.example.kz</domain:hostObj></domain:ns>
                <domain:clID>client</domain:clID><domain:exDate>2027-06-01</domain:exDate></domain:infData>
                """, """
                <srvloc:infData xmlns:srvloc="urn:kaznic:params:xml:ns:srvloc-1.0"><srvloc:street>A</srvloc:street><srvloc:city>B</srvloc:city><srvloc:sp>C</srvloc:sp></srvloc:infData>
                <kz:infData xmlns:kz="urn:kaznic:params:xml:ns:kz-law-ext-2.0"><kz:registration-purpose>Site</kz:registration-purpose><kz:digitalSignature actionType="REGISTRANT-IDENTITY-VERIFICATION"><kz:signatureHash>HASH</kz:signatureHash></kz:digitalSignature></kz:infData>
                <rgp:infData xmlns:rgp="urn:ietf:params:xml:ns:rgp-1.0"><rgp:rgpStatus s="addPeriod"/></rgp:infData>
                <secDNS:infData xmlns:secDNS="urn:ietf:params:xml:ns:secDNS-1.1"><secDNS:maxSigLife>604800</secDNS:maxSigLife><secDNS:dsData><secDNS:keyTag>123</secDNS:keyTag><secDNS:alg>12</secDNS:alg><secDNS:digestType>3</secDNS:digestType><secDNS:digest>AABB</secDNS:digest></secDNS:dsData></secDNS:infData>
                """), command);
        var data = reply.data().orElseThrow();
        assertEquals("Site", data.extensions().registrationPurpose());
        assertEquals("addPeriod", data.extensions().rgpStatuses().getFirst());
        assertEquals(604800, data.extensions().dnsSec().maxSignatureLifetime());
        assertEquals(12, data.extensions().dnsSec().dsData().getFirst().algorithm());
        assertEquals("A", data.extensions().serverLocation().street());
    }

    @Test
    void accountAndPollPayloadsAreTyped() {
        var accountCommand = commands.accountInfo().addField(AccountField.LOCKED_DOMAINS).build();
        EppReply<EppResponses.AccountInfo> account = EppXml.reply(response("""
                <account:infData xmlns:account="urn:kaznic:params:xml:ns:account-1.0"><account:balance>100.50</account:balance>
                <account:creditLimit>20</account:creditLimit><account:lockedAmount>3.25</account:lockedAmount>
                <account:lockedDomains><account:lockedDomain><account:domain>example.kz</account:domain><account:period>1</account:period><account:amount>3.25</account:amount></account:lockedDomain></account:lockedDomains></account:infData>
                """, ""), accountCommand);
        assertEquals(new BigDecimal("100.50"), account.data().orElseThrow().balance());
        assertEquals("example.kz", account.data().orElseThrow().lockedDomains().getFirst().name());

        String pollXml = """
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><response><result code="1301"><msg>ack</msg></result>
                <msgQ count="2" id="42"><qDate>2026-06-01T00:00:00Z</qDate><msg>changed</msg></msgQ><resData>
                <domain:chgData xmlns:domain="urn:ietf:params:xml:ns:domain-1.0"><domain:name>example.kz</domain:name><domain:opDate>2026-06-01T00:00:00Z</domain:opDate><domain:op><domain:add><domain:status s="serverHold"/></domain:add></domain:op></domain:chgData>
                </resData><trID><clTRID>C</clTRID><svTRID>S</svTRID></trID></response></epp>
                """;
        EppReply<EppResponses.Poll> poll = EppXml.reply(pollXml, commands.pollRequest());
        assertEquals("42", poll.pollQueue().orElseThrow().id());
        assertInstanceOf(EppResponses.DomainChanged.class, poll.data().orElseThrow().event());
    }

    @Test
    void allResultsAndExtendedErrorsArePreserved() {
        String xml = """
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><response>
                <result code="2005"><msg>Syntax</msg><extValue><value><domain:name xmlns:domain="urn:ietf:params:xml:ns:domain-1.0">bad</domain:name></value><reason>Invalid name</reason></extValue></result>
                <result code="2306"><msg>Policy</msg></result><trID><clTRID>C</clTRID><svTRID>S</svTRID></trID></response></epp>
                """;
        EppReply<EppResponses.NoData> reply = EppXml.reply(xml);
        assertEquals(2, reply.results().size());
        assertEquals("Invalid name", reply.results().getFirst().extendedErrors().getFirst().reason());
        assertFalse(reply.isSuccess());

        EppReply<EppResponses.NoData> mixed = EppXml.reply("""
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><response>
                  <result code="1000"><msg>first succeeded</msg></result>
                  <result code="2306"><msg>second failed</msg></result>
                  <trID><clTRID>C</clTRID><svTRID>S</svTRID></trID>
                </response></epp>
                """);
        assertEquals(1000, mixed.code(), "code() remains the first result for compatibility");
        assertFalse(mixed.isSuccess(), "every result must be successful");
    }

    @Test
    void coreObjectResponseVariantsAreTyped() {
        var contactCheck = EppXml.reply(response("""
                <contact:chkData xmlns:contact="urn:ietf:params:xml:ns:contact-1.0"><contact:cd>
                <contact:id avail="true">C-1</contact:id></contact:cd></contact:chkData>
                """, ""), commands.contactCheck().addId("C-1").build());
        assertTrue(contactCheck.data().orElseThrow().items().getFirst().available());

        var contactCreateBuilder = commands.contactCreate().id("C-1").postalInfo(postal()).email("a@example.kz")
                .voice("+7.7270000000").fax("+7.7270000001").authInfo("secret");
        ((kz.newt.eppclient.spec.v20260601.ContactCreate.Builder) contactCreateBuilder)
                .residenceDetails("US", "SSN", "123");
        var contactCreate = EppXml.reply(response("""
                <contact:creData xmlns:contact="urn:ietf:params:xml:ns:contact-1.0"><contact:id>C-1</contact:id>
                <contact:crDate>2026-06-01T00:00:00Z</contact:crDate></contact:creData>
                """, ""), contactCreateBuilder.build());
        assertEquals("C-1", contactCreate.data().orElseThrow().id());

        var contactTransfer = EppXml.reply(response("""
                <contact:trnData xmlns:contact="urn:ietf:params:xml:ns:contact-1.0"><contact:id>C-1</contact:id>
                <contact:trStatus>pending</contact:trStatus><contact:reID>A</contact:reID>
                <contact:reDate>2026-06-01T00:00:00Z</contact:reDate><contact:acID>B</contact:acID>
                <contact:acDate>2026-06-02T00:00:00Z</contact:acDate></contact:trnData>
                """, ""), commands.contactTransfer().operation(kz.newt.eppclient.command.ContactTransferOperation.QUERY)
                .id("C-1").authInfo("secret").build());
        assertEquals("pending", contactTransfer.data().orElseThrow().transferStatus());
        assertInstanceOf(EppResponses.ContactUpdate.class, EppXml.reply(response("", ""),
                commands.contactUpdate().id("C-1").email("new@example.kz").build()).data().orElseThrow());
        assertInstanceOf(EppResponses.ContactDelete.class, EppXml.reply(response("", ""),
                commands.contactDelete().id("C-1").build()).data().orElseThrow());

        var domainCheck = EppXml.reply(response("""
                <domain:chkData xmlns:domain="urn:ietf:params:xml:ns:domain-1.0"><domain:cd>
                <domain:name avail="false">example.kz</domain:name><domain:reason>in use</domain:reason>
                </domain:cd></domain:chkData>
                """, ""), commands.domainCheck().addName("example.kz").build());
        assertEquals("in use", domainCheck.data().orElseThrow().items().getFirst().reason());

        var domainCreate = EppXml.reply(response("""
                <domain:creData xmlns:domain="urn:ietf:params:xml:ns:domain-1.0"><domain:name>example.kz</domain:name>
                <domain:crDate>2026-06-01T00:00:00Z</domain:crDate><domain:exDate>2027-06-01T00:00:00Z</domain:exDate>
                </domain:creData>
                """, ""), commands.domainCreate().name("example.kz").registrant("C-1").authInfo("secret").build());
        assertEquals(java.time.LocalDate.of(2027, 6, 1), domainCreate.data().orElseThrow().expirationDate());

        var renew = EppXml.reply(response("""
                <domain:renData xmlns:domain="urn:ietf:params:xml:ns:domain-1.0"><domain:name>example.kz</domain:name>
                <domain:exDate>2028-06-01</domain:exDate></domain:renData>
                """, ""), commands.domainRenew().name("example.kz")
                .currentExpirationDate(java.time.LocalDate.of(2027, 6, 1)).build());
        assertEquals(java.time.LocalDate.of(2028, 6, 1), renew.data().orElseThrow().expirationDate());

        var transfer = EppXml.reply(response("""
                <domain:trnData xmlns:domain="urn:ietf:params:xml:ns:domain-1.0"><domain:name>example.kz</domain:name>
                <domain:trStatus>approved</domain:trStatus><domain:reID>A</domain:reID>
                <domain:reDate>2026-06-01T00:00:00Z</domain:reDate><domain:acID>B</domain:acID>
                <domain:acDate>2026-06-02T00:00:00Z</domain:acDate><domain:exDate>2027-06-01</domain:exDate>
                </domain:trnData>
                """, ""), commands.domainTransfer().operation(kz.newt.eppclient.command.DomainTransferOperation.QUERY)
                .name("example.kz").authInfo("secret").build());
        assertEquals("approved", transfer.data().orElseThrow().transferStatus());

        var hostCheck = EppXml.reply(response("""
                <host:chkData xmlns:host="urn:ietf:params:xml:ns:host-1.0"><host:cd>
                <host:name avail="1">ns1.example.kz</host:name></host:cd></host:chkData>
                """, ""), commands.hostCheck().addName("ns1.example.kz").build());
        assertTrue(hostCheck.data().orElseThrow().items().getFirst().available());

        var hostCreate = EppXml.reply(response("""
                <host:creData xmlns:host="urn:ietf:params:xml:ns:host-1.0"><host:name>ns1.example.kz</host:name>
                <host:crDate>2026-06-01T00:00:00Z</host:crDate></host:creData>
                """, ""), commands.hostCreate().name("ns1.example.kz").build());
        assertEquals("ns1.example.kz", hostCreate.data().orElseThrow().name());
        assertInstanceOf(EppResponses.HostUpdate.class, EppXml.reply(response("", ""),
                commands.hostUpdate().name("ns1.example.kz")
                        .addStatus(kz.newt.eppclient.command.HostStatus.CLIENT_UPDATE_PROHIBITED).build())
                .data().orElseThrow());
        assertInstanceOf(EppResponses.DomainDelete.class, EppXml.reply(response("", ""),
                commands.domainDelete().name("example.kz").build()).data().orElseThrow());
        assertInstanceOf(EppResponses.HostDelete.class, EppXml.reply(response("", ""),
                commands.hostDelete().name("ns1.example.kz").build()).data().orElseThrow());
        assertInstanceOf(EppResponses.PollAck.class, EppXml.reply(response("", ""),
                commands.pollAck("42")).data().orElseThrow());
    }

    @Test
    void successfulResponseRequiresTheExactPayloadNamespace() {
        var create = commands.domainCreate().name("exact.kz").registrant("C-1")
                .authInfo("secret").build();
        assertThrows(IllegalArgumentException.class, () -> EppXml.reply(response("""
                <fake:creData xmlns:fake="urn:wrong:domain"><fake:name>forged.kz</fake:name></fake:creData>
                """, ""), create));

        var reply = EppXml.reply(response("""
                <domain:creData xmlns:domain="urn:ietf:params:xml:ns:domain-1.0"
                                xmlns:fake="urn:wrong:domain">
                  <fake:name>forged.kz</fake:name><domain:name>exact.kz</domain:name>
                  <domain:crDate>2026-06-01T00:00:00Z</domain:crDate>
                  <domain:exDate>2027-06-01</domain:exDate>
                </domain:creData>
                """, ""), create);
        assertEquals("exact.kz", reply.data().orElseThrow().name());
    }

    @Test
    void rgpUnknownPollAndMalformedXmlAreHandled() {
        var restore = EppXml.reply(response("", """
                <rgp:upData xmlns:rgp="urn:ietf:params:xml:ns:rgp-1.0"><rgp:rgpStatus s="pendingRestore"/></rgp:upData>
                """), commands.domainRestoreRequest().name("example.kz").build());
        assertEquals("pendingRestore", restore.data().orElseThrow().status());

        String unknownXml = """
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><response><result code="1301"><msg>ack</msg></result>
                <msgQ count="1" id="7"><qDate>2026-06-01T00:00:00Z</qDate><msg>custom</msg></msgQ><resData>
                <x:event xmlns:x="urn:example:custom"><x:pw>poll-secret</x:pw></x:event></resData>
                <trID><clTRID>C</clTRID><svTRID>S</svTRID></trID></response></epp>
                """;
        var unknown = (EppResponses.UnknownPollEvent) EppXml.reply(unknownXml, commands.pollRequest())
                .data().orElseThrow().event();
        assertTrue(unknown.xml().contains("poll-secret"));
        assertFalse(unknown.toString().contains("poll-secret"));
        assertThrows(IllegalArgumentException.class, () -> EppXml.reply("<epp><response>"));
    }

    private static String response(String data, String extension) {
        return "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><response><result code=\"1000\"><msg>ok</msg></result><resData>"
                + data + "</resData>" + (extension.isBlank() ? "" : "<extension>" + extension + "</extension>")
                + "<trID><clTRID>C</clTRID><svTRID>S</svTRID></trID></response></epp>";
    }

    private static kz.newt.eppclient.command.PostalInfo postal() {
        return new kz.newt.eppclient.command.PostalInfo.Builder().name("Alice").organization("Example LLC")
                .street("Abai 1").city("Almaty").province("Almaty").postalCode("050000").country("KZ").build();
    }
}
