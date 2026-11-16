package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.profile;

import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.EmptyResult;

/**
 * RFC 5732 host:delete: removes a host. The registry refuses while a domain still uses it as a name
 * server.
 *
 * @param profileId EPP profile used to validate and encode the command
 * @param name host name to delete
 */
@EppOperation("host:delete")
public record HostDelete(ProfileId profileId, String name) implements EppCommand<EmptyResult> {
    /**
     * Normalizes the host name.
     *
     * @throws IllegalArgumentException if the name is invalid
     * @throws NullPointerException if the profile is null
     */
    public HostDelete {
        profileId = profile(profileId);
        name = DomainNames.normalize(name, "host name");
    }

    /** Collects the parameters of a host:delete command. */
    public static final class Builder {
        private final ProfileId profileId;
        private String name;

        /**
         * Starts a deletion request for a profile.
         *
         * @param profileId non-null profile used to encode the request
         * @throws NullPointerException if profileId is null
         */
        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        /**
         * Sets the host to delete.
         *
         * @param value Unicode or ASCII host name, normalized by build()
         * @return this builder
         */
        public Builder name(String value) {
            name = value;
            return this;
        }

        /**
         * Creates the validated deletion command.
         *
         * @return immutable host:delete command
         * @throws IllegalArgumentException if the host name is invalid
         */
        public HostDelete build() {
            return new HostDelete(profileId, name);
        }
    }
}
