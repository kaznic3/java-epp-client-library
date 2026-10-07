package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.optional;
import static kz.newt.eppclient.command.CommandValidation.profile;
import static kz.newt.eppclient.command.CommandValidation.required;

import java.util.Objects;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.TransferResult;

@EppOperation("domain:transfer")
public record DomainTransfer(
        ProfileId profileId, TransferAction action, String name, String authInfo, Integer years)
        implements EppCommand<TransferResult> {
    public DomainTransfer {
        profileId = profile(profileId);
        action = Objects.requireNonNull(action, "action");
        name = required(name, "domain name");
        authInfo = optional(authInfo);
        if (action != TransferAction.QUERY && authInfo.isBlank())
            throw new IllegalArgumentException("domain transfer requires authInfo");
        if (years != null && (years < 1 || action != TransferAction.REQUEST))
            throw new IllegalArgumentException(
                    "years must be positive and require a transfer request");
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
        private String name, authInfo;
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

        public Builder years(int value) {
            years = value;
            return this;
        }

        public DomainTransfer build() {
            return new DomainTransfer(profileId, action, name, authInfo, years);
        }
    }
}
