package kz.newt.eppclient.command;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.ContactCreateResult;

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
    private final String voice;
    private final String fax;
    private final String email;
    private final String authInfo;
    private final ResidenceDetails residenceDetails;

    private ContactCreate(Builder builder) {
        profileId = builder.profileId;
        id = required(builder.id, "contact id");
        name = required(builder.name, "name");
        organization = optional(builder.organization);
        streets = List.copyOf(builder.streets);
        if (streets.isEmpty() || streets.size() > 3)
            throw new IllegalArgumentException("One to three streets are required");
        city = required(builder.city, "city");
        province = optional(builder.province);
        postalCode = required(builder.postalCode, "postalCode");
        country = country(builder.country);
        voice = optional(builder.voice);
        fax = optional(builder.fax);
        email = required(builder.email, "email");
        authInfo = required(builder.authInfo, "authInfo");
        residenceDetails = builder.residenceDetails;
        if (!builder.rules.residenceAllowed() && residenceDetails != null) {
            throw new IllegalArgumentException(
                    "Profile " + profileId + " does not support residenceDetails");
        }
        if (builder.rules.residenceRequired() && residenceDetails == null) {
            throw new IllegalArgumentException(
                    "Profile " + profileId + " requires residenceDetails");
        }
    }

    public ProfileId profileId() {
        return profileId;
    }

    public String id() {
        return id;
    }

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

    public ResidenceDetails residenceDetails() {
        return residenceDetails;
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
        private String voice;
        private String fax;
        private String email;
        private String authInfo;
        private ResidenceDetails residenceDetails;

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

        public Builder residenceDetails(ResidenceDetails value) {
            residenceDetails = value;
            return this;
        }

        public ContactCreate build() {
            return new ContactCreate(this);
        }
    }

    static String required(String value, String name) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(name + " is required");
        return value.trim();
    }

    private static String optional(String value) {
        return value == null ? "" : value.trim();
    }

    private static String country(String value) {
        String result = required(value, "country").toUpperCase(java.util.Locale.ROOT);
        if (result.length() != 2) throw new IllegalArgumentException("Country must be ISO-2");
        return result;
    }
}
