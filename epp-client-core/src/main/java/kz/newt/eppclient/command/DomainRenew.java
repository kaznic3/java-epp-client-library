package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.profile;
import static kz.newt.eppclient.command.CommandValidation.required;

import java.time.LocalDate;
import java.util.Objects;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.DomainRenewResult;

@EppOperation("domain:renew")
public record DomainRenew(
        ProfileId profileId, String name, LocalDate currentExpiration, Integer years)
        implements EppCommand<DomainRenewResult> {
    public DomainRenew {
        profileId = profile(profileId);
        name = required(name, "domain name");
        currentExpiration = Objects.requireNonNull(currentExpiration, "currentExpiration");
        if (years != null && years < 1)
            throw new IllegalArgumentException("years must be positive");
    }

    public static final class Builder {
        private final ProfileId profileId;
        private String name;
        private LocalDate currentExpiration;
        private Integer years;

        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder currentExpiration(LocalDate value) {
            currentExpiration = value;
            return this;
        }

        public Builder years(int value) {
            years = value;
            return this;
        }

        public DomainRenew build() {
            return new DomainRenew(profileId, name, currentExpiration, years);
        }
    }
}
