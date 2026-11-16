package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.optional;
import static kz.newt.eppclient.command.CommandValidation.profile;

import java.util.Objects;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.TransferResult;

/**
 * RFC 5731 domain:transfer: queries, requests, approves, rejects or cancels a move of the domain to
 * another registrar.
 *
 * @param profileId EPP profile used to validate and encode the command
 * @param action transfer action to perform
 * @param name domain name to transfer
 * @param authInfo domain authorization information; required for a transfer request
 * @param years period added on transfer, 1..99 years; only with a request, null for none
 * @param authInfoRoid ROID of the contact whose authInfo is given instead of the domain's; empty
 *     when {@code authInfo} belongs to the domain
 */
@EppOperation("domain:transfer")
public record DomainTransfer(
        ProfileId profileId,
        TransferAction action,
        String name,
        String authInfo,
        Integer years,
        String authInfoRoid)
        implements EppCommand<TransferResult> {
    /**
     * Normalizes the name and authorization strings and validates action-dependent fields.
     *
     * @throws IllegalArgumentException if the name is invalid, a request lacks authorization, an
     *     authorization ROID has no value, or a period is invalid for the chosen action
     * @throws NullPointerException if the profile or action is null
     */
    public DomainTransfer {
        profileId = profile(profileId);
        action = Objects.requireNonNull(action, "action");
        name = DomainNames.normalize(name, "domain name");
        authInfo = optional(authInfo);
        authInfoRoid = optional(authInfoRoid);
        if (!authInfoRoid.isEmpty() && authInfo.isEmpty())
            throw new IllegalArgumentException("authInfo roid requires authInfo");
        // RFC 5731 3.2.4: the gaining registrar proves authority with authInfo on op=request.
        if (action == TransferAction.REQUEST && authInfo.isBlank())
            throw new IllegalArgumentException("domain transfer request requires authInfo");
        if (years != null && (years < 1 || years > 99 || action != TransferAction.REQUEST))
            throw new IllegalArgumentException(
                    "years must be 1..99 and require a transfer request");
    }

    /**
     * Creates a transfer command using the domain's own authorization information.
     *
     * @param profileId profile used to encode the command
     * @param action required transfer action
     * @param name Unicode or ASCII domain name
     * @param authInfo authorization value, required for a transfer request
     * @param years optional 1..99-year period, permitted only for a request
     * @throws IllegalArgumentException if a supplied value violates the transfer rules
     * @throws NullPointerException if the profile or action is null
     */
    public DomainTransfer(
            ProfileId profileId,
            TransferAction action,
            String name,
            String authInfo,
            Integer years) {
        this(profileId, action, name, authInfo, years, "");
    }

    @Override
    public String toString() {
        return "DomainTransfer[profileId="
                + profileId
                + ", action="
                + action
                + ", name="
                + name
                + ", authInfo=***]";
    }

    /** Collects transfer parameters; action-dependent checks occur in build(). */
    public static final class Builder {
        private final ProfileId profileId;
        private TransferAction action;
        private String name, authInfo, authInfoRoid;
        private Integer years;

        /**
         * Starts a transfer command for a profile.
         *
         * @param profileId non-null encoding profile
         * @throws NullPointerException if profileId is null
         */
        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        /**
         * Selects the transfer operation.
         *
         * @param value required action
         * @return this builder
         */
        public Builder action(TransferAction value) {
            action = value;
            return this;
        }

        /**
         * Sets the domain involved in the transfer.
         *
         * @param value Unicode or ASCII domain name
         * @return this builder
         */
        public Builder name(String value) {
            name = value;
            return this;
        }

        /**
         * Sets authorization information; request actions require a nonblank value.
         *
         * @param value authorization value, trimmed when the command is built
         * @return this builder
         */
        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        /**
         * Uses a contact authorization value by identifying that contact with its ROID.
         *
         * @param value contact ROID, or null/blank when authorization belongs to the domain
         * @return this builder
         */
        public Builder authInfoRoid(String value) {
            authInfoRoid = value;
            return this;
        }

        /**
         * Sets an additional registration period for a transfer request.
         *
         * @param value number of years from 1 to 99
         * @return this builder
         */
        public Builder years(int value) {
            years = value;
            return this;
        }

        /**
         * Creates the validated transfer command.
         *
         * @return immutable transfer request
         * @throws IllegalArgumentException if the name, authorization or period is invalid
         * @throws NullPointerException if no action was supplied
         */
        public DomainTransfer build() {
            return new DomainTransfer(profileId, action, name, authInfo, years, authInfoRoid);
        }
    }
}
