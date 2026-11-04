package kz.newt.eppclient;

import java.util.Objects;
import kz.newt.eppclient.xml.XmlRedactor;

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

    /** Exact, unredacted request XML. Keep it in memory and out of logs. */
    public String requestXml() {
        return requestXml;
    }

    /** Exact, unredacted server response XML. Keep it in memory and out of logs. */
    public String responseXml() {
        return responseXml;
    }

    public EppReply<R> reply() {
        return reply;
    }

    /** Same exchange with credentials masked in the request, for views that must not show them. */
    public EppWireExchange<R> withRedactedRequest() {
        return new EppWireExchange<>(XmlRedactor.redact(requestXml), responseXml, reply);
    }

    @Override
    public String toString() {
        return "EppWireExchange[requestXml=<sensitive>, responseXml=<sensitive>, result="
                + reply.result().code()
                + "]";
    }
}
