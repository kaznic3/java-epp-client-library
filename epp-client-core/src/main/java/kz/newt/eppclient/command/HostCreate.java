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
    public HostCreate {
        profileId = profile(profileId);
        name = DomainNames.normalize(name, "host name");
        addresses = copy(addresses);
    }

    public static final class Builder {
        private final ProfileId profileId;
        private String name;
        private final List<HostAddress> addresses = new ArrayList<>();

        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder address(String value, String version) {
            addresses.add(new HostAddress(value, version));
            return this;
        }

        public HostCreate build() {
            return new HostCreate(profileId, name, addresses);
        }
    }
}
