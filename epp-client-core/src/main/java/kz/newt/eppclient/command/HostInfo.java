package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.profile;

import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.HostInfoResult;

/**
 * RFC 5732 host:info: reads a host's addresses, statuses, sponsoring registrar and dates.
 *
 * @param profileId EPP profile used to validate and encode the command
 * @param name host name to query
 */
@EppOperation("host:info")
public record HostInfo(ProfileId profileId, String name) implements EppCommand<HostInfoResult> {
    /**
     * Normalizes the host name.
     *
     * @throws IllegalArgumentException if the name is invalid
     * @throws NullPointerException if the profile is null
     */
    public HostInfo {
        profileId = profile(profileId);
        name = DomainNames.normalize(name, "host name");
    }

    /** Collects the parameters of a host:info command. */
    public static final class Builder {
        private final ProfileId profileId;
        private String name;

        /**
         * Starts an information request for a profile.
         *
         * @param profileId non-null profile used to encode the request
         * @throws NullPointerException if profileId is null
         */
        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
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
            return new HostInfo(profileId, name);
        }
    }
}
