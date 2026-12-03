package kz.nic.eppclient.command;

import java.util.ArrayList;
import java.util.List;
import kz.nic.eppclient.profile.ProfileId;
import kz.nic.eppclient.response.ContactCreateResult;

/**
 * RFC 5733 contact:create. The {@code int} postal data comes from the flat builder fields; an
 * optional {@code loc} form can be added with {@link Builder#localPostalInfo(PostalInfo)}. RFC 5733
 * requires {@code name}; registries that classify legal entities by {@code org} (the .KZ registry)
 * may accept an organization without a personal name, so this class demands at least one of the two
 * and leaves the stricter rule to the profile's validation.
 */
@EppOperation("contact:create")
public final class ContactCreate implements EppCommand<ContactCreateResult> {
    private final ProfileId profileId;
    private final String id;
    private final String name;
    private final String organization;
    private final List<String> streets;
    private final String city;
    private final String province;
    private final String postalCode;
    private final String country;
    private final PostalInfo localPostalInfo;
    private final String voice;
    private final String fax;
    private final String email;
    private final String authInfo;
    private final Disclose disclose;
    private final ResidenceDetails residenceDetails;
    private final List<CommandExtension> extensions;

    private ContactCreate(Builder builder) {
        profileId = builder.profileId;
        id = CommandValidation.clientIdentifier(builder.id, "contact id");
        name = CommandValidation.postalLine(builder.name, "name");
        organization = CommandValidation.postalLine(builder.organization, "org");
        if (name.isEmpty() && organization.isEmpty())
            throw new IllegalArgumentException("name or org is required");
        streets =
                builder.streets.stream()
                        .map(value -> CommandValidation.postalLine(value, "street"))
                        .toList();
        if (streets.size() > 3)
            throw new IllegalArgumentException("At most three streets are allowed");
        city = required(CommandValidation.postalLine(builder.city, "city"), "city");
        province = CommandValidation.postalLine(builder.province, "sp");
        postalCode = CommandValidation.postalCode(builder.postalCode);
        country = CommandValidation.country(builder.country, "country");
        localPostalInfo = builder.localPostalInfo;
        if (localPostalInfo != null) {
            if (!"loc".equals(localPostalInfo.type()))
                throw new IllegalArgumentException("Additional postalInfo must have type loc");
            if (!localPostalInfo.hasAddress())
                throw new IllegalArgumentException("loc postalInfo requires an address");
        }
        voice = CommandValidation.phone(builder.voice, "voice");
        fax = CommandValidation.phone(builder.fax, "fax");
        email = CommandValidation.email(builder.email);
        required(builder.authInfo, "authInfo");
        authInfo = builder.authInfo;
        disclose = builder.disclose;
        residenceDetails = builder.residenceDetails;
        extensions = CommandValidation.extensions(builder.extensions);
        builder.rules.validate(residenceDetails);
    }

    /**
     * Returns the EPP profile used to encode the contact request.
     *
     * @return profile identifier
     */
    public ProfileId profileId() {
        return profileId;
    }

    /**
     * Returns the client identifier assigned to the new contact.
     *
     * @return contact identifier
     */
    public String id() {
        return id;
    }

    /**
     * Personal name of the contact in the international postal address.
     *
     * @return personal name, or an empty string when only an organization was supplied
     */
    public String name() {
        return name;
    }

    /**
     * Returns the contact organization in the international postal address.
     *
     * @return organization name
     */
    public String organization() {
        return organization;
    }

    /**
     * Returns the international postal address street lines.
     *
     * @return immutable street address lines
     */
    public List<String> streets() {
        return streets;
    }

    /**
     * Returns the international postal address city.
     *
     * @return city name
     */
    public String city() {
        return city;
    }

    /**
     * Returns the international postal address province or region.
     *
     * @return province or region
     */
    public String province() {
        return province;
    }

    /**
     * Returns the international postal address postal code.
     *
     * @return postal code
     */
    public String postalCode() {
        return postalCode;
    }

    /**
     * Returns the international postal address country code.
     *
     * @return two-letter country code
     */
    public String country() {
        return country;
    }

    /**
     * Returns optional localized postal information.
     *
     * @return localized postal information, or {@code null} when not supplied
     */
    public PostalInfo localPostalInfo() {
        return localPostalInfo;
    }

    /**
     * Returns the contact voice telephone number.
     *
     * @return voice number
     */
    public String voice() {
        return voice;
    }

    /**
     * Returns the contact fax number.
     *
     * @return fax number
     */
    public String fax() {
        return fax;
    }

    /**
     * Returns the contact email address.
     *
     * @return email address
     */
    public String email() {
        return email;
    }

    /**
     * Returns the contact authorization information.
     *
     * @return authorization information
     */
    public String authInfo() {
        return authInfo;
    }

    /**
     * Returns the disclosure policy when explicitly set.
     *
     * @return disclosure policy, or {@code null} when the server default applies
     */
    public Disclose disclose() {
        return disclose;
    }

    /**
     * Returns .KZ registry residence details when they were supplied.
     *
     * @return residence details, or {@code null} when omitted
     */
    public ResidenceDetails residenceDetails() {
        return residenceDetails;
    }

    /**
     * Returns profile-specific extensions included with the create command.
     *
     * @return immutable extension list
     */
    public List<CommandExtension> extensions() {
        return extensions;
    }

    /**
     * Describes the command for diagnostics; authorization information is masked.
     *
     * @return text with the profile, contact identifier and masked authInfo
     */
    @Override
    public String toString() {
        return "ContactCreate[profileId=" + profileId + ", id=" + id + ", authInfo=***]";
    }

    /** Builder for a new contact:create command. */
    public static final class Builder {
        private final ProfileId profileId;
        private final ContactRules rules;
        private String id;
        private String name;
        private String organization;
        private final List<String> streets = new ArrayList<>();
        private String city;
        private String province;
        private String postalCode;
        private String country;
        private PostalInfo localPostalInfo;
        private String voice;
        private String fax;
        private String email;
        private String authInfo;
        private Disclose disclose;
        private ResidenceDetails residenceDetails;
        private final List<CommandExtension> extensions = new ArrayList<>();

        /**
         * Creates a builder with the profile and contact validation rules.
         *
         * @param profileId EPP profile used to encode the request
         * @param rules validation rules for profile-specific contact fields
         */
        public Builder(ProfileId profileId, ContactRules rules) {
            this.profileId = java.util.Objects.requireNonNull(profileId, "profileId");
            this.rules = java.util.Objects.requireNonNull(rules, "rules");
        }

        /**
         * Sets the client identifier for the new contact.
         *
         * @param value contact identifier
         * @return this builder
         */
        public Builder id(String value) {
            id = value;
            return this;
        }

        /**
         * Sets the personal name in the international postal address.
         *
         * @param value contact name
         * @return this builder
         */
        public Builder name(String value) {
            name = value;
            return this;
        }

        /**
         * Sets the organization in the international postal address.
         *
         * @param value organization name
         * @return this builder
         */
        public Builder organization(String value) {
            organization = value;
            return this;
        }

        /**
         * Adds a street line to the international postal address.
         *
         * @param value street address line
         * @return this builder
         */
        public Builder street(String value) {
            streets.add(required(value, "street"));
            return this;
        }

        /**
         * Sets the city in the international postal address.
         *
         * @param value city name
         * @return this builder
         */
        public Builder city(String value) {
            city = value;
            return this;
        }

        /**
         * Sets the province or region in the international postal address.
         *
         * @param value province or region
         * @return this builder
         */
        public Builder province(String value) {
            province = value;
            return this;
        }

        /**
         * Sets the postal code in the international postal address.
         *
         * @param value postal code
         * @return this builder
         */
        public Builder postalCode(String value) {
            postalCode = value;
            return this;
        }

        /**
         * Sets the country in the international postal address.
         *
         * @param value two-letter country code
         * @return this builder
         */
        public Builder country(String value) {
            country = value;
            return this;
        }

        /**
         * Sets additional localized postal information.
         *
         * @param value localized postal information with type {@code loc}
         * @return this builder
         */
        public Builder localPostalInfo(PostalInfo value) {
            localPostalInfo = value;
            return this;
        }

        /**
         * Sets the contact voice telephone number.
         *
         * @param value telephone number
         * @return this builder
         */
        public Builder voice(String value) {
            voice = value;
            return this;
        }

        /**
         * Sets the contact fax number.
         *
         * @param value fax number
         * @return this builder
         */
        public Builder fax(String value) {
            fax = value;
            return this;
        }

        /**
         * Sets the contact email address.
         *
         * @param value email address
         * @return this builder
         */
        public Builder email(String value) {
            email = value;
            return this;
        }

        /**
         * Sets authorization information for the new contact.
         *
         * @param value contact authorization information
         * @return this builder
         */
        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        /**
         * Sets contact field disclosure preferences.
         *
         * @param value disclosure policy
         * @return this builder
         */
        public Builder disclose(Disclose value) {
            disclose = value;
            return this;
        }

        /**
         * Sets .KZ registry residence details for profile validation and encoding.
         *
         * @param value residence details
         * @return this builder
         */
        public Builder residenceDetails(ResidenceDetails value) {
            residenceDetails = value;
            return this;
        }

        /**
         * Adds a profile-specific command extension.
         *
         * @param value extension to include
         * @return this builder
         */
        public Builder extension(CommandExtension value) {
            extensions.add(java.util.Objects.requireNonNull(value, "extension"));
            return this;
        }

        /**
         * Validates the supplied values and creates the contact command.
         *
         * @return validated contact:create command
         */
        public ContactCreate build() {
            return new ContactCreate(this);
        }
    }

    static String required(String value, String name) {
        return CommandValidation.required(value, name);
    }
}
