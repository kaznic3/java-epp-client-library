package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.optional;
import static kz.newt.eppclient.command.CommandValidation.profile;

import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.PollResult;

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
