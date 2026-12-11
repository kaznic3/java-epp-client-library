package kz.kaznic.eppclient.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Instant;
import java.util.List;
import kz.kaznic.eppclient.EppMessageQueue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The lenient reader used after strict decoding failed must never throw. */
class RawResponseXmlTest {
    @ParameterizedTest
    @NullSource
    @ValueSource(
            strings = {
                "",
                "   ",
                "not xml",
                "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><response>",
                "<other/>",
                "<epp><response><result code=\"1000\"/></response></epp>",
                "<!DOCTYPE epp [<!ENTITY x \"y\">]><epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"/>",
                "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><greeting/></epp>"
            })
    void rawReaderNeverThrowsOnGarbage(String xml) {
        assertEquals(List.of(), RawResponseXml.resultCodes(xml));
        assertNull(RawResponseXml.messageQueue(xml));
    }

    @Test
    void garbledCodesAreSkippedAndOthersKept() {
        String xml =
                ResponseDecodingTest.response(
                        "<result code=\"abc\"/><result code=\" 2400 \"/><result/>"
                                + "<result code=\"2500\"/>");

        assertEquals(List.of(2400, 2500), RawResponseXml.resultCodes(xml));
    }

    @Test
    void messageQueueIsReadLeniently() {
        String xml =
                ResponseDecodingTest.response(
                        "<result code=\"1301\"/><msgQ count=\" 3 \" id=\" m-1 \">"
                                + "<qDate>2026-11-01T10:00:00Z</qDate><msg> Hello </msg></msgQ>");

        EppMessageQueue queue = RawResponseXml.messageQueue(xml);

        assertEquals(
                new EppMessageQueue(3, "m-1", Instant.parse("2026-11-01T10:00:00Z"), "Hello"),
                queue);
    }

    @Test
    void responseWithoutQueueHasNone() {
        assertNull(
                RawResponseXml.messageQueue(
                        ResponseDecodingTest.response("<result code=\"1000\"/>")));
    }

    @Test
    void negativeCountIsClampedAndEmptyQueueHasNoMessages() {
        EppMessageQueue queue = new EppMessageQueue(-4, null, null, null);

        assertEquals(0, queue.count());
        assertEquals("", queue.messageId());
        assertEquals("", queue.message());
        assertFalse(queue.hasMessages());
    }
}
