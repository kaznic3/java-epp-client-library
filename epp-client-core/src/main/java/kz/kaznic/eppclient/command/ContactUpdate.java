package kz.kaznic.eppclient.command;

import static kz.kaznic.eppclient.command.CommandValidation.copy;
import static kz.kaznic.eppclient.command.CommandValidation.requireProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.response.EmptyResult;

/**
 * RFC 5733 contact:update. A null voice, fax, email or authInfo is left unchanged; an empty fax
 * clears it ({@code <contact:fax/>}), an empty authInfo sends {@code <contact:null/>}.
 *
 * @param profile EPP profile used to validate and encode the command.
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
        Profile profile,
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
    /**
     * Validates the contact identifier and requested changes and copies all lists.
     *
     * @throws IllegalArgumentException if the identifier, status, phone, email or postal entries
     *     are invalid, or no change is supplied
     * @throws NullPointerException if the profile or a list element is null
     */
    public ContactUpdate {
        profile = requireProfile(profile);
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

    /**
     * Returns the first residence extension in this update.
     *
     * @return residence details, or null when no residence extension is supplied
     */
    public ResidenceDetails residenceDetails() {
        return extensions.stream()
                .filter(ResidenceDetails.class::isInstance)
                .map(ResidenceDetails.class::cast)
                .findFirst()
                .orElse(null);
    }

    @Override
    public String toString() {
        return "ContactUpdate[profile=" + profile.version() + ", id=" + id + ", authInfo=***]";
    }

    /** Accumulates changes for one contact; scalar setters replace previous values. */
    public static final class Builder {
        private final Profile profile;
        private String id, voice, fax, email, authInfo;
        private Disclose disclose;
        private final List<PostalInfo> postalInfo = new ArrayList<>();
        private final List<String> addStatuses = new ArrayList<>(),
                removeStatuses = new ArrayList<>();
        private final List<CommandExtension> extensions = new ArrayList<>();

        /**
         * Starts an update for the selected profile.
         *
         * @param profile non-null profile used to encode the command
         * @throws NullPointerException if profile is null
         */
        public Builder(Profile profile) {
            this.profile = requireProfile(profile);
        }

        /**
         * Selects the contact to update.
         *
         * @param value contact identifier; validated as a 3..16-character token by build()
         * @return this builder
         */
        public Builder id(String value) {
            id = value;
            return this;
        }

        /**
         * Appends a contact status to add.
         *
         * @param value RFC 5733 contact status
         * @return this builder
         */
        public Builder addStatus(String value) {
            addStatuses.add(StatusCodes.contact(value));
            return this;
        }

        /**
         * Appends a contact status to remove.
         *
         * @param value RFC 5733 contact status
         * @return this builder
         */
        public Builder removeStatus(String value) {
            removeStatuses.add(StatusCodes.contact(value));
            return this;
        }

        /**
         * Appends replacement postal information; build() allows one entry per type.
         *
         * @param value non-null international or localized postal information
         * @return this builder
         */
        public Builder postalInfo(PostalInfo value) {
            postalInfo.add(Objects.requireNonNull(value, "postalInfo"));
            return this;
        }

        /**
         * Sets the replacement voice number.
         *
         * @param value E.164 number, empty to send an empty element, or null to leave it unchanged
         * @return this builder
         */
        public Builder voice(String value) {
            voice = value;
            return this;
        }

        /**
         * Sets the replacement fax number.
         *
         * @param value E.164 number, empty to clear the fax, or null to leave it unchanged
         * @return this builder
         */
        public Builder fax(String value) {
            fax = value;
            return this;
        }

        /**
         * Sets the replacement email address.
         *
         * @param value nonblank email address, or null to leave it unchanged
         * @return this builder
         */
        public Builder email(String value) {
            email = value;
            return this;
        }

        /**
         * Sets replacement authorization information.
         *
         * @param value new authorization value, empty to send contact:null, or null to leave it
         *     unchanged
         * @return this builder
         */
        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        /**
         * Sets replacement disclosure preferences.
         *
         * @param value disclosure preferences, or null to leave them unchanged
         * @return this builder
         */
        public Builder disclose(Disclose value) {
            disclose = value;
            return this;
        }

        /**
         * Appends residence details as a command extension.
         *
         * @param value non-null residence extension
         * @return this builder
         */
        public Builder residenceDetails(ResidenceDetails value) {
            return extension(value);
        }

        /**
         * Appends a profile-specific command extension.
         *
         * @param value non-null extension; support is checked by the selected profile
         * @return this builder
         */
        public Builder extension(CommandExtension value) {
            extensions.add(Objects.requireNonNull(value, "extension"));
            return this;
        }

        /**
         * Creates an immutable update from the accumulated changes.
         *
         * @return validated update with independent copies of the lists
         * @throws IllegalArgumentException if an identifier or value is invalid, postal types
         *     repeat, or the update has no changes
         * @throws NullPointerException if a required value is null
         */
        public ContactUpdate build() {
            return new ContactUpdate(
                    profile,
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
