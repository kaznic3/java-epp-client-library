package kz.kaznic.eppclient.command;

import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.response.ContactInfoResult;

/**
 * Queries contact information from the registry.
 *
 * @param profile EPP profile used to validate and encode the command
 * @param id client identifier of the contact object to query
 * @param authInfo whether to request protected contact information
 */
@EppOperation("contact:info")
public record ContactInfo(Profile profile, String id, String authInfo)
        implements EppCommand<ContactInfoResult> {
    /** Validates and normalizes the contact information request. */
    public ContactInfo {
        if (profile == null) throw new IllegalArgumentException("profile is required");
        id = CommandValidation.clientIdentifier(id, "contact id");
        authInfo = authInfo == null ? "" : authInfo;
    }

    @Override
    public String toString() {
        return "ContactInfo[profile=" + profile.version() + ", id=" + id + ", authInfo=***]";
    }

    /** Builder for a typed {@code contact:info} command. */
    public static final class Builder {
        private final Profile profile;
        private String id;
        private String authInfo;

        /**
         * Creates a builder for the selected EPP profile.
         *
         * @param profile profile used to validate and encode the command
         */
        public Builder(Profile profile) {
            this.profile = profile;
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
            return new ContactInfo(profile, id, authInfo);
        }
    }
}
