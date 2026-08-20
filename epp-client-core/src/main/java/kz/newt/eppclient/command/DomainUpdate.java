package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.optional;
import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.EppXml;
import kz.newt.eppclient.response.EppResponses;

/** Базовые изменения домена из RFC 5731 и общие расширения KazNIC. */
public abstract non-sealed class DomainUpdate implements EppCommand<EppResponses.DomainUpdate> {
    private final EppSpecification specification;
    private final String name;
    private final Set<String> addedNameServers;
    private final Set<String> removedNameServers;
    private final Set<DomainContact> addedContacts;
    private final Set<DomainContact> removedContacts;
    private final Set<DomainStatus> addedStatuses;
    private final Set<DomainStatus> removedStatuses;
    private final String registrant;
    private final String newAuthInfo;
    private final ServerLocation serverLocation;
    private final String registrationPurpose;
    private final boolean additionalKzLawChanges;
    private final DnsSecUpdate dnsSec;
    private final boolean clearAuthInfo;

    protected DomainUpdate(Builder<?> builder, boolean additionalExtensionChanges) {
        specification = builder.specification();
        name = required(builder.name, "domain name");
        rejectOverlap(builder.addedNameServers, builder.removedNameServers, "Name server");
        rejectOverlap(builder.addedContacts, builder.removedContacts, "Domain contact");
        rejectOverlap(builder.addedStatuses, builder.removedStatuses, "Domain status");
        addedNameServers = immutable(builder.addedNameServers);
        removedNameServers = immutable(builder.removedNameServers);
        addedContacts = immutable(builder.addedContacts);
        removedContacts = immutable(builder.removedContacts);
        addedStatuses = immutable(builder.addedStatuses);
        removedStatuses = immutable(builder.removedStatuses);
        registrant = optional(builder.registrant);
        newAuthInfo = optional(builder.newAuthInfo);
        clearAuthInfo = builder.clearAuthInfo;
        if (newAuthInfo != null && clearAuthInfo)
            throw new IllegalArgumentException(
                    "Domain authInfo cannot be set and cleared at the same time");
        serverLocation = builder.serverLocation;
        registrationPurpose = DomainCreate.purpose(builder.registrationPurpose);
        dnsSec = builder.dnsSec;
        additionalKzLawChanges = additionalExtensionChanges;
        if (!hasCoreChanges() && !hasExtensions() && !additionalExtensionChanges) {
            throw new IllegalArgumentException("Enter at least one value to update");
        }
    }

    @Override
    public final String operation() {
        return "domain:update";
    }

    @Override
    public final Set<String> requiredExtensionUris() {
        Set<String> result = new LinkedHashSet<>();
        if (serverLocation != null) {
            result.add(EppXml.SERVER_LOCATION_EXTENSION_URI);
        }
        if (registrationPurpose != null || additionalKzLawChanges) {
            result.add(EppXml.KZ_LAW_EXTENSION_2_URI);
        }
        if (dnsSec != null) result.add(EppXml.DNSSEC_EXTENSION_URI);
        return Set.copyOf(result);
    }

    public final String name() {
        return name;
    }

    public final Set<String> addedNameServers() {
        return addedNameServers;
    }

    public final Set<String> removedNameServers() {
        return removedNameServers;
    }

    public final Set<DomainContact> addedContacts() {
        return addedContacts;
    }

    public final Set<DomainContact> removedContacts() {
        return removedContacts;
    }

    public final Set<DomainStatus> addedStatuses() {
        return addedStatuses;
    }

    public final Set<DomainStatus> removedStatuses() {
        return removedStatuses;
    }

    public final String registrant() {
        return registrant;
    }

    public final String newAuthInfo() {
        return newAuthInfo;
    }

    public final ServerLocation serverLocation() {
        return serverLocation;
    }

    public final String registrationPurpose() {
        return registrationPurpose;
    }

    public final DnsSecUpdate dnsSec() {
        return dnsSec;
    }

    public final boolean clearAuthInfo() {
        return clearAuthInfo;
    }

    public final boolean hasAdditions() {
        return !addedNameServers.isEmpty() || !addedContacts.isEmpty() || !addedStatuses.isEmpty();
    }

    public final boolean hasRemovals() {
        return !removedNameServers.isEmpty()
                || !removedContacts.isEmpty()
                || !removedStatuses.isEmpty();
    }

    public final boolean hasChanges() {
        return registrant != null || newAuthInfo != null || clearAuthInfo;
    }

    public final boolean hasCoreChanges() {
        return hasAdditions() || hasRemovals() || hasChanges();
    }

    public final boolean hasExtensions() {
        return serverLocation != null || registrationPurpose != null || dnsSec != null;
    }

    private static <T> Set<T> immutable(Set<T> values) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(values));
    }

    private static <T> void rejectOverlap(Set<T> added, Set<T> removed, String label) {
        Set<T> both = new LinkedHashSet<>(added);
        both.retainAll(removed);
        if (!both.isEmpty()) {
            throw new IllegalArgumentException(
                    label + " cannot be added and removed at the same time: " + both);
        }
    }

    @Override
    public final EppSpecification specification() {
        return specification;
    }

    public abstract static class Builder<B extends Builder<B>> extends EppCommandBuilder<B> {
        private String name;
        private final Set<String> addedNameServers = new LinkedHashSet<>();
        private final Set<String> removedNameServers = new LinkedHashSet<>();
        private final Set<DomainContact> addedContacts = new LinkedHashSet<>();
        private final Set<DomainContact> removedContacts = new LinkedHashSet<>();
        private final Set<DomainStatus> addedStatuses = new LinkedHashSet<>();
        private final Set<DomainStatus> removedStatuses = new LinkedHashSet<>();
        private String registrant;
        private String newAuthInfo;
        private ServerLocation serverLocation;
        private String registrationPurpose;
        private DnsSecUpdate dnsSec;
        private boolean clearAuthInfo;

        protected Builder(EppSpecification specification) {
            super(specification);
        }

        public final B name(String value) {
            name = value;
            return self();
        }

        public final B addNameServer(String value) {
            addedNameServers.add(required(value, "name server"));
            return self();
        }

        public final B removeNameServer(String value) {
            removedNameServers.add(required(value, "name server"));
            return self();
        }

        public final B addContact(DomainContactType type, String id) {
            addedContacts.add(new DomainContact(type, id));
            return self();
        }

        public final B removeContact(DomainContactType type, String id) {
            removedContacts.add(new DomainContact(type, id));
            return self();
        }

        public final B addStatus(DomainStatus value) {
            addedStatuses.add(Objects.requireNonNull(value, "domain status"));
            return self();
        }

        public final B removeStatus(DomainStatus value) {
            removedStatuses.add(Objects.requireNonNull(value, "domain status"));
            return self();
        }

        public final B registrant(String value) {
            registrant = value;
            return self();
        }

        public final B newAuthInfo(String value) {
            newAuthInfo = value;
            return self();
        }

        public final B clearAuthInfo() {
            clearAuthInfo = true;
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

        public final B dnsSec(DnsSecUpdate value) {
            dnsSec = value;
            return self();
        }

        public abstract DomainUpdate build();
    }
}
