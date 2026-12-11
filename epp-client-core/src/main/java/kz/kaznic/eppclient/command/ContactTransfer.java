package kz.kaznic.eppclient.command;

import static kz.kaznic.eppclient.command.CommandValidation.optional;
import static kz.kaznic.eppclient.command.CommandValidation.requireProfile;

import java.util.Objects;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.response.TransferResult;

/**
 * Requests, approves, rejects, or cancels a contact transfer.
 *
 * @param profile EPP profile used to validate and encode the command
 * @param action transfer action to request
 * @param id client identifier of the contact object
 * @param authInfo authorization information required for a transfer request
 */
@EppOperation("contact:transfer")
public record ContactTransfer(Profile profile, TransferAction action, String id, String authInfo)
        implements EppCommand<TransferResult> {
    /** Validates the transfer action and authorization information. */
    public ContactTransfer {
        profile = requireProfile(profile);
        action = Objects.requireNonNull(action, "action");
        id = CommandValidation.clientIdentifier(id, "contact ID");
        authInfo = optional(authInfo);
        // RFC 5733 3.2.4: authInfo proves authority for op=request.
        if (action == TransferAction.REQUEST && authInfo.isBlank())
            throw new IllegalArgumentException("contact transfer request requires authInfo");
    }

    @Override
    public String toString() {
        return "ContactTransfer[profile="
                + profile.version()
                + ", action="
                + action
                + ", id="
                + id
                + ", authInfo=***]";
    }

    /** Builder for a typed {@code contact:transfer} command. */
    public static final class Builder {
        private final Profile profile;
        private TransferAction action;
        private String id, authInfo;

        /**
         * Creates a builder for the selected EPP profile.
         *
         * @param profile profile used to validate and encode the command
         */
        public Builder(Profile profile) {
            this.profile = requireProfile(profile);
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
            return new ContactTransfer(profile, action, id, authInfo);
        }
    }
}
