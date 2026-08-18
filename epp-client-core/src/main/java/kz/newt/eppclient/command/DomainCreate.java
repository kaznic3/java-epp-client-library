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
public abstract non-sealed class DomainCreate implements EppCommand<EppResponses.DomainCreate> {
    private final String name;
    private final DomainPeriod period;
    private final Set<String> nameServers;
    private final String registrant;
    private final Set<DomainContact> contacts;
    private final String authInfo;
    private final ServerLocation serverLocation;
    private final String registrationPurpose;
    private final DnsSecCreate dnsSec;

    protected DomainCreate(Builder<?> builder) {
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
    public final String operation() {
        return "domain:create";
    }

    @Override
    public final Set<String> requiredExtensionUris() {
        Set<String> result = new LinkedHashSet<>();
        if (serverLocation != null) {
            result.add(EppXml.SERVER_LOCATION_EXTENSION_URI);
        }
        if (registrationPurpose != null) {
            result.add(
                    specification() == EppSpecification.KAZNIC_2025_01_01
                            ? EppXml.KZ_LAW_EXTENSION_1_URI
                            : EppXml.KZ_LAW_EXTENSION_2_URI);
        }
        if (dnsSec != null) result.add(EppXml.DNSSEC_EXTENSION_URI);
        return Set.copyOf(result);
    }

    public final String name() {
        return name;
    }

    public final DomainPeriod period() {
        return period;
    }

    public final Set<String> nameServers() {
        return nameServers;
    }

    public final String registrant() {
        return registrant;
    }

    public final Set<DomainContact> contacts() {
        return contacts;
    }

    public final String authInfo() {
        return authInfo;
    }

    public final ServerLocation serverLocation() {
        return serverLocation;
    }

    public final String registrationPurpose() {
        return registrationPurpose;
    }

    public final DnsSecCreate dnsSec() {
        return dnsSec;
    }

    public final boolean hasExtensions() {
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

    public abstract static class Builder<B extends Builder<B>> {
        private String name;
        private DomainPeriod period;
        private final Set<String> nameServers = new LinkedHashSet<>();
        private String registrant;
        private final Set<DomainContact> contacts = new LinkedHashSet<>();
        private String authInfo;
        private ServerLocation serverLocation;
        private String registrationPurpose;
        private DnsSecCreate dnsSec;

        protected Builder() {}

        public final B name(String value) {
            name = value;
            return self();
        }

        public final B period(DomainPeriod value) {
            period = value;
            return self();
        }

        public final B addNameServer(String value) {
            nameServers.add(required(value, "name server"));
            return self();
        }

        public final B registrant(String value) {
            registrant = value;
            return self();
        }

        public final B addContact(DomainContactType type, String id) {
            contacts.add(new DomainContact(type, id));
            return self();
        }

        public final B authInfo(String value) {
            authInfo = value;
            return self();
        }

        public final B serverLocation(ServerLocation value) {
            serverLocation = value;
            return self();
        }

        public final B registrationPurpose(String value) {
            registrationPurpose = value;
            return self();
        }

        public final B dnsSec(DnsSecCreate value) {
            dnsSec = value;
            return self();
        }

        protected abstract B self();

        public abstract DomainCreate build();
    }
}
