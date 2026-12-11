package kz.kaznic.eppclient.response;

import java.time.Instant;

/**
 * Result of a pending domain action reported by the registry.
 *
 * @param name Object name affected by the pending action.
 * @param success Whether the pending action completed successfully.
 * @param clientTransactionId Client transaction identifier associated with the action.
 * @param serverTransactionId Server transaction identifier associated with the action.
 * @param actedAt Time when the action was completed.
 */
public record PendingActionResult(
        String name,
        boolean success,
        String clientTransactionId,
        String serverTransactionId,
        Instant actedAt) {}
