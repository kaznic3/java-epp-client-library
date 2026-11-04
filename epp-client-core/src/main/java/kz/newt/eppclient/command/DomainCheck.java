package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.identifiers;
import static kz.newt.eppclient.command.CommandValidation.profile;
import static kz.newt.eppclient.command.CommandValidation.required;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.CheckResult;

/**
 * RFC 5731 domain:check: asks whether the registry would accept each name for registration. A
 * Unicode name is sent as its A-label.
 *
 * @param profileId EPP profile used to validate and encode the command
 * @param names domain names to check; at least one
 */
@EppOperation("domain:check")
public record DomainCheck(ProfileId profileId, List<String> names)
        implements EppCommand<CheckResult> {
    public DomainCheck {
        profileId = profile(profileId);
        names =
                identifiers(names, "domain names").stream()
                        .map(v -> DomainNames.normalize(v, "domain name"))
                        .toList();
    }

    public static final class Builder {
        private final ProfileId profileId;
        private final List<String> names = new ArrayList<>();

        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        public Builder name(String value) {
            names.add(required(value, "domain name"));
            return this;
        }

        public DomainCheck build() {
            return new DomainCheck(profileId, names);
        }
    }
}
