package kz.kaznic.eppclient.response;

import java.time.Instant;

/**
 * Transfer state returned by domain:transfer or contact:transfer.
 *
 * @param id domain name or contact identifier
 * @param status transfer status, such as {@code pending}, {@code clientApproved} or {@code
 *     serverCancelled}
 * @param requestedBy identifier of the registrar that requested the transfer
 * @param requestedAt when the transfer was requested
 * @param actedBy identifier of the registrar that must act, or acted, on the request
 * @param actionDueAt deadline for the action, or when it was taken
 * @param expiresAt domain expiration after the transfer; null for a contact or when omitted
 */
public record TransferResult(
        String id,
        String status,
        String requestedBy,
        Instant requestedAt,
        String actedBy,
        Instant actionDueAt,
        Instant expiresAt) {}
