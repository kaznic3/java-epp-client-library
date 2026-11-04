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
    public HostCheck {
        profileId = profile(profileId);
        names =
                identifiers(names, "host names").stream()
                        .map(v -> DomainNames.normalize(v, "host name"))
                        .toList();
    }

    public static final class Builder {
        private final ProfileId profileId;
        private final List<String> names = new ArrayList<>();

        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        public Builder name(String value) {
            names.add(required(value, "host name"));
            return this;
        }

        public HostCheck build() {
            return new HostCheck(profileId, names);
        }
    }
}
