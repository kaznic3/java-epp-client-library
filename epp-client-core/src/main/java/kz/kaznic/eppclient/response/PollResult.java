package kz.kaznic.eppclient.response;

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
    /**
     * Creates a result without decoded message data.
     *
     * @param count number of messages remaining in the queue
     * @param messageId identifier of the returned message
     * @param message text of the message
     * @param queuedAt enqueue time, or null
     * @param rawObjectXml redacted XML of the object carried by the message
     */
    public PollResult(
            int count, String messageId, String message, Instant queuedAt, String rawObjectXml) {
        this(count, messageId, message, queuedAt, rawObjectXml, null);
    }
}
