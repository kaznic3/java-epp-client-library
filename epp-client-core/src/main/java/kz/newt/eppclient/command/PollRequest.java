package kz.newt.eppclient.command;

import java.util.Objects;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** Requests the first message from the server poll queue. */
public final class PollRequest implements EppCommand<EppResponses.Poll> {
    private final EppSpecification specification;

    public PollRequest(EppSpecification specification) {
        this.specification = Objects.requireNonNull(specification);
    }

    @Override
    public EppSpecification specification() {
        return specification;
    }

    @Override
    public String operation() {
        return "poll:req";
    }
}
