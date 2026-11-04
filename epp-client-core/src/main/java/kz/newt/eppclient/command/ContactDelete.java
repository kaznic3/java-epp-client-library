package kz.newt.eppclient.command;

import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.EmptyResult;

/**
 * Deletes a contact object from the registry.
 *
 * @param profileId EPP profile used to validate and encode the command
 * @param id client identifier of the contact object to delete
 */
@EppOperation("contact:delete")
public record ContactDelete(ProfileId profileId, String id) implements EppCommand<EmptyResult> {
    /** Validates the profile and contact identifier before encoding. */
    public ContactDelete {
        if (profileId == null) throw new IllegalArgumentException("profileId is required");
        id = CommandValidation.clientIdentifier(id, "contact id");
    }

    /** Builder for a typed {@code contact:delete} command. */
    public static final class Builder {
        private final ProfileId profileId;
        private String id;

        /**
         * Creates a builder for the selected EPP profile.
         *
         * @param profileId profile used to validate and encode the command
         */
        public Builder(ProfileId profileId) {
            this.profileId = profileId;
        }

        /**
         * Sets the identifier of the contact to delete.
         *
         * @param value contact identifier
         * @return this builder
         */
        public Builder id(String value) {
            id = value;
            return this;
        }

        /**
         * Creates the validated delete command.
         *
         * @return contact:delete command
         */
        public ContactDelete build() {
            return new ContactDelete(profileId, id);
        }
    }
}
