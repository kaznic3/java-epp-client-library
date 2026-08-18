package kz.newt.eppclient;

import java.util.List;
import java.util.Optional;
import kz.newt.eppclient.response.EppResponseData;

/** Parsed EPP response with a typed payload and the original XML. */
public final class EppReply<R extends EppResponseData> {
    private final List<EppResult> results;
    private final R data;
    private final EppPollQueue pollQueue;
    private final String clientTransactionId;
    private final String serverTransactionId;
    private final String xml;

    public EppReply(
            List<EppResult> results,
            R data,
            EppPollQueue pollQueue,
            String clientTransactionId,
            String serverTransactionId,
            String xml) {
        if (results == null || results.isEmpty()) {
            throw new IllegalArgumentException("An EPP reply must contain at least one result");
        }
        this.results = List.copyOf(results);
        this.data = data;
        this.pollQueue = pollQueue;
        this.clientTransactionId = clientTransactionId == null ? "" : clientTransactionId;
        this.serverTransactionId = serverTransactionId == null ? "" : serverTransactionId;
        this.xml = xml;
    }

    public List<EppResult> results() {
        return results;
    }

    public int code() {
        return results.getFirst().code();
    }

    public String message() {
        return results.getFirst().message();
    }

    public Optional<R> data() {
        return Optional.ofNullable(data);
    }

    public Optional<EppPollQueue> pollQueue() {
        return Optional.ofNullable(pollQueue);
    }

    public String clientTransactionId() {
        return clientTransactionId;
    }

    public String serverTransactionId() {
        return serverTransactionId;
    }

    public String clTRID() {
        return clientTransactionId;
    }

    public String svTRID() {
        return serverTransactionId;
    }

    public String xml() {
        return xml;
    }

    public String redactedXml() {
        return EppXml.redactSecrets(xml);
    }

    public boolean isSuccess() {
        return results.stream().allMatch(result -> result.code() >= 1_000 && result.code() < 2_000);
    }
}
