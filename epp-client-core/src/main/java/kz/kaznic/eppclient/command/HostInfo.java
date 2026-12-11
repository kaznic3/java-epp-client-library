package kz.kaznic.eppclient.command;

import static kz.kaznic.eppclient.command.CommandValidation.requireProfile;

import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.response.HostInfoResult;

/**
 * RFC 5732 host:info: reads a host's addresses, statuses, sponsoring registrar and dates.
 *
 * @param profile EPP profile used to validate and encode the command
 * @param name host name to query
 */
@EppOperation("host:info")
public record HostInfo(Profile profile, String name) implements EppCommand<HostInfoResult> {
    /**
     * Normalizes the host name.
     *
     * @throws IllegalArgumentException if the name is invalid
     * @throws NullPointerException if the profile is null
     */
    public HostInfo {
        profile = requireProfile(profile);
        name = DomainNames.normalize(name, "host name");
    }

    /** Collects the parameters of a host:info command. */
    public static final class Builder {
        private final Profile profile;
        private String name;

        /**
         * Starts an information request for a profile.
         *
         * @param profile non-null profile used to encode the request
         * @throws NullPointerException if profile is null
         */
        public Builder(Profile profile) {
            this.profile = requireProfile(profile);
        }

        /**
         * Sets the host to query.
         *
         * @param value Unicode or ASCII host name, normalized by build()
         * @return this builder
         */
        public Builder name(String value) {
            name = value;
            return this;
        }

        /**
         * Creates the validated information command.
         *
         * @return immutable host:info command
         * @throws IllegalArgumentException if the host name is invalid
         */
        public HostInfo build() {
            return new HostInfo(profile, name);
        }
    }
}
