package kz.newt.eppclient.command;

import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.ContactInfoResult;

@EppOperation("contact:info")
public record ContactInfo(ProfileId profileId, String id, String authInfo)
        implements EppCommand<ContactInfoResult> {
    public ContactInfo {
        if (profileId == null) throw new IllegalArgumentException("profileId is required");
        id = CommandValidation.clientIdentifier(id, "contact id");
        authInfo = authInfo == null ? "" : authInfo;
    }

    @Override
    public String toString() {
        return "ContactInfo[profileId=" + profileId + ", id=" + id + ", authInfo=***]";
    }

    public static final class Builder {
        private final ProfileId profileId;
        private String id;
        private String authInfo;

        public Builder(ProfileId profileId) {
            this.profileId = profileId;
        }

        public Builder id(String value) {
            id = value;
            return this;
        }

        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        public ContactInfo build() {
            return new ContactInfo(profileId, id, authInfo);
        }
    }
}
