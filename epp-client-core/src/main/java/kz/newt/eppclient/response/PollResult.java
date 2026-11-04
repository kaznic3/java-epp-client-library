package kz.newt.eppclient.response;

import java.time.Instant;

/**
 * Message returned by an EPP poll operation.
 *
 * @param count Number of messages remaining in the server queue.
 * @param messageId Identifier of the queue message returned by the server.
 * @param message Text of the poll message.
 * @param queuedAt Time when the message entered the server queue.
 * @param rawObjectXml Redacted XML for an object included with the message.
 * @param data Typed result decoded from the poll message, when supported.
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
