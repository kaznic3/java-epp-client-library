package kz.kaznic.eppclient;

import java.util.Objects;
import kz.kaznic.eppclient.xml.XmlRedactor;

/**
 * Exact XML sent and received in one exchange, with its typed reply.
 *
 * @param <R> Decoded result type associated with the wire exchange.
 */
public final class EppWireExchange<R> {
    private final String requestXml;
    private final String responseXml;
    private final EppReply<R> reply;

    EppWireExchange(String requestXml, String responseXml, EppReply<R> reply) {
        this.requestXml = Objects.requireNonNull(requestXml, "requestXml");
        this.responseXml = Objects.requireNonNull(responseXml, "responseXml");
        this.reply = Objects.requireNonNull(reply, "reply");
    }

    /**
     * Exact, unredacted request XML. Keep it in memory and out of logs.
     *
     * @return request XML as sent, unless replaced by {@link #withRedactedRequest()}
     */
    public String requestXml() {
        return requestXml;
    }

    /**
     * Exact, unredacted server response XML. Keep it in memory and out of logs.
     *
     * @return response XML as received
     */
    public String responseXml() {
        return responseXml;
    }

    /**
     * Returns the reply decoded from the response.
     *
     * @return typed reply with redacted diagnostic XML
     */
    public EppReply<R> reply() {
        return reply;
    }

    /**
     * Same exchange with credentials masked in the request, for views that must not show them.
     *
     * @return new exchange with a redacted request and the original response and reply
     */
    public EppWireExchange<R> withRedactedRequest() {
        return new EppWireExchange<>(XmlRedactor.redact(requestXml), responseXml, reply);
    }

    /**
     * Describes the exchange for diagnostics without the XML documents.
     *
     * @return text with the primary result code and masked XML markers
     */
    @Override
    public String toString() {
        return "EppWireExchange[requestXml=<sensitive>, responseXml=<sensitive>, result="
                + reply.result().code()
                + "]";
    }
}
