package kz.newt.eppclient.command;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.ContactCreateResult;

/**
 * RFC 5733 contact:create. The {@code int} postal data comes from the flat builder fields; an
 * optional {@code loc} form can be added with {@link Builder#localPostalInfo(PostalInfo)}. RFC 5733
 * requires {@code name}; registries that classify legal entities by {@code org} (KazNIC) may accept
 * an organization without a personal name, so this class demands at least one of the two and leaves
 * the stricter rule to the profile's validation.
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

    public ProfileId profileId() {
        return profileId;
    }

    public String id() {
        return id;
    }

    /** Personal name of the int postalInfo; empty when only an organization was given. */
    public String name() {
        return name;
    }

    public String organization() {
        return organization;
    }

    public List<String> streets() {
        return streets;
    }

    public String city() {
        return city;
    }

    public String province() {
        return province;
    }

    public String postalCode() {
        return postalCode;
    }

    public String country() {
        return country;
    }

    /** Optional localized ({@code loc}) postal data; null when not provided. */
    public PostalInfo localPostalInfo() {
        return localPostalInfo;
    }

    public String voice() {
        return voice;
    }

    public String fax() {
        return fax;
    }

    public String email() {
        return email;
    }

    public String authInfo() {
        return authInfo;
    }

    /** Null when the server default disclosure policy applies. */
    public Disclose disclose() {
        return disclose;
    }

    public ResidenceDetails residenceDetails() {
        return residenceDetails;
    }

    public List<CommandExtension> extensions() {
        return extensions;
    }

    @Override
    public String toString() {
        return "ContactCreate[profileId=" + profileId + ", id=" + id + ", authInfo=***]";
    }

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

        public Builder(ProfileId profileId, ContactRules rules) {
            this.profileId = java.util.Objects.requireNonNull(profileId, "profileId");
            this.rules = java.util.Objects.requireNonNull(rules, "rules");
        }

        public Builder id(String value) {
            id = value;
            return this;
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder organization(String value) {
            organization = value;
            return this;
        }

        public Builder street(String value) {
            streets.add(required(value, "street"));
            return this;
        }

        public Builder city(String value) {
            city = value;
            return this;
        }

        public Builder province(String value) {
            province = value;
            return this;
        }

        public Builder postalCode(String value) {
            postalCode = value;
            return this;
        }

        public Builder country(String value) {
            country = value;
            return this;
        }

        public Builder localPostalInfo(PostalInfo value) {
            localPostalInfo = value;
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
            residenceDetails = value;
            return this;
        }

        public Builder extension(CommandExtension value) {
            extensions.add(java.util.Objects.requireNonNull(value, "extension"));
            return this;
        }

        public ContactCreate build() {
            return new ContactCreate(this);
        }
    }

    static String required(String value, String name) {
        return CommandValidation.required(value, name);
    }
}
