package kz.kaznic.eppclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RFC 5730 result code classes and the reply invariants built on them. */
class EppResultTest {
    @ParameterizedTest
    @CsvSource({
        "1000, true, false",
        "1001, true, false",
        "1300, true, false",
        "1301, true, false",
        "1500, true, true",
        "1999, true, false",
        "2000, false, false",
        "2201, false, false",
        "2400, false, false",
        "2499, false, false",
        "2500, false, true",
        "2501, false, true",
        "2502, false, true",
        "2599, false, true",
        "2600, false, false",
        "2999, false, false",
        "999, false, false",
        "3000, false, false"
    })
    void codeClassesDecideSuccessAndSessionEnd(int code, boolean success, boolean ends) {
        EppResult result = new EppResult(code, "m");

        assertEquals(success, result.success(), "success of " + code);
        assertEquals(ends, result.endsSession(), "endsSession of " + code);
    }

    @Test
    void nullMessageAndDetailsBecomeEmpty() {
        EppResult result = new EppResult(1000, null, null);

        assertEquals("", result.message());
        assertEquals(List.of(), result.details());
    }

    @Test
    void extendedErrorFieldsAreNeverNull() {
        assertEquals(new EppExtendedError("", "", ""), new EppExtendedError(null, null, null));
    }

    @Test
    void replyListsEveryResultAndDetectsASessionEndAmongThem() {
        EppReply<Void> reply =
                new EppReply<>(
                        new EppResult(2400, "failed"),
                        null,
                        null,
                        List.of(new EppResult(2502, "closing")));

        assertEquals(List.of(2400, 2502), reply.results().stream().map(EppResult::code).toList());
        assertTrue(reply.endsSession());
        assertFalse(reply.isSuccess());
        assertEquals("", reply.redactedXml());
    }

    @Test
    void successfulReplyCannotCarryAdditionalResults() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new EppReply<>(
                                new EppResult(1000, ""),
                                null,
                                "",
                                List.of(new EppResult(2001, ""))));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new EppReply<>(
                                new EppResult(2001, ""),
                                null,
                                "",
                                List.of(new EppResult(1000, ""))));
    }

    @Test
    void replyRequiresAResult() {
        assertThrows(IllegalArgumentException.class, () -> new EppReply<>(null, null, ""));
    }

    @Test
    void singleSuccessfulReplyDoesNotEndTheSession() {
        EppReply<String> reply = new EppReply<>(new EppResult(1000, "ok"), "data", "<x/>");

        assertTrue(reply.isSuccess());
        assertFalse(reply.endsSession());
        assertEquals(List.of(reply.result()), reply.results());
        assertEquals("data", reply.data());
    }
}
