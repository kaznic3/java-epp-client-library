package kz.newt.eppclient.response;

import java.time.Instant;

/** RFC 5731 3.3 domain:panData: the outcome of an action the server had left pending. */
public record PendingActionResult(
        String name,
        boolean success,
        String clientTransactionId,
        String serverTransactionId,
        Instant actedAt) {}
