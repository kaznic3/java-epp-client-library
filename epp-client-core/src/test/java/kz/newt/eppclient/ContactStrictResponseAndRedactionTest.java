package kz.newt.eppclient;

import kz.newt.eppclient.command.ContactAuthInfo;
import kz.newt.eppclient.command.ContactPostalType;
import kz.newt.eppclient.command.ContactResidenceDetails;
import kz.newt.eppclient.command.ContactTransferOperation;
import kz.newt.eppclient.command.PostalInfo;
import kz.newt.eppclient.protocol.EppTemplateRenderer;
import kz.newt.eppclient.response.EppResponses;
import org.junit.jupiter.api.Test;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static kz.newt.eppclient.ContactSchemaValidationTest.VALID_KZ_ID;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Обязательный payload успешных contact-ответов, маскирование персональных
 * данных и переговоры namespace расширения contact-ext.
 */
@Evidence(level = Evidence.Level.UNIT_BOUNDARY,
        source = "RFC 5733 success payload contract and contact-ext 1.0 sections 3-5",
        section = "Malformed payload fixtures, redaction and namespace negotiation",
        capturedOrReviewed = "2026-08-14")
class ContactStrictResponseAndRedactionTest {
    private static final String INFO_DATA = """
            <contact:infData xmlns:contact="urn:ietf:params:xml:ns:contact-1.0">
              <contact:id>C-1</contact:id><contact:roid>C1-KAZNIC</contact:roid>
              <contact:status s="ok"/>
              <contact:postalInfo type="int"><contact:name>Alice</contact:name>
                <contact:addr><contact:street>Abai 1</contact:street><contact:city>Almaty</contact:city>
                <contact:cc>KZ</contact:cc></contact:addr></contact:postalInfo>
              <contact:email>a@example.kz</contact:email><contact:clID>client</contact:clID>
              <contact:crID>creator</contact:crID><contact:crDate>2026-06-01T00:00:00Z</contact:crDate>
            </contact:infData>
            """;
    private static final String RESIDENCE_EXTENSION = """
            <contact-ext:infData xmlns:contact-ext="urn:kaznic:params:xml:ns:contact-ext-1.0">
              <contact-ext:residenceDetails country="KZ">
                <contact-ext:externalIdType>IIN</contact-ext:externalIdType>
                <contact-ext:externalIdValue>%s</contact-ext:externalIdValue>
              </contact-ext:residenceDetails>
            </contact-ext:infData>
            """.formatted(VALID_KZ_ID);

    private final kz.newt.eppclient.spec.v20260601.KazNicCommandFactory commands =
            EppCommandFactories.kazNic2026();
    private final EppTemplateRenderer renderer = new EppTemplateRenderer();

    @Test
    void malformedContactCheckAndCreatePayloadsAreProtocolErrors() {
        var check = commands.contactCheck().addId("C-1").build();
        assertThrows(IllegalArgumentException.class, () -> EppXml.reply(response(
                "<contact:chkData xmlns:contact=\"urn:ietf:params:xml:ns:contact-1.0\"></contact:chkData>",
                ""), check), "check without result rows");
        assertThrows(IllegalArgumentException.class, () -> EppXml.reply(response("""
                <contact:chkData xmlns:contact="urn:ietf:params:xml:ns:contact-1.0"><contact:cd>
                <contact:id>C-1</contact:id></contact:cd></contact:chkData>
                """, ""), check), "check row without the avail attribute");

        var create = contactCreate2026();
        assertThrows(IllegalArgumentException.class, () -> EppXml.reply(response("""
                <contact:creData xmlns:contact="urn:ietf:params:xml:ns:contact-1.0">
                <contact:crDate>2026-06-01T00:00:00Z</contact:crDate></contact:creData>
                """, ""), create), "create without contact:id");
        assertThrows(IllegalArgumentException.class, () -> EppXml.reply(response("""
                <contact:creData xmlns:contact="urn:ietf:params:xml:ns:contact-1.0">
                <contact:id>C-1</contact:id></contact:creData>
                """, ""), create), "create without contact:crDate");
        assertThrows(IllegalArgumentException.class, () -> EppXml.reply(response("", ""), create),
                "create without any payload");
    }

    @Test
    void malformedContactInfoAndTransferPayloadsAreProtocolErrors() {
        var info = commands.contactInfo().id("C-1").build();
        assertDoesNotThrow(() -> EppXml.reply(response(INFO_DATA, ""), info));
        for (String removed : new String[] {
                "<contact:roid>C1-KAZNIC</contact:roid>",
                "<contact:email>a@example.kz</contact:email>",
                "<contact:clID>client</contact:clID>"}) {
            assertThrows(IllegalArgumentException.class, () -> EppXml.reply(
                    response(INFO_DATA.replace(removed, ""), ""), info),
                    "info without " + removed);
        }
        assertThrows(IllegalArgumentException.class, () -> EppXml.reply(response(
                INFO_DATA.replace("type=\"int\"", "type=\"other\""), ""), info),
                "info postal block with an invalid type");
        assertThrows(IllegalArgumentException.class, () -> EppXml.reply(response(
                INFO_DATA.replace("<contact:name>Alice</contact:name>", ""), ""), info),
                "info postal block without a name");

        var transfer = commands.contactTransfer().operation(ContactTransferOperation.QUERY)
                .id("C-1").authInfo("secret").build();
        String transferData = """
                <contact:trnData xmlns:contact="urn:ietf:params:xml:ns:contact-1.0"><contact:id>C-1</contact:id>
                <contact:trStatus>pending</contact:trStatus><contact:reID>A</contact:reID>
                <contact:reDate>2026-06-01T00:00:00Z</contact:reDate><contact:acID>B</contact:acID>
                <contact:acDate>2026-06-02T00:00:00Z</contact:acDate></contact:trnData>
                """;
        assertDoesNotThrow(() -> EppXml.reply(response(transferData, ""), transfer));
        for (String removed : new String[] {
                "<contact:trStatus>pending</contact:trStatus>",
                "<contact:reID>A</contact:reID>",
                "<contact:acDate>2026-06-02T00:00:00Z</contact:acDate>"}) {
            assertThrows(IllegalArgumentException.class, () -> EppXml.reply(
                    response(transferData.replace(removed, ""), ""), transfer),
                    "transfer without " + removed);
        }
    }

    @Test
    void residenceExtensionPayloadIsValidatedAndAliasNamespaceIsAccepted() {
        var info = commands.contactInfo().id("C-1").build();
        assertThrows(IllegalArgumentException.class, () -> EppXml.reply(response(INFO_DATA,
                RESIDENCE_EXTENSION.replace(" country=\"KZ\"", "")), info),
                "residenceDetails without the country attribute");
        assertThrows(IllegalArgumentException.class, () -> EppXml.reply(response(INFO_DATA,
                RESIDENCE_EXTENSION.replace(
                        "<contact-ext:externalIdValue>" + VALID_KZ_ID + "</contact-ext:externalIdValue>", "")),
                info), "residenceDetails without externalIdValue");

        String alias = "http://www.nic.kz/contact-ext-1.0";
        EppReply<EppResponses.ContactInfo> negotiated = EppXml.reply(response(INFO_DATA,
                RESIDENCE_EXTENSION.replace("urn:kaznic:params:xml:ns:contact-ext-1.0", alias)),
                info, EppNamespaces.of(Map.of(EppXml.CONTACT_EXTENSION_URI, alias)));
        assertEquals("KZ", negotiated.data().orElseThrow().residenceDetails().country());
        assertNull(EppXml.reply(response(INFO_DATA,
                        RESIDENCE_EXTENSION.replace("urn:kaznic:params:xml:ns:contact-ext-1.0", alias)), info)
                .data().orElseThrow().residenceDetails(),
                "an alias namespace must not be accepted unless it was negotiated");
    }

    @Test
    void personalIdentifiersAndSecretsAreRedactedInEveryDiagnosticView() {
        var info = commands.contactInfo().id("C-1").build();
        EppReply<EppResponses.ContactInfo> reply = EppXml.reply(response(
                INFO_DATA.replace("</contact:infData>",
                        "<contact:authInfo><contact:pw>object-secret</contact:pw></contact:authInfo></contact:infData>"),
                RESIDENCE_EXTENSION), info);
        assertTrue(reply.xml().contains(VALID_KZ_ID), "raw XML keeps the payload for the caller");
        assertFalse(reply.redactedXml().contains(VALID_KZ_ID), "redactedXml must hide the IIN");
        assertFalse(reply.redactedXml().contains("object-secret"), "redactedXml must hide authInfo");

        EppResponses.ContactInfo data = reply.data().orElseThrow();
        assertFalse(data.toString().contains(VALID_KZ_ID), "ContactInfo.toString must hide the IIN");
        assertFalse(data.toString().contains("object-secret"));
        assertEquals(VALID_KZ_ID, data.residenceDetails().externalIdValue(),
                "the typed accessor still returns the value");
        assertFalse(data.residenceDetails().toString().contains(VALID_KZ_ID));

        assertFalse(new ContactResidenceDetails("KZ", "IIN", VALID_KZ_ID).toString().contains(VALID_KZ_ID));

        String commandXml = renderer.command(contactCreate2026());
        assertTrue(commandXml.contains(VALID_KZ_ID));
        String preview = EppXml.redactSecrets(commandXml);
        assertFalse(preview.contains(VALID_KZ_ID), "redacted command preview must hide the IIN");
        assertFalse(preview.contains("secret"), "redacted command preview must hide authInfo");

        String pollXml = """
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><response><result code="1301"><msg>ack</msg></result>
                <msgQ count="1" id="7"><qDate>2026-06-01T00:00:00Z</qDate><msg>event</msg></msgQ><resData>
                <x:event xmlns:x="urn:example:custom"><x:externalIdValue>%s</x:externalIdValue></x:event></resData>
                <trID><clTRID>C</clTRID><svTRID>S</svTRID></trID></response></epp>
                """.formatted(VALID_KZ_ID);
        var event = (EppResponses.UnknownPollEvent) EppXml.reply(pollXml,
                commands.pollRequest()).data().orElseThrow().event();
        assertFalse(event.toString().contains(VALID_KZ_ID), "poll payload toString must hide the IIN");

        assertFalse(EppXml.redactSecrets(
                "<a><contact-ext:externalIdValue>" + VALID_KZ_ID + "</contact-ext:externalIdValue></a")
                .contains(VALID_KZ_ID), "the non-XML fallback must also hide the IIN");
    }

    @Test
    void residenceModelOverloadsMatchTheStringFormAndRejectIncompleteBlocks() {
        var fromModel = commands.contactCreate().id("C-1").postalInfo(postal())
                .email("a@example.kz").voice("+7.7270000000").fax("+7.7270000001").authInfo("secret")
                .residenceDetails(new ContactResidenceDetails("kz", "iin", VALID_KZ_ID)).build();
        var fromStrings = commands.contactCreate().id("C-1").postalInfo(postal())
                .email("a@example.kz").voice("+7.7270000000").fax("+7.7270000001").authInfo("secret")
                .residenceDetails("kz", "iin", VALID_KZ_ID).build();
        assertEquals(fromStrings.residenceDetails(), fromModel.residenceDetails(),
                "both builder forms must produce the same normalized block");
        assertEquals("KZ", fromModel.residenceCountry(), "country is normalized to upper case");
        assertEquals("IIN", fromModel.residenceIdType());

        var replaced = commands.contactUpdate().id("C-1")
                .replaceResidenceDetails(new ContactResidenceDetails("KZ", "BIN", VALID_KZ_ID)).build();
        assertEquals(new ContactResidenceDetails("KZ", "BIN", VALID_KZ_ID), replaced.residenceDetails());
        assertEquals(java.util.Set.of(EppXml.CONTACT_EXTENSION_URI), replaced.requiredExtensionUris());

        assertThrows(IllegalArgumentException.class,
                () -> new ContactResidenceDetails("KZ", "IIN", "123456789012"), "invalid checksum");
        assertThrows(IllegalArgumentException.class,
                () -> new ContactResidenceDetails("KZ", "SSN", VALID_KZ_ID), "KZ allows only IIN or BIN");
        assertThrows(IllegalArgumentException.class,
                () -> new ContactResidenceDetails("KZ", "IIN", null), "incomplete block");
        assertThrows(IllegalArgumentException.class, () -> commands.contactUpdate().id("C-1")
                .residenceDetails("KZ", null, null).build(), "partial string block");
        assertDoesNotThrow(() -> new ContactResidenceDetails("DE", "TAXID", "DE-123"),
                "non-KZ identifiers skip the Kazakhstan checksum");
    }

    @Test
    void contactAuthInfoRoidFollowsTheEppcomRoidType() {
        assertDoesNotThrow(() -> new ContactAuthInfo("secret", "SH8013-REP"));
        assertDoesNotThrow(() -> new ContactAuthInfo("secret", null));
        assertThrows(IllegalArgumentException.class, () -> new ContactAuthInfo("secret", "NO_SUFFIX"));
        assertThrows(IllegalArgumentException.class, () -> new ContactAuthInfo("secret", "BAD SPACE-REP"));
        assertThrows(IllegalArgumentException.class,
                () -> new ContactAuthInfo("secret", "X".repeat(81) + "-REP"));
    }

    @Test
    void missingContactExtensionBlocksBeforeTheTcpFrameAndKeepsTheSessionUsable() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            CompletableFuture<Void> served = CompletableFuture.runAsync(() -> {
                try (Socket socket = server.accept()) {
                    socket.setSoTimeout(10_000);
                    EppClient.writeFrame(socket, """
                            <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><greeting>
                              <svID>No Contact Extension Registry</svID><svDate>2026-08-14T00:00:00Z</svDate>
                              <svcMenu><version>1.0</version><lang>en</lang>
                                <objURI>urn:ietf:params:xml:ns:contact-1.0</objURI>
                              </svcMenu>
                            </greeting></epp>
                            """);
                    assertTrue(EppClient.readFrame(socket).contains("<login"));
                    EppClient.writeFrame(socket, success());
                    String firstCommandAfterLogin = EppClient.readFrame(socket);
                    assertTrue(firstCommandAfterLogin.contains("<contact:check"),
                            "the blocked contact create must not write an EPP frame");
                    EppClient.writeFrame(socket, checkResponse());
                    assertTrue(EppClient.readFrame(socket).contains("<logout"));
                    EppClient.writeFrame(socket, success());
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            });
            try (EppClient client = EppClient.connect(new EppSettings(
                    "127.0.0.1", server.getLocalPort(), false, "registrar", "secret"))) {
                assertTrue(client.login().isSuccess());
                EppClientException rejected = assertThrows(EppClientException.class,
                        () -> client.execute(contactCreate2026()));
                assertEquals(EppFailureCategory.CAPABILITY, rejected.category());
                assertFalse(rejected.sessionCorrupted(), "the session must stay open");
                assertTrue(client.execute(commands.contactCheck().addId("C-1").build()).isSuccess());
                assertTrue(client.logout().isSuccess());
            }
            served.get(10, TimeUnit.SECONDS);
        }
    }

    private kz.newt.eppclient.spec.v20260601.ContactCreate contactCreate2026() {
        return commands.contactCreate().id("C-1").postalInfo(postal())
                .email("a@example.kz").voice("+7.7270000000").fax("+7.7270000001").authInfo("secret")
                .residenceDetails(new ContactResidenceDetails("KZ", "IIN", VALID_KZ_ID)).build();
    }

    private static PostalInfo postal() {
        return new PostalInfo.Builder().type(ContactPostalType.INTERNATIONAL)
                .name("Alice").organization("Example LLC").street("Abai 1").city("Almaty")
                .province("Almaty").postalCode("050000").country("KZ").build();
    }

    private static String response(String data, String extension) {
        return "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><response><result code=\"1000\"><msg>ok</msg></result>"
                + (data.isBlank() ? "" : "<resData>" + data + "</resData>")
                + (extension.isBlank() ? "" : "<extension>" + extension + "</extension>")
                + "<trID><clTRID>C</clTRID><svTRID>S</svTRID></trID></response></epp>";
    }

    private static String success() {
        return "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><response><result code=\"1000\"><msg>OK</msg>"
                + "</result><trID><clTRID>C</clTRID><svTRID>S</svTRID></trID></response></epp>";
    }

    private static String checkResponse() {
        return response("""
                <contact:chkData xmlns:contact="urn:ietf:params:xml:ns:contact-1.0"><contact:cd>
                <contact:id avail="1">C-1</contact:id></contact:cd></contact:chkData>
                """, "");
    }
}
