package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.optional;
import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.EppXml;
import kz.newt.eppclient.response.EppResponses;

/** Базовые данные domain:create плюс общие расширения KazNIC. */
public final class DomainCreate implements EppCommand<EppResponses.DomainCreate> {
    private final EppSpecification specification;
    private final String name;
    private final DomainPeriod period;
    private final Set<String> nameServers;
    private final String registrant;
    private final Set<DomainContact> contacts;
    private final String authInfo;
    private final ServerLocation serverLocation;
    private final String registrationPurpose;
    private final DnsSecCreate dnsSec;

    private DomainCreate(Builder builder) {
        specification = builder.specification();
        name = required(builder.name, "domain name");
        period = builder.period;
        nameServers = immutable(builder.nameServers);
        registrant = required(builder.registrant, "registrant contact ID");
        contacts = immutable(builder.contacts);
        authInfo = required(builder.authInfo, "domain password");
        serverLocation = builder.serverLocation;
        registrationPurpose = purpose(builder.registrationPurpose);
        dnsSec = builder.dnsSec;
    }

    @Override
    public String operation() {
        return "domain:create";
    }

    @Override
    public Set<String> requiredExtensionUris() {
        Set<String> result = new LinkedHashSet<>();
        if (serverLocation != null) {
            result.add(EppXml.SERVER_LOCATION_EXTENSION_URI);
        }
        if (registrationPurpose != null) {
            result.add(EppXml.KZ_LAW_EXTENSION_2_URI);
        }
        if (dnsSec != null) result.add(EppXml.DNSSEC_EXTENSION_URI);
        return Set.copyOf(result);
    }

    public String name() {
        return name;
    }

    public DomainPeriod period() {
        return period;
    }

    public Set<String> nameServers() {
        return nameServers;
    }

    public String registrant() {
        return registrant;
    }

    public Set<DomainContact> contacts() {
        return contacts;
    }

    public String authInfo() {
        return authInfo;
    }

    public ServerLocation serverLocation() {
        return serverLocation;
    }

    public String registrationPurpose() {
        return registrationPurpose;
    }

    public DnsSecCreate dnsSec() {
        return dnsSec;
    }

    public boolean hasExtensions() {
        return serverLocation != null || registrationPurpose != null || dnsSec != null;
    }

    static String purpose(String value) {
        String result = optional(value);
        if (result != null && result.length() > 255) {
            throw new IllegalArgumentException(
                    "Registration purpose must not exceed 255 characters");
        }
        return result;
    }

    private static <T> Set<T> immutable(Set<T> values) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(values));
    }

    @Override
    public EppSpecification specification() {
        return specification;
    }

    public static final class Builder extends EppCommandBuilder<Builder> {
        private String name;
        private DomainPeriod period;
        private final Set<String> nameServers = new LinkedHashSet<>();
        private String registrant;
        private final Set<DomainContact> contacts = new LinkedHashSet<>();
        private String authInfo;
        private ServerLocation serverLocation;
        private String registrationPurpose;
        private DnsSecCreate dnsSec;

        public Builder(EppSpecification specification) {
            super(specification);
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder period(DomainPeriod value) {
            period = value;
            return this;
        }

        public Builder addNameServer(String value) {
            nameServers.add(required(value, "name server"));
            return this;
        }

        public Builder registrant(String value) {
            registrant = value;
            return this;
        }

        public Builder addContact(DomainContactType type, String id) {
            contacts.add(new DomainContact(type, id));
            return this;
        }

        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        public Builder serverLocation(ServerLocation value) {
            serverLocation = value;
            return this;
        }

        public Builder registrationPurpose(String value) {
            registrationPurpose = value;
            return this;
        }

        public Builder dnsSec(DnsSecCreate value) {
            dnsSec = value;
            return this;
        }

        public DomainCreate build() {
            return new DomainCreate(this);
        }
    }
}
