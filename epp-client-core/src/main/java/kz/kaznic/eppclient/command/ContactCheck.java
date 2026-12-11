package kz.kaznic.eppclient.command;

import static kz.kaznic.eppclient.command.CommandValidation.identifiers;
import static kz.kaznic.eppclient.command.CommandValidation.requireProfile;
import static kz.kaznic.eppclient.command.CommandValidation.required;

import java.util.ArrayList;
import java.util.List;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.response.CheckResult;

/**
 * Checks whether contact identifiers are available in the selected registry profile.
 *
 * @param profile profile used to validate and encode the request
 * @param ids contact identifiers whose availability is checked
 */
@EppOperation("contact:check")
public record ContactCheck(Profile profile, List<String> ids) implements EppCommand<CheckResult> {
    /** Validates the profile and normalizes the contact identifiers. */
    public ContactCheck {
        profile = requireProfile(profile);
        ids =
                identifiers(ids, "contact IDs").stream()
                        .map(v -> CommandValidation.clientIdentifier(v, "contact ID"))
                        .toList();
    }

    /** Builder for a typed {@code contact:check} command. */
    public static final class Builder {
        private final Profile profile;
        private final List<String> ids = new ArrayList<>();

        /**
         * Creates a builder for the selected EPP profile.
         *
         * @param profile profile used to validate and encode the request
         */
        public Builder(Profile profile) {
            this.profile = requireProfile(profile);
        }

        /**
         * Adds a contact identifier to the availability check.
         *
         * @param value contact identifier to check
         * @return this builder
         */
        public Builder id(String value) {
            ids.add(required(value, "contact ID"));
            return this;
        }

        /**
         * Creates the validated contact check command.
         *
         * @return command containing the configured identifiers
         */
        public ContactCheck build() {
            return new ContactCheck(profile, ids);
        }
    }
}
