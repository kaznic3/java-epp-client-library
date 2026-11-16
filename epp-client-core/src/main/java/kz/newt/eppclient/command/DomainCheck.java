package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.identifiers;
import static kz.newt.eppclient.command.CommandValidation.profile;
import static kz.newt.eppclient.command.CommandValidation.required;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.CheckResult;

/**
 * RFC 5731 domain:check: asks whether the registry would accept each name for registration. A
 * Unicode name is sent as its A-label.
 *
 * @param profileId EPP profile used to validate and encode the command
 * @param names domain names to check; at least one
 */
@EppOperation("domain:check")
public record DomainCheck(ProfileId profileId, List<String> names)
        implements EppCommand<CheckResult> {
    /**
     * Copies the nonempty name list and normalizes each name to its ASCII domain form.
     *
     * @throws IllegalArgumentException if the list is empty or a name is invalid
     * @throws NullPointerException if the profile or a list element is null
     */
    public DomainCheck {
        profileId = profile(profileId);
        names =
                identifiers(names, "domain names").stream()
                        .map(v -> DomainNames.normalize(v, "domain name"))
                        .toList();
    }

    /** Collects domain names for one availability request. */
    public static final class Builder {
        private final ProfileId profileId;
        private final List<String> names = new ArrayList<>();

        /**
         * Starts a check request for a profile.
         *
         * @param profileId non-null profile used to encode the request
         * @throws NullPointerException if profileId is null
         */
        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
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
            return new DomainCheck(profileId, names);
        }
    }
}
