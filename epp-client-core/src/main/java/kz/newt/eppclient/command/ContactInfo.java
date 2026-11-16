package kz.newt.eppclient.command;

import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.ContactInfoResult;

/**
 * Queries contact information from the registry.
 *
 * @param profileId EPP profile used to validate and encode the command
 * @param id client identifier of the contact object to query
 * @param authInfo whether to request protected contact information
 */
@EppOperation("contact:info")
public record ContactInfo(ProfileId profileId, String id, String authInfo)
        implements EppCommand<ContactInfoResult> {
    /** Validates and normalizes the contact information request. */
    public ContactInfo {
        if (profileId == null) throw new IllegalArgumentException("profileId is required");
        id = CommandValidation.clientIdentifier(id, "contact id");
        authInfo = authInfo == null ? "" : authInfo;
    }

    @Override
    public String toString() {
        return "ContactInfo[profileId=" + profileId + ", id=" + id + ", authInfo=***]";
    }

    /** Builder for a typed {@code contact:info} command. */
    public static final class Builder {
        private final ProfileId profileId;
        private String id;
        private String authInfo;

        /**
         * Creates a builder for the selected EPP profile.
         *
         * @param profileId profile used to validate and encode the command
         */
        public Builder(ProfileId profileId) {
            this.profileId = profileId;
        }

        /**
         * Sets the contact identifier to query.
         *
         * @param value contact identifier
         * @return this builder
         */
        public Builder id(String value) {
            id = value;
            return this;
        }

        /**
         * Sets the authorization information used to request protected details.
         *
         * @param value contact authorization information
         * @return this builder
         */
        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        /**
         * Creates the validated contact information command.
         *
         * @return contact:info command
         */
        public ContactInfo build() {
            return new ContactInfo(profileId, id, authInfo);
        }
    }
}
