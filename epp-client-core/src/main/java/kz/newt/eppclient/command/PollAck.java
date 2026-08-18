package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Objects;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** Acknowledges and dequeues one EPP poll message. */
public final class PollAck implements EppCommand<EppResponses.PollAck> {
    private final EppSpecification specification;
    private final String messageId;

    public PollAck(EppSpecification specification, String messageId) {
        this.specification = Objects.requireNonNull(specification);
        this.messageId = required(messageId, "poll message ID");
    }

    @Override
    public EppSpecification specification() {
        return specification;
    }

    @Override
    public String operation() {
        return "poll:ack";
    }

    public String messageId() {
        return messageId;
    }
}
