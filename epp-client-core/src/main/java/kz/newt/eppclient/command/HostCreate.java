package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.copy;
import static kz.newt.eppclient.command.CommandValidation.profile;
import static kz.newt.eppclient.command.CommandValidation.required;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.CreatedResult;

@EppOperation("host:create")
public record HostCreate(ProfileId profileId, String name, List<HostAddress> addresses)
        implements EppCommand<CreatedResult> {
    public HostCreate {
        profileId = profile(profileId);
        name = required(name, "host name");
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
