package kz.newt.eppclient.command;

import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.EmptyResult;

@EppOperation("contact:delete")
public record ContactDelete(ProfileId profileId, String id) implements EppCommand<EmptyResult> {
    public ContactDelete {
        if (profileId == null) throw new IllegalArgumentException("profileId is required");
        id = CommandValidation.clientIdentifier(id, "contact id");
    }

    public static final class Builder {
        private final ProfileId profileId;
        private String id;

        public Builder(ProfileId profileId) {
            this.profileId = profileId;
        }

        public Builder id(String value) {
            id = value;
            return this;
        }

        public ContactDelete build() {
            return new ContactDelete(profileId, id);
        }
    }
}
