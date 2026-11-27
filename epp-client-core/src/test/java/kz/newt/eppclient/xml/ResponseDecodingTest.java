package kz.newt.eppclient.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import kz.newt.eppclient.EppClientException;
import kz.newt.eppclient.EppMessageQueue;
import kz.newt.eppclient.EppReply;
import kz.newt.eppclient.command.DomainDelete;
import kz.newt.eppclient.command.Poll;
import kz.newt.eppclient.profile.EppGreeting;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.EmptyResult;
import kz.newt.eppclient.response.PendingActionResult;
import kz.newt.eppclient.response.PollResult;
import org.junit.jupiter.api.Test;

/** Decoding of RFC 5730 responses by the common codec, including poll and broken replies. */
class ResponseDecodingTest {
    private static final ProfileId PROFILE = new ProfileId("test", "1");
    private static final EppGreeting GREETING =
            new EppGreeting(
                    "test",
                    Set.of("1.0"),
                    Set.of("en"),
                    Set.of(DomainWire.DOMAIN, ContactWire.CONTACT),
                    Set.of());
    private static final Poll POLL_REQUEST = new Poll(PROFILE, false, "");

    private final EppCodec codec = new AbstractEppCodec(PROFILE) {};

    /** An EPP response envelope around the given children of {@code <response>}. */
    static String response(String children) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><response>"
                + children
                + "<trID><clTRID>cl-1</clTRID><svTRID>sv-1</svTRID></trID></response></epp>";
    }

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
                            + "</domain:paTRID><domain:paDate>2026-11-01T09:59:00.0Z</domain:paDate>"
                            + "</domain:panData></resData>");

    @Test
    void pollRequestDecodesQueueStateAndPendingActionPayload() throws EppClientException {
        EppReply<PollResult> reply = codec.unmarshal(PENDING_MESSAGE, POLL_REQUEST, GREETING);

        assertEquals(1301, reply.result().code());
        PollResult poll = reply.data();
        assertEquals(5, poll.count());
        assertEquals("12345", poll.messageId());
        assertEquals("Pending action completed successfully.", poll.message());
        assertEquals(Instant.parse("2026-11-01T10:00:00Z"), poll.queuedAt());
        assertTrue(poll.rawObjectXml().contains("example.kz"));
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
    void pollMessageWithoutCountOrValidDateStaysUsable() throws EppClientException {
        String xml =
                response(
                        "<result code=\"1301\"><msg>ack to dequeue</msg></result>"
                                + "<msgQ id=\"77\"><qDate>yesterday</qDate>"
                                + "<msg>Registry notice</msg></msgQ>");

        PollResult poll = codec.unmarshal(xml, POLL_REQUEST, GREETING).data();

        assertEquals(0, poll.count());
        assertEquals("77", poll.messageId());
        assertNull(poll.queuedAt());
        assertNull(poll.data());
    }

    @Test
    void emptyQueueIsNotAnError() throws EppClientException {
        String xml = response("<result code=\"1300\"><msg>No messages</msg></result>");

        EppReply<PollResult> reply = codec.unmarshal(xml, POLL_REQUEST, GREETING);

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

        assertThrows(EppClientException.class, () -> codec.unmarshal(xml, POLL_REQUEST, GREETING));
    }

    @Test
    void queueStateOfAnyReplyIsExposed() throws EppClientException {
        DomainDelete delete = new DomainDelete.Builder(PROFILE).name("example.kz").build();
        String xml =
                response(
                        "<result code=\"1000\"><msg>Command completed successfully</msg></result>"
                                + "<msgQ count=\"2\" id=\"900\"/>");

        EppReply<EmptyResult> reply = codec.unmarshal(xml, delete, GREETING);

        assertTrue(reply.isSuccess());
        assertEquals(EmptyResult.INSTANCE, reply.data());
        assertEquals(new EppMessageQueue(2, "900", null, ""), reply.messageQueue());
    }

    @Test
    void sessionEndingReplyIsRecognised() throws EppClientException {
        String xml =
                response(
                        "<result code=\"2500\"><msg>Command failed; server closing</msg></result>");

        EppReply<Void> reply = codec.unmarshalSession(xml);

        assertFalse(reply.isSuccess());
        assertTrue(reply.endsSession());
    }

    @Test
    void undecodableResponseIsRejectedButItsCodesAndQueueStayReadable() {
        // A count that is not a number fails strict JAXB conversion of the whole reply.
        String xml =
                response(
                        "<result code=\"1301\"><msg>ack to dequeue</msg></result>"
                                + "<msgQ count=\"many\" id=\"4242\"><msg>Notice</msg></msgQ>");

        assertThrows(EppClientException.class, () -> codec.unmarshal(xml, POLL_REQUEST, GREETING));
        assertEquals(List.of(1301), RawResponseXml.resultCodes(xml));
        EppMessageQueue queue = RawResponseXml.messageQueue(xml);
        assertEquals(0, queue.count());
        assertEquals("4242", queue.messageId());
        assertEquals("Notice", queue.message());
        assertTrue(queue.hasMessages());
    }

    @Test
    void invalidResultCodeIsRejected() {
        String xml = response("<result code=\"999\"><msg>Bogus</msg></result>");

        assertThrows(EppClientException.class, () -> codec.unmarshalSession(xml));
    }

    @Test
    void rawReaderNeverThrowsOnGarbage() {
        for (String xml :
                List.of(
                        "",
                        "not xml",
                        "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><response>",
                        "<other/>")) {
            assertEquals(List.of(), RawResponseXml.resultCodes(xml));
            assertNull(RawResponseXml.messageQueue(xml));
        }
        assertEquals(List.of(), RawResponseXml.resultCodes(null));
    }
}
