package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.optional;
import static kz.newt.eppclient.command.CommandValidation.profile;

import java.util.Objects;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.TransferResult;

/**
 * Requests, approves, rejects, or cancels a contact transfer.
 *
 * @param profileId EPP profile used to validate and encode the command
 * @param action transfer action to request
 * @param id client identifier of the contact object
 * @param authInfo authorization information required for a transfer request
 */
@EppOperation("contact:transfer")
public record ContactTransfer(
        ProfileId profileId, TransferAction action, String id, String authInfo)
        implements EppCommand<TransferResult> {
    /** Validates the transfer action and authorization information. */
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

    /** Builder for a typed {@code contact:transfer} command. */
    public static final class Builder {
        private final ProfileId profileId;
        private TransferAction action;
        private String id, authInfo;

        /**
         * Creates a builder for the selected EPP profile.
         *
         * @param profileId profile used to validate and encode the command
         */
        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        /**
         * Sets the requested transfer action.
         *
         * @param value transfer action
         * @return this builder
         */
        public Builder action(TransferAction value) {
            action = value;
            return this;
        }

        /**
         * Sets the contact identifier for the transfer.
         *
         * @param value contact identifier
         * @return this builder
         */
        public Builder id(String value) {
            id = value;
            return this;
        }

        /**
         * Sets authorization information for a transfer request.
         *
         * @param value contact authorization information
         * @return this builder
         */
        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        /**
         * Creates the validated contact transfer command.
         *
         * @return contact:transfer command
         */
        public ContactTransfer build() {
            return new ContactTransfer(profileId, action, id, authInfo);
        }
    }
}
