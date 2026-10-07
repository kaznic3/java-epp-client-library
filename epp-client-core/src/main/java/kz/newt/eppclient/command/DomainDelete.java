package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.profile;
import static kz.newt.eppclient.command.CommandValidation.required;

import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.EmptyResult;

@EppOperation("domain:delete")
public record DomainDelete(ProfileId profileId, String name) implements EppCommand<EmptyResult> {
    public DomainDelete {
        profileId = profile(profileId);
        name = required(name, "domain name");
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
