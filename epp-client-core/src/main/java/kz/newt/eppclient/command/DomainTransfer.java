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

    public static final class Builder {
        private final ProfileId profileId;
        private TransferAction action;
        private String name, authInfo, authInfoRoid;
        private Integer years;

        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        public Builder action(TransferAction value) {
            action = value;
            return this;
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        public Builder authInfoRoid(String value) {
            authInfoRoid = value;
            return this;
        }

        public Builder years(int value) {
            years = value;
            return this;
        }

        public DomainTransfer build() {
            return new DomainTransfer(profileId, action, name, authInfo, years, authInfoRoid);
        }
    }
}
