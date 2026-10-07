package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.copy;
import static kz.newt.eppclient.command.CommandValidation.profile;
import static kz.newt.eppclient.command.CommandValidation.required;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.EmptyResult;

@EppOperation("contact:update")
public record ContactUpdate(
        ProfileId profileId,
        String id,
        List<String> addStatuses,
        List<String> removeStatuses,
        List<PostalInfo> postalInfo,
        String voice,
        String fax,
        String email,
        String authInfo)
        implements EppCommand<EmptyResult> {
    public ContactUpdate {
        profileId = profile(profileId);
        id = required(id, "contact ID");
        addStatuses = copy(addStatuses);
        removeStatuses = copy(removeStatuses);
        postalInfo = copy(postalInfo);
        if (addStatuses.isEmpty()
                && removeStatuses.isEmpty()
                && postalInfo.isEmpty()
                && voice == null
                && fax == null
                && email == null
                && authInfo == null)
            throw new IllegalArgumentException("contact:update has no changes");
    }

    @Override
    public String toString() {
        return "ContactUpdate[profileId=" + profileId + ", id=" + id + ", authInfo=***]";
    }

    public static final class Builder {
        private final ProfileId profileId;
        private String id, voice, fax, email, authInfo;
        private final List<PostalInfo> postalInfo = new ArrayList<>();
        private final List<String> addStatuses = new ArrayList<>(),
                removeStatuses = new ArrayList<>();

        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        public Builder id(String value) {
            id = value;
            return this;
        }

        public Builder addStatus(String value) {
            addStatuses.add(required(value, "status"));
            return this;
        }

        public Builder removeStatus(String value) {
            removeStatuses.add(required(value, "status"));
            return this;
        }

        public Builder postalInfo(PostalInfo value) {
            postalInfo.add(Objects.requireNonNull(value, "postalInfo"));
            return this;
        }

        public Builder voice(String value) {
            voice = value;
            return this;
        }

        public Builder fax(String value) {
            fax = value;
            return this;
        }

        public Builder email(String value) {
            email = value;
            return this;
        }

        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        public ContactUpdate build() {
            return new ContactUpdate(
                    profileId,
                    id,
                    addStatuses,
                    removeStatuses,
                    postalInfo,
                    voice,
                    fax,
                    email,
                    authInfo);
        }
    }
}
