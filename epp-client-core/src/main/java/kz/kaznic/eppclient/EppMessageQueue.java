package kz.kaznic.eppclient;

import java.time.Instant;

/**
 * RFC 5730 {@code <msgQ>} state attached to a response. The server may report it in the reply to
 * any command, including login, whenever the registrar has queued messages.
 *
 * @param count number of queued messages; 0 when the server omitted or garbled the attribute
 * @param messageId identifier of the message at the head of the queue; empty when absent
 * @param queuedAt enqueue time of that message; null when absent or not a valid timestamp
 * @param message message text; empty when absent (only poll req replies carry it)
 */
public record EppMessageQueue(int count, String messageId, Instant queuedAt, String message) {
    /** Clamps a negative count to 0 and replaces null texts with empty strings. */
    public EppMessageQueue {
        count = Math.max(0, count);
        messageId = messageId == null ? "" : messageId.trim();
        message = message == null ? "" : message.trim();
    }

    /**
     * Indicates whether the server reports at least one waiting message.
     *
     * @return true when the count is positive or a head message ID is present
     */
    public boolean hasMessages() {
        return count > 0 || !messageId.isEmpty();
    }
}
