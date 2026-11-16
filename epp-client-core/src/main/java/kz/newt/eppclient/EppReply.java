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
    /**
     * Copies additional results and replaces a null diagnostic XML with an empty string.
     *
     * @throws IllegalArgumentException if result is null, or a successful reply carries additional
     *     results
     */
    public EppReply {
        if (result == null) throw new IllegalArgumentException("result is required");
        redactedXml = redactedXml == null ? "" : redactedXml;
        additionalResults = additionalResults == null ? List.of() : List.copyOf(additionalResults);
        if (!additionalResults.isEmpty()
                && (result.success() || additionalResults.stream().anyMatch(EppResult::success)))
            throw new IllegalArgumentException("A successful EPP reply must have one result");
    }

    /**
     * Creates a reply with a single result.
     *
     * @param result primary EPP result
     * @param data typed response data, or null
     * @param redactedXml response XML with sensitive values masked, or null
     * @throws IllegalArgumentException if result is null
     */
    public EppReply(EppResult result, T data, String redactedXml) {
        this(result, data, redactedXml, List.of());
    }

    /**
     * Every result in wire order; result() remains the primary result.
     *
     * @return immutable list starting with the primary result
     */
    public List<EppResult> results() {
        if (additionalResults.isEmpty()) return List.of(result);
        List<EppResult> values = new ArrayList<>(additionalResults.size() + 1);
        values.add(result);
        values.addAll(additionalResults);
        return List.copyOf(values);
    }

    /**
     * Indicates whether the server closes the session with this reply (code 1500 or 25xx).
     *
     * @return true when any result ends the session
     */
    public boolean endsSession() {
        return result.endsSession() || additionalResults.stream().anyMatch(EppResult::endsSession);
    }

    /**
     * Indicates whether the primary result is a success code (1000..1999), including pending 1001.
     *
     * @return true for a successful primary result
     */
    public boolean isSuccess() {
        return result.success();
    }
}
