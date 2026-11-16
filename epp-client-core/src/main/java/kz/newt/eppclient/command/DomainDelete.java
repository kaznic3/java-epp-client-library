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
    /**
     * Normalizes the domain name and validates required command data.
     *
     * @throws IllegalArgumentException if the domain name is invalid
     * @throws NullPointerException if the profile is null
     */
    public DomainDelete {
        profileId = profile(profileId);
        name = DomainNames.normalize(name, "domain name");
    }

    /** Collects the parameters of a DomainDelete command. */
    public static final class Builder {
        private final ProfileId profileId;
        private String name;

        /**
         * Starts a command bound to the supplied profile.
         *
         * @param profileId profile identifier required when building the command
         * @throws NullPointerException if profileId is null
         */
        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        /**
         * Sets the domain name; normalization occurs at build time.
         *
         * @param value Unicode or ASCII domain name
         * @return this builder
         */
        public Builder name(String value) {
            name = value;
            return this;
        }

        /**
         * Creates the validated command from the collected parameters.
         *
         * @return immutable command
         * @throws IllegalArgumentException if required data is missing or invalid
         */
        public DomainDelete build() {
            return new DomainDelete(profileId, name);
        }
    }
}
