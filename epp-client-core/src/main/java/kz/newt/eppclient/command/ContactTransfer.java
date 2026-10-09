package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.optional;
import static kz.newt.eppclient.command.CommandValidation.profile;

import java.util.Objects;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.TransferResult;

@EppOperation("contact:transfer")
public record ContactTransfer(
        ProfileId profileId, TransferAction action, String id, String authInfo)
        implements EppCommand<TransferResult> {
    public ContactTransfer {
        profileId = profile(profileId);
        action = Objects.requireNonNull(action, "action");
        id = CommandValidation.clientIdentifier(id, "contact ID");
        authInfo = optional(authInfo);
        // RFC 5733 3.2.4: authInfo proves authority for op=request.
        if (action == TransferAction.REQUEST && authInfo.isBlank())
            throw new IllegalArgumentException("contact transfer request requires authInfo");
    }

    @Override
    public String toString() {
        return "ContactTransfer[profileId="
                + profileId
                + ", action="
                + action
                + ", id="
                + id
                + ", authInfo=***]";
    }

    public static final class Builder {
        private final ProfileId profileId;
        private TransferAction action;
        private String id, authInfo;

        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        public Builder action(TransferAction value) {
            action = value;
            return this;
        }

        public Builder id(String value) {
            id = value;
            return this;
        }

        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        public ContactTransfer build() {
            return new ContactTransfer(profileId, action, id, authInfo);
        }
    }
}
