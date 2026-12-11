package kz.kaznic.eppclient.command;

import static kz.kaznic.eppclient.command.CommandValidation.optional;
import static kz.kaznic.eppclient.command.CommandValidation.requireProfile;

import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.response.PollResult;

/**
 * RFC 5730 poll: {@code op="req"} reads the oldest queued service message, {@code op="ack"} removes
 * a read message from the queue so the next one becomes available.
 *
 * @param profile EPP profile used to validate and encode the command
 * @param acknowledge true to acknowledge {@code messageId}, false to request the next message
 * @param messageId identifier of the message to acknowledge; empty for a request
 */
@EppOperation("session:poll")
public record Poll(Profile profile, boolean acknowledge, String messageId)
        implements EppCommand<PollResult> {
    /**
     * Trims the message identifier and checks it against the operation.
     *
     * @throws IllegalArgumentException if an acknowledgement has no message identifier, or a
     *     request has one
     * @throws NullPointerException if the profile is null
     */
    public Poll {
        profile = requireProfile(profile);
        messageId = optional(messageId);
        if (acknowledge && messageId.isBlank())
            throw new IllegalArgumentException("poll acknowledgement requires message ID");
        if (!acknowledge && !messageId.isBlank())
            throw new IllegalArgumentException("poll request cannot include message ID");
    }

    /** Builds a poll request by default; {@link #acknowledge(String)} switches to ack. */
    public static final class Builder {
        private final Profile profile;
        private boolean acknowledge;
        private String messageId;

        /**
         * Starts a poll command for a profile.
         *
         * @param profile non-null profile used to encode the command
         * @throws NullPointerException if profile is null
         */
        public Builder(Profile profile) {
            this.profile = requireProfile(profile);
        }

        /**
         * Selects op=req, reading the oldest queued message, and clears any message identifier.
         *
         * @return this builder
         */
        public Builder request() {
            acknowledge = false;
            messageId = null;
            return this;
        }

        /**
         * Selects op=ack for a message that has been read.
         *
         * @param id identifier of the message to remove from the queue
         * @return this builder
         */
        public Builder acknowledge(String id) {
            acknowledge = true;
            messageId = id;
            return this;
        }

        /**
         * Creates the validated poll command.
         *
         * @return immutable poll command
         * @throws IllegalArgumentException if an acknowledgement has no message identifier
         */
        public Poll build() {
            return new Poll(profile, acknowledge, messageId);
        }
    }
}
