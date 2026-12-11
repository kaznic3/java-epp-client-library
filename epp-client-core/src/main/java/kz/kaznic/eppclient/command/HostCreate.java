package kz.kaznic.eppclient.command;

import static kz.kaznic.eppclient.command.CommandValidation.copy;
import static kz.kaznic.eppclient.command.CommandValidation.requireProfile;

import java.util.ArrayList;
import java.util.List;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.response.CreatedResult;

/**
 * RFC 5732 host:create: registers a name server host. A host inside a domain of this registry needs
 * glue addresses; an external host is created without them.
 *
 * @param profile EPP profile used to validate and encode the command
 * @param name fully qualified host name
 * @param addresses IPv4 and IPv6 addresses of the host; may be empty
 */
@EppOperation("host:create")
public record HostCreate(Profile profile, String name, List<HostAddress> addresses)
        implements EppCommand<CreatedResult> {
    /**
     * Normalizes the host name and copies the addresses.
     *
     * @throws IllegalArgumentException if the name is invalid
     * @throws NullPointerException if the profile or an address is null
     */
    public HostCreate {
        profile = requireProfile(profile);
        name = DomainNames.normalize(name, "host name");
        addresses = copy(addresses);
    }

    /** Collects the name and glue addresses of a new host. */
    public static final class Builder {
        private final Profile profile;
        private String name;
        private final List<HostAddress> addresses = new ArrayList<>();

        /**
         * Starts a host creation request for a profile.
         *
         * @param profile non-null profile used to encode the request
         * @throws NullPointerException if profile is null
         */
        public Builder(Profile profile) {
            this.profile = requireProfile(profile);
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
            return new HostCreate(profile, name, addresses);
        }
    }
}
