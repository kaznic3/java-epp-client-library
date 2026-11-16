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
    /**
     * Normalizes the domain name and checks the expiration date and optional renewal period.
     *
     * @throws IllegalArgumentException if the name is invalid or years is outside 1..99
     * @throws NullPointerException if the profile or current expiration date is null
     */
    public DomainRenew {
        profileId = profile(profileId);
        name = DomainNames.normalize(name, "domain name");
        currentExpiration = Objects.requireNonNull(currentExpiration, "currentExpiration");
        if (years != null && (years < 1 || years > 99))
            throw new IllegalArgumentException("years must be 1..99 (RFC 5731 pLimitType)");
    }

    /** Collects renewal parameters; an unset period delegates its duration to the registry. */
    public static final class Builder {
        private final ProfileId profileId;
        private String name;
        private LocalDate currentExpiration;
        private Integer years;

        /**
         * Starts a renewal request for the selected profile.
         *
         * @param profileId non-null profile used to encode the command
         * @throws NullPointerException if profileId is null
         */
        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        /**
         * Sets the domain to renew.
         *
         * @param value Unicode or ASCII domain name
         * @return this builder
         */
        public Builder name(String value) {
            name = value;
            return this;
        }

        /**
         * Sets the expiration date expected at the registry.
         *
         * @param value current expiration date, required by build()
         * @return this builder
         */
        public Builder currentExpiration(LocalDate value) {
            currentExpiration = value;
            return this;
        }

        /**
         * Sets the renewal duration in years.
         *
         * @param value number of years from 1 to 99
         * @return this builder
         */
        public Builder years(int value) {
            years = value;
            return this;
        }

        /**
         * Validates and creates the renewal command.
         *
         * @return immutable renewal request
         * @throws IllegalArgumentException if the name or renewal duration is invalid
         * @throws NullPointerException if no current expiration date was supplied
         */
        public DomainRenew build() {
            return new DomainRenew(profileId, name, currentExpiration, years);
        }
    }
}
