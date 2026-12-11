package kz.kaznic.eppclient.command;

import static kz.kaznic.eppclient.command.CommandValidation.requireProfile;

import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.response.EmptyResult;

/**
 * RFC 5731 domain:delete: removes the sponsoring registrar's domain. The registry may keep the
 * domain in a redemption period instead of releasing the name at once.
 *
 * @param profile EPP profile used to validate and encode the command
 * @param name domain name to delete
 */
@EppOperation("domain:delete")
public record DomainDelete(Profile profile, String name) implements EppCommand<EmptyResult> {
    /**
     * Normalizes the domain name and validates required command data.
     *
     * @throws IllegalArgumentException if the domain name is invalid
     * @throws NullPointerException if the profile is null
     */
    public DomainDelete {
        profile = requireProfile(profile);
        name = DomainNames.normalize(name, "domain name");
    }

    /** Collects the parameters of a DomainDelete command. */
    public static final class Builder {
        private final Profile profile;
        private String name;

        /**
         * Starts a command bound to the supplied profile.
         *
         * @param profile profile required when building the command
         * @throws NullPointerException if profile is null
         */
        public Builder(Profile profile) {
            this.profile = requireProfile(profile);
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
            return new DomainDelete(profile, name);
        }
    }
}
