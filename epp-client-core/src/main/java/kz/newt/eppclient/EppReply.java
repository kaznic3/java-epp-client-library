package kz.newt.eppclient;

import java.util.ArrayList;
import java.util.List;

/**
 * Typed response with redacted diagnostic XML only.
 *
 * @param result Primary EPP result in the response.
 * @param data Typed data decoded from the response, when available.
 * @param redactedXml Response XML with sensitive values redacted for diagnostics.
 * @param additionalResults Additional EPP results in wire order.
 * @param <T> Java type used for the decoded response data.
 */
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
}
