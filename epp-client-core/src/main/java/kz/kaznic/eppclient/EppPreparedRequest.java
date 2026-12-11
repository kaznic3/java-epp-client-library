package kz.kaznic.eppclient;

import java.util.Objects;
import kz.kaznic.eppclient.command.EppCommand;

/**
 * One XML request prepared for a specific authenticated EPP session.
 *
 * @param <R> Response type expected when the prepared request is sent.
 */
public final class EppPreparedRequest<R> {
    private final EppClient owner;
    private final EppCommand<R> command;
    private final String xml;
    private boolean sent;

    EppPreparedRequest(EppClient owner, EppCommand<R> command, String xml) {
        this.owner = Objects.requireNonNull(owner, "owner");
        this.command = Objects.requireNonNull(command, "command");
        this.xml = Objects.requireNonNull(xml, "xml");
    }

    /**
     * Exact, unredacted XML that will be sent. Keep it in memory and out of logs.
     *
     * @return request XML including its client transaction identifier
     */
    public String xml() {
        return xml;
    }

    /**
     * Returns the immutable typed command for application preflight checks and response routing.
     * Reading it does not claim or send this prepared request.
     *
     * @return command whose serialized XML was fixed at preparation time
     */
    public EppCommand<R> command() {
        return command;
    }

    void claim(EppClient client) {
        if (owner != client)
            throw new IllegalArgumentException("Request belongs to another session");
        if (sent) throw new IllegalStateException("Prepared request has already been sent");
        sent = true;
    }

    /**
     * Describes the request for diagnostics without its XML, which may hold secrets.
     *
     * @return text with the operation name and a masked XML marker
     */
    @Override
    public String toString() {
        return "EppPreparedRequest[operation=" + command.operation() + ", xml=<sensitive>]";
    }
}
