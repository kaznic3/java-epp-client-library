package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.profile;

import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.EmptyResult;

/**
 * RFC 5731 domain:delete: removes the sponsoring registrar's domain. The registry may keep the
 * domain in a redemption period instead of releasing the name at once.
 *
 * @param profileId EPP profile used to validate and encode the command
 * @param name domain name to delete
 */
@EppOperation("domain:delete")
public record DomainDelete(ProfileId profileId, String name) implements EppCommand<EmptyResult> {
    public DomainDelete {
        profileId = profile(profileId);
        name = DomainNames.normalize(name, "domain name");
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

        public DomainDelete build() {
            return new DomainDelete(profileId, name);
        }
    }
}
