package kz.kaznic.eppclient.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import kz.kaznic.eppclient.EppClientException;
import kz.kaznic.eppclient.EppExtendedError;
import kz.kaznic.eppclient.EppMessageQueue;
import kz.kaznic.eppclient.EppReply;
import kz.kaznic.eppclient.command.DomainCheck;
import kz.kaznic.eppclient.command.DomainCreate;
import kz.kaznic.eppclient.command.DomainDelete;
import kz.kaznic.eppclient.command.DomainInfo;
import kz.kaznic.eppclient.command.EppCommandFactory;
import kz.kaznic.eppclient.command.HostCheck;
import kz.kaznic.eppclient.command.Poll;
import kz.kaznic.eppclient.profile.EppGreeting;
import kz.kaznic.eppclient.response.CheckResult;
import kz.kaznic.eppclient.response.CreatedResult;
import kz.kaznic.eppclient.response.DomainInfoResult;
import kz.kaznic.eppclient.response.EmptyResult;
import kz.kaznic.eppclient.response.PendingActionResult;
import kz.kaznic.eppclient.response.PollResult;
import kz.kaznic.eppclient.response.TransferResult;
import kz.kaznic.eppclient.testing.TestProfile;
import org.junit.jupiter.api.Test;

/** RFC 5730 responses decoded by the common codec. */
class ResponseDecodingTest {
    private static final EppCodec CODEC = TestProfile.DEFAULT.codec();
    private static final EppCommandFactory COMMANDS = TestProfile.DEFAULT.commands();
    private static final EppGreeting GREETING = TestProfile.greeting();
    private static final Poll POLL_REQUEST = COMMANDS.poll().request().build();

    static String response(String children) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><response>"
                + children
                + "<trID><clTRID>cl-1</clTRID><svTRID>sv-1</svTRID></trID></response></epp>";
    }

    private static final String OK = "<result code=\"1000\"><msg>Command completed</msg></result>";

    private static final String PENDING_MESSAGE =
            response(
                    "<result code=\"1301\"><msg>Command completed successfully; ack to"
                            + " dequeue</msg></result>"
                            + "<msgQ count=\"5\" id=\"12345\"><qDate>2026-11-01T10:00:00.0Z</qDate>"
                            + "<msg>Pending action completed successfully.</msg></msgQ>"
                            + "<resData><domain:panData"
                            + " xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\">"
                            + "<domain:name paResult=\"1\">example.kz</domain:name>"
                            + "<domain:paTRID><clTRID>ABC-12345</clTRID><svTRID>54321-XYZ</svTRID>"
                            + "</domain:paTRID>"
                            + "<domain:paDate>2026-11-01T09:59:00.0Z</domain:paDate>"
                            + "</domain:panData></resData>");

    @Test
    void pollRequestDecodesQueueStateAndPendingActionPayload() throws EppClientException {
        EppReply<PollResult> reply = CODEC.unmarshal(PENDING_MESSAGE, POLL_REQUEST, GREETING);

        assertEquals(1301, reply.result().code());
        PollResult poll = reply.data();
        assertEquals(5, poll.count());
        assertEquals("12345", poll.messageId());
        assertEquals("Pending action completed successfully.", poll.message());
        assertEquals(Instant.parse("2026-11-01T10:00:00Z"), poll.queuedAt());
        assertTrue(poll.rawObjectXml().contains("example.kz"), poll.rawObjectXml());
        PendingActionResult pending = assertInstanceOf(PendingActionResult.class, poll.data());
        assertEquals("example.kz", pending.name());
        assertTrue(pending.success());
        assertEquals("ABC-12345", pending.clientTransactionId());
        assertEquals("54321-XYZ", pending.serverTransactionId());

        EppMessageQueue queue = reply.messageQueue();
        assertEquals(new EppMessageQueue(5, "12345", poll.queuedAt(), poll.message()), queue);
        assertTrue(queue.hasMessages());
    }

    @Test
    void pollTransferNotificationIsDecoded() throws EppClientException {
        String xml =
                response(
                        "<result code=\"1301\"><msg>ack</msg></result>"
                                + "<msgQ count=\"1\" id=\"9\"><msg>Transfer requested</msg></msgQ>"
                                + "<resData><domain:trnData"
                                + " xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\">"
                                + "<domain:name>example.kz</domain:name>"
                                + "<domain:trStatus>pending</domain:trStatus>"
                                + "<domain:reID>gaining</domain:reID>"
                                + "<domain:reDate>2026-11-01T00:00:00Z</domain:reDate>"
                                + "<domain:acID>losing</domain:acID>"
                                + "<domain:acDate>2026-11-06T00:00:00Z</domain:acDate>"
                                + "</domain:trnData></resData>");

        PollResult poll = CODEC.unmarshal(xml, POLL_REQUEST, GREETING).data();

        TransferResult transfer = assertInstanceOf(TransferResult.class, poll.data());
        assertEquals("example.kz", transfer.id());
        assertEquals("pending", transfer.status());
        assertEquals("gaining", transfer.requestedBy());
        assertEquals("losing", transfer.actedBy());
        assertEquals(Instant.parse("2026-11-06T00:00:00Z"), transfer.actionDueAt());
    }

    @Test
    void pollMessageWithoutCountOrValidDateStaysUsable() throws EppClientException {
        String xml =
                response(
                        "<result code=\"1301\"><msg>ack to dequeue</msg></result>"
                                + "<msgQ id=\"77\"><qDate>yesterday</qDate>"
                                + "<msg>Registry notice</msg></msgQ>");

        PollResult poll = CODEC.unmarshal(xml, POLL_REQUEST, GREETING).data();

        assertEquals(0, poll.count());
        assertEquals("77", poll.messageId());
        assertNull(poll.queuedAt());
        assertNull(poll.data());
        assertEquals("", poll.rawObjectXml());
    }

    @Test
    void emptyQueueIsNotAnError() throws EppClientException {
        String xml = response("<result code=\"1300\"><msg>No messages</msg></result>");

        EppReply<PollResult> reply = CODEC.unmarshal(xml, POLL_REQUEST, GREETING);

        assertEquals(1300, reply.result().code());
        assertEquals(0, reply.data().count());
        assertEquals("", reply.data().messageId());
        assertNull(reply.messageQueue());
    }

    @Test
    void pendingMessageWithoutIdCannotBeAcknowledgedAndIsRejected() {
        String xml =
                response(
                        "<result code=\"1301\"><msg>ack to dequeue</msg></result>"
                                + "<msgQ count=\"1\"><msg>Lost</msg></msgQ>");

        assertThrows(EppClientException.class, () -> CODEC.unmarshal(xml, POLL_REQUEST, GREETING));
    }

    @Test
    void queueStateOfAnyReplyIsExposed() throws EppClientException {
        DomainDelete delete = COMMANDS.domainDelete().name("example.kz").build();
        String xml = response(OK + "<msgQ count=\"2\" id=\"900\"/>");

        EppReply<EmptyResult> reply = CODEC.unmarshal(xml, delete, GREETING);

        assertTrue(reply.isSuccess());
        assertSame(EmptyResult.INSTANCE, reply.data());
        assertEquals(new EppMessageQueue(2, "900", null, ""), reply.messageQueue());
    }

    @Test
    void sessionEndingReplyIsRecognised() throws EppClientException {
        String xml =
                response(
                        "<result code=\"2500\"><msg>Command failed; server closing</msg></result>");

        EppReply<Void> reply = CODEC.unmarshalSession(xml);

        assertFalse(reply.isSuccess());
        assertTrue(reply.endsSession());
        assertEquals("Command failed; server closing", reply.result().message());
    }

    @Test
    void undecodableResponseIsRejectedButItsCodesAndQueueStayReadable() {
        // A count that is not a number fails strict conversion of the whole reply.
        String xml =
                response(
                        "<result code=\"1301\"><msg>ack to dequeue</msg></result>"
                                + "<msgQ count=\"many\" id=\"4242\"><msg>Notice</msg></msgQ>");

        assertThrows(EppClientException.class, () -> CODEC.unmarshal(xml, POLL_REQUEST, GREETING));
        assertEquals(List.of(1301), RawResponseXml.resultCodes(xml));
        EppMessageQueue queue = RawResponseXml.messageQueue(xml);
        assertEquals(0, queue.count());
        assertEquals("4242", queue.messageId());
        assertEquals("Notice", queue.message());
        assertTrue(queue.hasMessages());
    }

    @Test
    void invalidResultCodeIsRejected() {
        for (String code : new String[] {"999", "3000"}) {
            String xml = response("<result code=\"" + code + "\"><msg>Bogus</msg></result>");

            EppClientException failure =
                    assertThrows(EppClientException.class, () -> CODEC.unmarshalSession(xml));
            assertEquals("Invalid EPP result code", failure.getMessage());
        }
    }

    @Test
    void responseWithoutResultIsRejected() {
        assertThrows(EppClientException.class, () -> CODEC.unmarshalSession(response("")));
    }

    @Test
    void successfulResponseMustHaveExactlyOneResult() {
        String xml = response(OK + "<result code=\"2001\"><msg>Syntax</msg></result>");

        EppClientException failure =
                assertThrows(EppClientException.class, () -> CODEC.unmarshalSession(xml));

        assertEquals("A successful EPP response must have one result", failure.getMessage());
    }

    @Test
    void severalErrorResultsAreKeptInOrder() throws EppClientException {
        String xml =
                response(
                        "<result code=\"2004\"><msg>Range</msg></result>"
                                + "<result code=\"2005\"><msg>Syntax</msg></result>");

        EppReply<Void> reply = CODEC.unmarshalSession(xml);

        assertEquals(2004, reply.result().code());
        assertEquals(List.of(2004, 2005), reply.results().stream().map(r -> r.code()).toList());
    }

    @Test
    void extendedErrorsAreDecodedWithSecretsMasked() throws EppClientException {
        String xml =
                response(
                        "<result code=\"2202\"><msg>Invalid authorization</msg>"
                                + "<value><domain:pw"
                                + " xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\">leaked</domain:pw>"
                                + "</value>"
                                + "<extValue><value><domain:name"
                                + " xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\">  bad .kz </domain:name>"
                                + "</value><reason>Name  is\n invalid</reason></extValue>"
                                + "</result>");

        EppReply<Void> reply = CODEC.unmarshalSession(xml);

        List<EppExtendedError> details = reply.result().details();
        assertEquals(2, details.size());
        assertEquals(new EppExtendedError("domain:pw", "***", ""), details.get(0));
        assertEquals(
                new EppExtendedError("domain:name", "bad .kz", "Name is invalid"), details.get(1));
        assertFalse(reply.redactedXml().contains("leaked"), reply.redactedXml());
    }

    @Test
    void domainCheckIsDecodedAndMatchedCaseInsensitively() throws EppClientException {
        DomainCheck check = COMMANDS.domainCheck().name("free.kz").name("taken.kz").build();
        String xml =
                response(
                        OK
                                + "<resData><domain:chkData"
                                + " xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\">"
                                + "<domain:cd><domain:name avail=\"1\">FREE.kz</domain:name></domain:cd>"
                                + "<domain:cd><domain:name avail=\"false\">taken.kz</domain:name>"
                                + "<domain:reason>In use</domain:reason></domain:cd>"
                                + "</domain:chkData></resData>");

        CheckResult result = CODEC.unmarshal(xml, check, GREETING).data();

        assertEquals(2, result.items().size());
        assertTrue(result.items().get(0).available());
        assertFalse(result.items().get(1).available());
        assertEquals("In use", result.items().get(1).reason());
    }

    @Test
    void checkResponseMustAnswerExactlyTheRequestedNames() {
        DomainCheck check = COMMANDS.domainCheck().name("one.kz").name("two.kz").build();
        String missing =
                response(
                        OK
                                + "<resData><domain:chkData"
                                + " xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\">"
                                + "<domain:cd><domain:name avail=\"1\">one.kz</domain:name></domain:cd>"
                                + "</domain:chkData></resData>");
        String foreign =
                missing.replace(
                        "one.kz</domain:name></domain:cd>",
                        "one.kz</domain:name>"
                                + "</domain:cd><domain:cd><domain:name avail=\"1\">three.kz</domain:name></domain:cd>");

        assertThrows(EppClientException.class, () -> CODEC.unmarshal(missing, check, GREETING));
        assertThrows(EppClientException.class, () -> CODEC.unmarshal(foreign, check, GREETING));
    }

    @Test
    void checkWithoutAvailAttributeIsRejected() {
        HostCheck check = COMMANDS.hostCheck().name("ns1.example.kz").build();
        String xml =
                response(
                        OK
                                + "<resData><host:chkData"
                                + " xmlns:host=\"urn:ietf:params:xml:ns:host-1.0\">"
                                + "<host:cd><host:name>ns1.example.kz</host:name></host:cd>"
                                + "</host:chkData></resData>");

        assertThrows(EppClientException.class, () -> CODEC.unmarshal(xml, check, GREETING));
    }

    @Test
    void domainInfoIsDecoded() throws EppClientException {
        DomainInfo info = COMMANDS.domainInfo().name("example.kz").build();
        String xml =
                response(
                        OK
                                + "<resData><domain:infData"
                                + " xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\">"
                                + "<domain:name>EXAMPLE.kz</domain:name>"
                                + "<domain:roid>D1-KZ</domain:roid>"
                                + "<domain:status s=\"ok\"/>"
                                + "<domain:registrant>reg-1</domain:registrant>"
                                + "<domain:contact type=\"admin\">adm-1</domain:contact>"
                                + "<domain:ns><domain:hostObj>ns1.example.kz</domain:hostObj>"
                                + "</domain:ns>"
                                + "<domain:clID>registrar</domain:clID>"
                                + "<domain:crDate>2020-01-02T03:04:05Z</domain:crDate>"
                                + "<domain:exDate>2027-01-02T03:04:05Z</domain:exDate>"
                                + "<domain:authInfo><domain:pw>info-secret</domain:pw></domain:authInfo>"
                                + "</domain:infData></resData>"
                                + "<extension><rgp:infData xmlns:rgp=\"urn:ietf:params:xml:ns:rgp-1.0\">"
                                + "<rgp:rgpStatus s=\"addPeriod\"/></rgp:infData></extension>");

        EppReply<DomainInfoResult> reply = CODEC.unmarshal(xml, info, GREETING);
        DomainInfoResult data = reply.data();

        assertEquals("EXAMPLE.kz", data.name());
        assertEquals("D1-KZ", data.roid());
        assertEquals(List.of("ok"), data.statuses());
        assertEquals("reg-1", data.registrant());
        assertEquals(List.of(new DomainInfoResult.Contact("admin", "adm-1")), data.contacts());
        assertEquals(List.of("ns1.example.kz"), data.nameservers());
        assertEquals("registrar", data.sponsoringClientId());
        assertEquals(Instant.parse("2020-01-02T03:04:05Z"), data.createdAt());
        assertEquals(Instant.parse("2027-01-02T03:04:05Z"), data.expiresAt());
        assertEquals(List.of("addPeriod"), data.rgpStatuses());
        assertFalse(reply.redactedXml().contains("info-secret"), reply.redactedXml());
    }

    @Test
    void contactInfoPrefersTheInternationalPostalInfo() throws EppClientException {
        var info = COMMANDS.contactInfo().id("contact-01").build();
        String xml =
                response(
                        OK
                                + "<resData><contact:infData"
                                + " xmlns:contact=\"urn:ietf:params:xml:ns:contact-1.0\">"
                                + "<contact:id>contact-01</contact:id><contact:roid>C1-KZ</contact:roid>"
                                + "<contact:status s=\"linked\"/>"
                                + "<contact:postalInfo type=\"loc\"><contact:name>Джон</contact:name>"
                                + "<contact:addr><contact:city>Алматы</contact:city>"
                                + "<contact:cc>KZ</contact:cc></contact:addr></contact:postalInfo>"
                                + "<contact:postalInfo type=\"int\"><contact:name>John</contact:name>"
                                + "<contact:addr><contact:street>1 Main</contact:street>"
                                + "<contact:city>Almaty</contact:city><contact:cc>KZ</contact:cc>"
                                + "</contact:addr></contact:postalInfo>"
                                + "<contact:voice>+7.7272000000</contact:voice>"
                                + "<contact:email>john@example.kz</contact:email>"
                                + "<contact:clID>registrar</contact:clID>"
                                + "</contact:infData></resData>");

        var data = CODEC.unmarshal(xml, info, GREETING).data();

        assertEquals("contact-01", data.id());
        assertEquals("John", data.name());
        assertEquals(List.of("1 Main"), data.streets());
        assertEquals("Almaty", data.city());
        assertEquals("+7.7272000000", data.voice());
        assertEquals("", data.fax());
        assertEquals(List.of("linked"), data.statuses());
        assertEquals("registrar", data.sponsoringClientId());
        assertNull(data.residenceDetails());
    }

    @Test
    void contactIdentifiersAreCaseSensitive() {
        var info = COMMANDS.contactInfo().id("contact-01").build();
        String xml =
                response(
                        OK
                                + "<resData><contact:infData"
                                + " xmlns:contact=\"urn:ietf:params:xml:ns:contact-1.0\">"
                                + "<contact:id>CONTACT-01</contact:id>"
                                + "</contact:infData></resData>");

        assertThrows(EppClientException.class, () -> CODEC.unmarshal(xml, info, GREETING));
    }

    @Test
    void hostInfoIsDecoded() throws EppClientException {
        var info = COMMANDS.hostInfo().name("ns1.example.kz").build();
        String xml =
                response(
                        OK
                                + "<resData><host:infData"
                                + " xmlns:host=\"urn:ietf:params:xml:ns:host-1.0\">"
                                + "<host:name>ns1.example.kz</host:name><host:roid>H1</host:roid>"
                                + "<host:status s=\"ok\"/>"
                                + "<host:addr ip=\"v4\">192.0.2.1</host:addr>"
                                + "<host:addr ip=\"v6\">2001:db8::1</host:addr>"
                                + "<host:addr>198.51.100.1</host:addr>"
                                + "<host:clID>registrar</host:clID>"
                                + "<host:crDate>2026-01-01T00:00:00Z</host:crDate>"
                                + "</host:infData></resData>");

        var data = CODEC.unmarshal(xml, info, GREETING).data();

        assertEquals("ns1.example.kz", data.name());
        assertEquals(3, data.addresses().size());
        assertEquals("v6", data.addresses().get(1).ipVersion());
        // RFC 5732: the ip attribute defaults to v4.
        assertEquals("v4", data.addresses().get(2).ipVersion());
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), data.createdAt());
    }

    @Test
    void hostInfoWithAnInvalidAddressIsRejected() {
        var info = COMMANDS.hostInfo().name("ns1.example.kz").build();
        String xml =
                response(
                        OK
                                + "<resData><host:infData"
                                + " xmlns:host=\"urn:ietf:params:xml:ns:host-1.0\">"
                                + "<host:name>ns1.example.kz</host:name>"
                                + "<host:addr ip=\"v4\">999.0.0.1</host:addr>"
                                + "</host:infData></resData>");

        assertThrows(EppClientException.class, () -> CODEC.unmarshal(xml, info, GREETING));
    }

    @Test
    void responseForAnotherObjectIsRejected() {
        DomainInfo info = COMMANDS.domainInfo().name("example.kz").build();
        String xml =
                response(
                        OK
                                + "<resData><domain:infData"
                                + " xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\">"
                                + "<domain:name>other.kz</domain:name>"
                                + "</domain:infData></resData>");

        EppClientException failure =
                assertThrows(EppClientException.class, () -> CODEC.unmarshal(xml, info, GREETING));

        assertEquals(
                "Response identifier other.kz does not match request example.kz",
                failure.getMessage());
    }

    @Test
    void domainCreateIsDecodedAndRequiresCreationDate() throws EppClientException {
        DomainCreate create =
                COMMANDS.domainCreate().name("example.kz").authInfo("auth-pass").build();
        String created =
                response(
                        OK
                                + "<resData><domain:creData"
                                + " xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\">"
                                + "<domain:name>example.kz</domain:name>"
                                + "<domain:crDate>2026-01-01T00:00:00Z</domain:crDate>"
                                + "<domain:exDate>2027-01-01T00:00:00Z</domain:exDate>"
                                + "</domain:creData></resData>");

        CreatedResult result = CODEC.unmarshal(created, create, GREETING).data();

        assertEquals("example.kz", result.id());
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), result.createdAt());
        assertEquals(Instant.parse("2027-01-01T00:00:00Z"), result.expiresAt());
        String undated = created.replace("<domain:crDate>2026-01-01T00:00:00Z</domain:crDate>", "");
        assertThrows(EppClientException.class, () -> CODEC.unmarshal(undated, create, GREETING));
        String badDate = created.replace("2026-01-01T00:00:00Z", "January");
        assertThrows(EppClientException.class, () -> CODEC.unmarshal(badDate, create, GREETING));
    }

    @Test
    void successWithoutResponseDataIsRejected() {
        DomainCreate create =
                COMMANDS.domainCreate().name("example.kz").authInfo("auth-pass").build();

        EppClientException failure =
                assertThrows(
                        EppClientException.class,
                        () -> CODEC.unmarshal(response(OK), create, GREETING));

        assertEquals("Successful response has no CreateData", failure.getMessage());
    }

    @Test
    void failedCommandCarriesNoData() throws EppClientException {
        DomainCreate create =
                COMMANDS.domainCreate().name("example.kz").authInfo("auth-pass").build();
        String xml = response("<result code=\"2302\"><msg>Object exists</msg></result>");

        EppReply<CreatedResult> reply = CODEC.unmarshal(xml, create, GREETING);

        assertFalse(reply.isSuccess());
        assertNull(reply.data());
        assertEquals("Object exists", reply.result().message());
    }

    @Test
    void commandOfAnotherProfileIsRefused() {
        Poll foreign = new Poll(TestProfile.of("v2"), false, null);

        EppClientException failure =
                assertThrows(
                        EppClientException.class,
                        () -> CODEC.unmarshal(response(OK), foreign, GREETING));

        assertEquals("Command profile v2 does not match codec 1", failure.getMessage());
    }

    @Test
    void nonResponseDocumentsAreRejected() {
        String greeting = "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><hello/></epp>";

        assertThrows(EppClientException.class, () -> CODEC.unmarshalSession(greeting));
        assertThrows(EppClientException.class, () -> CODEC.unmarshalSession("<epp/>"));
        assertThrows(EppClientException.class, () -> CODEC.unmarshalSession("garbage"));
        assertThrows(
                EppClientException.class,
                () ->
                        CODEC.unmarshalSession(
                                "<!DOCTYPE epp [<!ENTITY x \"y\">]>" + response(OK).substring(38)));
    }

    @Test
    void unknownResponseElementsAreTolerated() throws EppClientException {
        String xml = response(OK + "<futureElement xmlns=\"urn:example:future\">x</futureElement>");

        assertEquals(1000, CODEC.unmarshalSession(xml).result().code());
    }
}
