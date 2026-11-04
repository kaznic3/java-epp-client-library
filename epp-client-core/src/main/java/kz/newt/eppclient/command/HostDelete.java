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
    public HostDelete {
        profileId = profile(profileId);
        name = DomainNames.normalize(name, "host name");
    }

    public static final class Builder {
        private final ProfileId profileId;
        private String name;

        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public HostDelete build() {
            return new HostDelete(profileId, name);
        }
    }
}
