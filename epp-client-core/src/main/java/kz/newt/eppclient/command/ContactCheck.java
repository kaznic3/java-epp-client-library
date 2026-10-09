package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.identifiers;
import static kz.newt.eppclient.command.CommandValidation.profile;
import static kz.newt.eppclient.command.CommandValidation.required;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.CheckResult;

@EppOperation("contact:check")
public record ContactCheck(ProfileId profileId, List<String> ids)
        implements EppCommand<CheckResult> {
    public ContactCheck {
        profileId = profile(profileId);
        ids =
                identifiers(ids, "contact IDs").stream()
                        .map(v -> CommandValidation.clientIdentifier(v, "contact ID"))
                        .toList();
    }

    public static final class Builder {
        private final ProfileId profileId;
        private final List<String> ids = new ArrayList<>();

        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        public Builder id(String value) {
            ids.add(required(value, "contact ID"));
            return this;
        }

        public ContactCheck build() {
            return new ContactCheck(profileId, ids);
        }
    }
}
