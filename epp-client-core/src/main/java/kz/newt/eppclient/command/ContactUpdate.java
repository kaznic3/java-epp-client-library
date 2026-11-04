package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.copy;
import static kz.newt.eppclient.command.CommandValidation.profile;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.EmptyResult;

/**
 * RFC 5733 contact:update. A null voice, fax, email or authInfo is left unchanged; an empty fax
 * clears it ({@code <contact:fax/>}), an empty authInfo sends {@code <contact:null/>}.
 *
 * @param profileId EPP profile used to validate and encode the command.
 * @param id Client identifier of the contact object to update.
 * @param addStatuses Contact statuses to add.
 * @param removeStatuses Contact statuses to remove.
 * @param postalInfo International and localized postal information to set.
 * @param voice Replacement voice number; null leaves the stored value unchanged.
 * @param fax Replacement fax number; null leaves it unchanged and an empty value clears it.
 * @param email Replacement email address; null leaves it unchanged.
 * @param authInfo Replacement authorization information; null leaves it unchanged.
 * @param disclose Disclosure preferences to set.
 * @param extensions Profile-specific extensions included in the update.
 */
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
        String authInfo,
        Disclose disclose,
        List<CommandExtension> extensions)
        implements EppCommand<EmptyResult> {
    public ContactUpdate {
        profileId = profile(profileId);
        id = CommandValidation.clientIdentifier(id, "contact ID");
        addStatuses = copy(addStatuses).stream().map(StatusCodes::contact).toList();
        removeStatuses = copy(removeStatuses).stream().map(StatusCodes::contact).toList();
        postalInfo = copy(postalInfo);
        if (postalInfo.size() > 2
                || postalInfo.stream().map(PostalInfo::type).distinct().count()
                        != postalInfo.size())
            throw new IllegalArgumentException("At most one int and one loc postalInfo");
        voice = voice == null ? null : CommandValidation.phone(voice, "voice");
        fax = fax == null ? null : CommandValidation.phone(fax, "fax");
        email = email == null ? null : CommandValidation.email(email);
        extensions = CommandValidation.extensions(extensions);
        if (addStatuses.isEmpty()
                && removeStatuses.isEmpty()
                && postalInfo.isEmpty()
                && voice == null
                && fax == null
                && email == null
                && authInfo == null
                && disclose == null
                && extensions.isEmpty())
            throw new IllegalArgumentException("contact:update has no changes");
    }

    /** Value of the residence details extension, or null when it is not changed. */
    public ResidenceDetails residenceDetails() {
        return extensions.stream()
                .filter(ResidenceDetails.class::isInstance)
                .map(ResidenceDetails.class::cast)
                .findFirst()
                .orElse(null);
    }

    @Override
    public String toString() {
        return "ContactUpdate[profileId=" + profileId + ", id=" + id + ", authInfo=***]";
    }

    public static final class Builder {
        private final ProfileId profileId;
        private String id, voice, fax, email, authInfo;
        private Disclose disclose;
        private final List<PostalInfo> postalInfo = new ArrayList<>();
        private final List<String> addStatuses = new ArrayList<>(),
                removeStatuses = new ArrayList<>();
        private final List<CommandExtension> extensions = new ArrayList<>();

        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        public Builder id(String value) {
            id = value;
            return this;
        }

        public Builder addStatus(String value) {
            addStatuses.add(StatusCodes.contact(value));
            return this;
        }

        public Builder removeStatus(String value) {
            removeStatuses.add(StatusCodes.contact(value));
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

        public Builder disclose(Disclose value) {
            disclose = value;
            return this;
        }

        public Builder residenceDetails(ResidenceDetails value) {
            return extension(value);
        }

        public Builder extension(CommandExtension value) {
            extensions.add(Objects.requireNonNull(value, "extension"));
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
                    authInfo,
                    disclose,
                    extensions);
        }
    }
}
