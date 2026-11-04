package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.optional;
import static kz.newt.eppclient.command.CommandValidation.profile;

import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.PollResult;

/**
 * RFC 5730 poll: {@code op="req"} reads the oldest queued service message, {@code op="ack"} removes
 * a read message from the queue so the next one becomes available.
 *
 * @param profileId EPP profile used to validate and encode the command
 * @param acknowledge true to acknowledge {@code messageId}, false to request the next message
 * @param messageId identifier of the message to acknowledge; empty for a request
 */
@EppOperation("session:poll")
public record Poll(ProfileId profileId, boolean acknowledge, String messageId)
        implements EppCommand<PollResult> {
    public Poll {
        profileId = profile(profileId);
        messageId = optional(messageId);
        if (acknowledge && messageId.isBlank())
            throw new IllegalArgumentException("poll acknowledgement requires message ID");
        if (!acknowledge && !messageId.isBlank())
            throw new IllegalArgumentException("poll request cannot include message ID");
    }

    public static final class Builder {
        private final ProfileId profileId;
        private boolean acknowledge;
        private String messageId;

        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        public Builder request() {
            acknowledge = false;
            messageId = null;
            return this;
        }

        public Builder acknowledge(String id) {
            acknowledge = true;
            messageId = id;
            return this;
        }

        public Poll build() {
            return new Poll(profileId, acknowledge, messageId);
        }
    }
}
