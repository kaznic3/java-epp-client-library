package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.copy;
import static kz.newt.eppclient.command.CommandValidation.profile;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.CreatedResult;

/**
 * RFC 5732 host:create: registers a name server host. A host inside a domain of this registry needs
 * glue addresses; an external host is created without them.
 *
 * @param profileId EPP profile used to validate and encode the command
 * @param name fully qualified host name
 * @param addresses IPv4 and IPv6 addresses of the host; may be empty
 */
@EppOperation("host:create")
public record HostCreate(ProfileId profileId, String name, List<HostAddress> addresses)
        implements EppCommand<CreatedResult> {
    /**
     * Normalizes the host name and copies the addresses.
     *
     * @throws IllegalArgumentException if the name is invalid
     * @throws NullPointerException if the profile or an address is null
     */
    public HostCreate {
        profileId = profile(profileId);
        name = DomainNames.normalize(name, "host name");
        addresses = copy(addresses);
    }

    /** Collects the name and glue addresses of a new host. */
    public static final class Builder {
        private final ProfileId profileId;
        private String name;
        private final List<HostAddress> addresses = new ArrayList<>();

        /**
         * Starts a host creation request for a profile.
         *
         * @param profileId non-null profile used to encode the request
         * @throws NullPointerException if profileId is null
         */
        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        /**
         * Sets the host name to create.
         *
         * @param value Unicode or ASCII host name, normalized by build()
         * @return this builder
         */
        public Builder name(String value) {
            name = value;
            return this;
        }

        /**
         * Appends an IP address of the host.
         *
         * @param value address literal of the given family
         * @param version v4 or v6
         * @return this builder
         * @throws IllegalArgumentException if the address does not match its family
         */
        public Builder address(String value, String version) {
            addresses.add(new HostAddress(value, version));
            return this;
        }

        /**
         * Creates the validated host creation command.
         *
         * @return immutable host:create command
         * @throws IllegalArgumentException if the host name is invalid
         */
        public HostCreate build() {
            return new HostCreate(profileId, name, addresses);
        }
    }
}
