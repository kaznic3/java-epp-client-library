package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.identifiers;
import static kz.newt.eppclient.command.CommandValidation.profile;
import static kz.newt.eppclient.command.CommandValidation.required;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.CheckResult;

/**
 * RFC 5732 host:check: asks whether each host name can be created in the registry.
 *
 * @param profileId EPP profile used to validate and encode the command
 * @param names host names to check; at least one
 */
@EppOperation("host:check")
public record HostCheck(ProfileId profileId, List<String> names)
        implements EppCommand<CheckResult> {
    /**
     * Copies the nonempty name list and normalizes each name to its ASCII form.
     *
     * @throws IllegalArgumentException if the list is empty or a name is invalid
     * @throws NullPointerException if the profile is null
     */
    public HostCheck {
        profileId = profile(profileId);
        names =
                identifiers(names, "host names").stream()
                        .map(v -> DomainNames.normalize(v, "host name"))
                        .toList();
    }

    /** Collects host names for one availability request. */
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
         * Appends a host name; normalization is performed by build().
         *
         * @param value nonblank Unicode or ASCII host name
         * @return this builder
         * @throws IllegalArgumentException if value is null or blank
         */
        public Builder name(String value) {
            names.add(required(value, "host name"));
            return this;
        }

        /**
         * Creates a request containing a snapshot of the collected names.
         *
         * @return validated host availability request
         * @throws IllegalArgumentException if no names were added or a name is invalid
         */
        public HostCheck build() {
            return new HostCheck(profileId, names);
        }
    }
}
