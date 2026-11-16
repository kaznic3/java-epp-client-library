package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.copy;
import static kz.newt.eppclient.command.CommandValidation.optional;
import static kz.newt.eppclient.command.CommandValidation.profile;
import static kz.newt.eppclient.command.CommandValidation.required;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.CreatedResult;

/**
 * RFC 5731 domain:create. Name servers use either host objects or host attributes; the period unit
 * is {@code y} or {@code m} with a value of 1..99. Extensions such as secDNS or registry data are
 * attached with {@link Builder#extension(CommandExtension)}.
 *
 * @param profileId EPP profile used to validate and encode the command.
 * @param name Domain name to register.
 * @param years Registration period value, when supplied.
 * @param nameservers Host object nameservers to associate with the domain.
 * @param registrant Registrant contact identifier.
 * @param contacts Administrative, billing, and technical contact references.
 * @param authInfo Authorization information assigned to the new domain.
 * @param periodUnit Registration period unit: {@code y} for years or {@code m} for months.
 * @param hostAttributes Host attributes and addresses to associate with the domain.
 * @param extensions Profile-specific extensions included in the create command.
 */
@EppOperation("domain:create")
public record DomainCreate(
        ProfileId profileId,
        String name,
        Integer years,
        List<String> nameservers,
        String registrant,
        List<ContactReference> contacts,
        String authInfo,
        String periodUnit,
        List<DomainHostAttribute> hostAttributes,
        List<CommandExtension> extensions)
        implements EppCommand<CreatedResult> {
    /**
     * Normalizes domain names and copies collections. A missing period unit defaults to years.
     *
     * @throws IllegalArgumentException if names, period, registrant or authorization data are
     *     invalid, nameservers repeat, or host objects and attributes are mixed
     * @throws NullPointerException if the profile or a collection element is null
     */
    public DomainCreate {
        profileId = profile(profileId);
        name = DomainNames.normalize(name, "domain name");
        periodUnit = periodUnit == null || periodUnit.isBlank() ? "y" : periodUnit.trim();
        if (!periodUnit.equals("y") && !periodUnit.equals("m"))
            throw new IllegalArgumentException("period unit must be y or m");
        if (years != null && (years < 1 || years > 99))
            throw new IllegalArgumentException("period must be 1..99 (RFC 5731 pLimitType)");
        nameservers =
                copy(nameservers).stream()
                        .map(value -> DomainNames.normalize(value, "nameserver"))
                        .toList();
        if (nameservers.size() != nameservers.stream().distinct().count())
            throw new IllegalArgumentException("Duplicate nameserver");
        hostAttributes = copy(hostAttributes);
        if (!nameservers.isEmpty() && !hostAttributes.isEmpty())
            throw new IllegalArgumentException("domain:ns uses hostObj or hostAttr, not both");
        if (hostAttributes.stream().map(DomainHostAttribute::hostName).distinct().count()
                != hostAttributes.size())
            throw new IllegalArgumentException("Duplicate hostAttr nameserver");
        contacts = copy(contacts);
        registrant = optional(registrant);
        if (!registrant.isEmpty())
            registrant = CommandValidation.clientIdentifier(registrant, "registrant");
        authInfo = required(authInfo, "authInfo");
        extensions = CommandValidation.extensions(extensions);
    }

    /**
     * Creates a domain request using host object nameservers.
     *
     * @param profileId profile used to encode the request
     * @param name domain name to register
     * @param years period value from 1 to 99, or null to omit the period
     * @param nameservers host object nameservers; null means none
     * @param registrant registrant contact ID; null or blank omits it
     * @param contacts contact role references; null means none
     * @param authInfo nonblank authorization value for the new domain
     * @throws IllegalArgumentException if a supplied value violates the canonical constructor rules
     * @throws NullPointerException if the profile or a collection element is null
     */
    public DomainCreate(
            ProfileId profileId,
            String name,
            Integer years,
            List<String> nameservers,
            String registrant,
            List<ContactReference> contacts,
            String authInfo) {
        this(
                profileId,
                name,
                years,
                nameservers,
                registrant,
                contacts,
                authInfo,
                "y",
                List.of(),
                List.of());
    }

    /**
     * Creates a domain request using host object nameservers.
     *
     * @param profileId profile used to encode the request
     * @param name domain name to register
     * @param years period value from 1 to 99, or null to omit the period
     * @param nameservers host object nameservers; null means none
     * @param registrant registrant contact ID; null or blank omits it
     * @param contacts contact role references; null means none
     * @param authInfo nonblank authorization value for the new domain
     * @param periodUnit y for years or m for months; null or blank defaults to y
     * @param extensions profile extensions; null means none
     * @throws IllegalArgumentException if a supplied value violates the canonical constructor rules
     * @throws NullPointerException if the profile or a collection element is null
     */
    public DomainCreate(
            ProfileId profileId,
            String name,
            Integer years,
            List<String> nameservers,
            String registrant,
            List<ContactReference> contacts,
            String authInfo,
            String periodUnit,
            List<CommandExtension> extensions) {
        this(
                profileId,
                name,
                years,
                nameservers,
                registrant,
                contacts,
                authInfo,
                periodUnit,
                List.of(),
                extensions);
    }

    @Override
    public String toString() {
        return "DomainCreate[profileId=" + profileId + ", name=" + name + ", authInfo=***]";
    }

    /** Collects registration data; the last period setter selects the period unit. */
    public static final class Builder {
        private final ProfileId profileId;
        private String name, registrant, authInfo;
        private String periodUnit = "y";
        private Integer years;
        private final List<String> nameservers = new ArrayList<>();
        private final List<DomainHostAttribute> hostAttributes = new ArrayList<>();
        private final List<ContactReference> contacts = new ArrayList<>();
        private final List<CommandExtension> extensions = new ArrayList<>();

        /**
         * Starts a registration request for a profile.
         *
         * @param profileId non-null profile used to encode the command
         * @throws NullPointerException if profileId is null
         */
        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        /**
         * Sets the domain to register.
         *
         * @param value Unicode or ASCII domain name, normalized by build()
         * @return this builder
         */
        public Builder name(String value) {
            name = value;
            return this;
        }

        /**
         * Sets the registration period in years, replacing any previous month period.
         *
         * @param value number of years from 1 to 99
         * @return this builder
         */
        public Builder years(int value) {
            years = value;
            periodUnit = "y";
            return this;
        }

        /**
         * Appends a host object nameserver; cannot be combined with host attributes.
         *
         * @param value nonblank nameserver name
         * @return this builder
         */
        public Builder nameserver(String value) {
            nameservers.add(required(value, "nameserver"));
            return this;
        }

        /**
         * Appends a host attribute nameserver; cannot be combined with host objects.
         *
         * @param value non-null host name and optional glue addresses
         * @return this builder
         */
        public Builder hostAttribute(DomainHostAttribute value) {
            hostAttributes.add(java.util.Objects.requireNonNull(value, "hostAttribute"));
            return this;
        }

        /**
         * Sets the registration period in months, replacing any previous year period.
         *
         * @param value number of months from 1 to 99
         * @return this builder
         */
        public Builder months(int value) {
            years = value;
            periodUnit = "m";
            return this;
        }

        /**
         * Sets the registrant contact reference.
         *
         * @param value contact ID; null or blank omits the reference
         * @return this builder
         */
        public Builder registrant(String value) {
            registrant = value;
            return this;
        }

        /**
         * Appends a contact reference with its domain role.
         *
         * @param type admin, billing or tech role
         * @param id contact identifier
         * @return this builder
         * @throws IllegalArgumentException if the role or identifier is invalid
         */
        public Builder contact(String type, String id) {
            contacts.add(new ContactReference(type, id));
            return this;
        }

        /**
         * Sets authorization information for the new domain.
         *
         * @param value nonblank authorization value; sensitive data
         * @return this builder
         */
        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        /**
         * Appends a profile-specific registration extension.
         *
         * @param value non-null extension supported by the selected profile
         * @return this builder
         */
        public Builder extension(CommandExtension value) {
            extensions.add(java.util.Objects.requireNonNull(value, "extension"));
            return this;
        }

        /**
         * Validates the collected values and creates an immutable registration request.
         *
         * @return domain creation command with independent collection snapshots
         * @throws IllegalArgumentException if required data is absent, values are invalid,
         *     nameservers repeat, or host objects and attributes are mixed
         */
        public DomainCreate build() {
            return new DomainCreate(
                    profileId,
                    name,
                    years,
                    nameservers,
                    registrant,
                    contacts,
                    authInfo,
                    periodUnit,
                    hostAttributes,
                    extensions);
        }
    }
}
