package kz.kaznic.eppclient.command;

import static kz.kaznic.eppclient.command.CommandValidation.identifiers;
import static kz.kaznic.eppclient.command.CommandValidation.requireProfile;
import static kz.kaznic.eppclient.command.CommandValidation.required;

import java.util.ArrayList;
import java.util.List;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.response.CheckResult;

/**
 * RFC 5731 domain:check: asks whether the registry would accept each name for registration. A
 * Unicode name is sent as its A-label.
 *
 * @param profile EPP profile used to validate and encode the command
 * @param names domain names to check; at least one
 */
@EppOperation("domain:check")
public record DomainCheck(Profile profile, List<String> names) implements EppCommand<CheckResult> {
    /**
     * Copies the nonempty name list and normalizes each name to its ASCII domain form.
     *
     * @throws IllegalArgumentException if the list is empty or a name is invalid
     * @throws NullPointerException if the profile or a list element is null
     */
    public DomainCheck {
        profile = requireProfile(profile);
        names =
                identifiers(names, "domain names").stream()
                        .map(v -> DomainNames.normalize(v, "domain name"))
                        .toList();
    }

    /** Collects domain names for one availability request. */
    public static final class Builder {
        private final Profile profile;
        private final List<String> names = new ArrayList<>();

        /**
         * Starts a check request for a profile.
         *
         * @param profile non-null profile used to encode the request
         * @throws NullPointerException if profile is null
         */
        public Builder(Profile profile) {
            this.profile = requireProfile(profile);
        }

        /**
         * Appends a name; domain normalization is performed by build().
         *
         * @param value nonblank Unicode or ASCII domain name
         * @return this builder
         * @throws IllegalArgumentException if value is null or blank
         */
        public Builder name(String value) {
            names.add(required(value, "domain name"));
            return this;
        }

        /**
         * Creates a request containing an independent snapshot of the collected names.
         *
         * @return validated domain availability request
         * @throws IllegalArgumentException if no names were added or a domain name is invalid
         */
        public DomainCheck build() {
            return new DomainCheck(profile, names);
        }
    }
}
