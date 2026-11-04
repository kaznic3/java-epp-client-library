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
    public HostInfo {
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

        public HostInfo build() {
            return new HostInfo(profileId, name);
        }
    }
}
