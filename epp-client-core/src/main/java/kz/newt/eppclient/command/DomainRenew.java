package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.profile;

import java.time.LocalDate;
import java.util.Objects;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.DomainRenewResult;

/**
 * RFC 5731 domain:renew: extends the registration period. The current expiration date must match
 * the registry's, which keeps a repeated request from renewing twice.
 *
 * @param profileId EPP profile used to validate and encode the command
 * @param name domain name to renew
 * @param currentExpiration expiration date the registry currently holds for the domain
 * @param years renewal period of 1..99 years; null leaves the period to the registry default
 */
@EppOperation("domain:renew")
public record DomainRenew(
        ProfileId profileId, String name, LocalDate currentExpiration, Integer years)
        implements EppCommand<DomainRenewResult> {
    public DomainRenew {
        profileId = profile(profileId);
        name = DomainNames.normalize(name, "domain name");
        currentExpiration = Objects.requireNonNull(currentExpiration, "currentExpiration");
        if (years != null && (years < 1 || years > 99))
            throw new IllegalArgumentException("years must be 1..99 (RFC 5731 pLimitType)");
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
