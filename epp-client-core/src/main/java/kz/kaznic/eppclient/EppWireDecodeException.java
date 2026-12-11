package kz.kaznic.eppclient;

import java.io.IOException;
import java.util.Objects;
import kz.kaznic.eppclient.xml.RawResponseXml;
import kz.kaznic.eppclient.xml.XmlRedactor;

/**
 * A server response arrived but could not be decoded. XML is available for the local UI only. The
 * frame was read completely, so {@link EppClient} keeps the session open unless the response ends
 * it (1500 or 25xx) or the failed command was login; check {@link EppClient#state()}.
 */
public final class EppWireDecodeException extends IOException {
    /** Request XML, unredacted except for login; serialized only together with the exception. */
    private final String requestXml;

    /** Unredacted response XML; serialized only together with the exception. */
    private final String responseXml;

    EppWireDecodeException(String requestXml, String responseXml, Throwable cause) {
        super(message(cause), cause);
        this.requestXml = Objects.requireNonNull(requestXml, "requestXml");
        this.responseXml = Objects.requireNonNull(responseXml, "responseXml");
    }

    private static String message(Throwable cause) {
        String reason = cause == null ? null : cause.getMessage();
        return reason == null || reason.isBlank()
                ? "Cannot decode EPP response"
                : "Cannot decode EPP response: " + reason;
    }

    /**
     * Exact, unredacted request XML. Keep it in memory and out of logs. The one exception is a
     * failed login: its current and new passwords are masked as {@code ***}.
     *
     * @return request XML that produced the undecodable response
     */
    public String requestXml() {
        return requestXml;
    }

    /**
     * Exact, unredacted server response XML. Keep it in memory and out of logs.
     *
     * @return response XML that could not be decoded
     */
    public String responseXml() {
        return responseXml;
    }

    /**
     * Message queue state read leniently from the raw response. For a poll req whose payload or
     * queue data failed strict decoding it still gives the message ID needed for poll ack.
     *
     * @return queue state, or null when the response has no readable {@code <msgQ>}
     */
    public EppMessageQueue messageQueue() {
        return RawResponseXml.messageQueue(responseXml);
    }

    /**
     * Same failure with credentials masked in the request, for a login whose XML carries the
     * current and new passwords. Message, cause, stack trace and suppressed exceptions are kept.
     */
    EppWireDecodeException withRedactedRequest() {
        EppWireDecodeException redacted =
                new EppWireDecodeException(XmlRedactor.redact(requestXml), responseXml, getCause());
        redacted.setStackTrace(getStackTrace());
        for (Throwable suppressed : getSuppressed()) redacted.addSuppressed(suppressed);
        return redacted;
    }
}
