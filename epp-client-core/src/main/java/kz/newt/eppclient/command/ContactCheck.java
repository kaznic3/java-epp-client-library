package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.identifiers;
import static kz.newt.eppclient.command.CommandValidation.profile;
import static kz.newt.eppclient.command.CommandValidation.required;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.CheckResult;

/**
 * Checks whether contact identifiers are available in the selected registry profile.
 *
 * @param profileId profile used to validate and encode the request
 * @param ids contact identifiers whose availability is checked
 */
@EppOperation("contact:check")
public record ContactCheck(ProfileId profileId, List<String> ids)
        implements EppCommand<CheckResult> {
    /** Validates the profile and normalizes the contact identifiers. */
    public ContactCheck {
        profileId = profile(profileId);
        ids =
                identifiers(ids, "contact IDs").stream()
                        .map(v -> CommandValidation.clientIdentifier(v, "contact ID"))
                        .toList();
    }

    /** Builder for a typed {@code contact:check} command. */
    public static final class Builder {
        private final ProfileId profileId;
        private final List<String> ids = new ArrayList<>();

        /**
         * Creates a builder for the selected EPP profile.
         *
         * @param profileId profile used to validate and encode the request
         */
        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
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
            return new ContactCheck(profileId, ids);
        }
    }
}
