package kz.kaznic.eppclient.command;

import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.response.EmptyResult;

/**
 * Deletes a contact object from the registry.
 *
 * @param profile EPP profile used to validate and encode the command
 * @param id client identifier of the contact object to delete
 */
@EppOperation("contact:delete")
public record ContactDelete(Profile profile, String id) implements EppCommand<EmptyResult> {
    /** Validates the profile and contact identifier before encoding. */
    public ContactDelete {
        if (profile == null) throw new IllegalArgumentException("profile is required");
        id = CommandValidation.clientIdentifier(id, "contact id");
    }

    /** Builder for a typed {@code contact:delete} command. */
    public static final class Builder {
        private final Profile profile;
        private String id;

        /**
         * Creates a builder for the selected EPP profile.
         *
         * @param profile profile used to validate and encode the command
         */
        public Builder(Profile profile) {
            this.profile = profile;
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
            return new ContactDelete(profile, id);
        }
    }
}
