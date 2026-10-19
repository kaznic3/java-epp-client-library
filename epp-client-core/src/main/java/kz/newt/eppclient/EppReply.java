package kz.newt.eppclient;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Typed response with redacted diagnostic XML only. */
public record EppReply<T>(
        EppResult result, T data, String redactedXml, List<EppResult> additionalResults) {
    public EppReply {
        if (result == null) throw new IllegalArgumentException("result is required");
        redactedXml = redactedXml == null ? "" : redactedXml;
        additionalResults = additionalResults == null ? List.of() : List.copyOf(additionalResults);
        if (!additionalResults.isEmpty()
                && (result.success() || additionalResults.stream().anyMatch(EppResult::success)))
            throw new IllegalArgumentException("A successful EPP reply must have one result");
    }

    public EppReply(EppResult result, T data, String redactedXml) {
        this(result, data, redactedXml, List.of());
    }

    /** Every result in wire order; result() remains the primary result. */
    public List<EppResult> results() {
        if (additionalResults.isEmpty()) return List.of(result);
        List<EppResult> values = new ArrayList<>(additionalResults.size() + 1);
        values.add(result);
        values.addAll(additionalResults);
        return List.copyOf(values);
    }

    public boolean endsSession() {
        return result.endsSession() || additionalResults.stream().anyMatch(EppResult::endsSession);
    }

    public boolean isSuccess() {
        return result.success();
    }

    public Optional<T> dataOptional() {
        return Optional.ofNullable(data);
    }
}
