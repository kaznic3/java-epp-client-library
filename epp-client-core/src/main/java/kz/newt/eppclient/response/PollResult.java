package kz.newt.eppclient.response;

import java.time.Instant;

/**
 * One poll message. {@code data} is the typed object payload when the codec recognizes it: {@link
 * TransferResult} for a transfer notice, {@link PendingActionResult} for an RFC 5731 panData, or a
 * profile-defined type for registry notices; it is null otherwise, and {@code rawObjectXml} always
 * carries the redacted payload.
 */
public record PollResult(
        int count,
        String messageId,
        String message,
        Instant queuedAt,
        String rawObjectXml,
        Object data) {
    public PollResult(
            int count, String messageId, String message, Instant queuedAt, String rawObjectXml) {
        this(count, messageId, message, queuedAt, rawObjectXml, null);
    }
}
