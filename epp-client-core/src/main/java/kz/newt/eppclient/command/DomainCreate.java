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
 * RFC 5731 domain:create. Name servers are host objects ({@code domain:hostObj}); the period unit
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

    public static final class Builder {
        private final ProfileId profileId;
        private String name, registrant, authInfo;
        private String periodUnit = "y";
        private Integer years;
        private final List<String> nameservers = new ArrayList<>();
        private final List<DomainHostAttribute> hostAttributes = new ArrayList<>();
        private final List<ContactReference> contacts = new ArrayList<>();
        private final List<CommandExtension> extensions = new ArrayList<>();

        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder years(int value) {
            years = value;
            periodUnit = "y";
            return this;
        }

        public Builder nameserver(String value) {
            nameservers.add(required(value, "nameserver"));
            return this;
        }

        public Builder hostAttribute(DomainHostAttribute value) {
            hostAttributes.add(java.util.Objects.requireNonNull(value, "hostAttribute"));
            return this;
        }

        public Builder months(int value) {
            years = value;
            periodUnit = "m";
            return this;
        }

        public Builder registrant(String value) {
            registrant = value;
            return this;
        }

        public Builder contact(String type, String id) {
            contacts.add(new ContactReference(type, id));
            return this;
        }

        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        public Builder extension(CommandExtension value) {
            extensions.add(java.util.Objects.requireNonNull(value, "extension"));
            return this;
        }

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
