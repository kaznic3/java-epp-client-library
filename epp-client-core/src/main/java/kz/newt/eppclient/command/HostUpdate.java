package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.optional;
import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** Изменение адресов, статусов или имени хост-объекта. */
public final class HostUpdate implements EppCommand<EppResponses.HostUpdate> {
    private final EppSpecification specification;
    private final String name;
    private final Set<HostAddress> addedAddresses;
    private final Set<HostAddress> removedAddresses;
    private final Set<HostStatus> addedStatuses;
    private final Set<HostStatus> removedStatuses;
    private final String newName;

    private HostUpdate(Builder builder) {
        specification = builder.specification();
        name = required(builder.name, "host name");
        rejectOverlap(builder.addedAddresses, builder.removedAddresses, "Host address");
        rejectOverlap(builder.addedStatuses, builder.removedStatuses, "Host status");
        addedAddresses = immutable(builder.addedAddresses);
        removedAddresses = immutable(builder.removedAddresses);
        addedStatuses = immutable(builder.addedStatuses);
        removedStatuses = immutable(builder.removedStatuses);
        newName = optional(builder.newName);
        if (!hasAdditions() && !hasRemovals() && newName == null) {
            throw new IllegalArgumentException("Enter at least one value to update");
        }
    }

    @Override
    public String operation() {
        return "host:update";
    }

    public String name() {
        return name;
    }

    public Set<HostAddress> addedAddresses() {
        return addedAddresses;
    }

    public Set<HostAddress> removedAddresses() {
        return removedAddresses;
    }

    public Set<HostStatus> addedStatuses() {
        return addedStatuses;
    }

    public Set<HostStatus> removedStatuses() {
        return removedStatuses;
    }

    public String newName() {
        return newName;
    }

    public boolean hasAdditions() {
        return !addedAddresses.isEmpty() || !addedStatuses.isEmpty();
    }

    public boolean hasRemovals() {
        return !removedAddresses.isEmpty() || !removedStatuses.isEmpty();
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
    public EppSpecification specification() {
        return specification;
    }

    public static final class Builder extends EppCommandBuilder<Builder> {
        private String name;
        private final Set<HostAddress> addedAddresses = new LinkedHashSet<>();
        private final Set<HostAddress> removedAddresses = new LinkedHashSet<>();
        private final Set<HostStatus> addedStatuses = new LinkedHashSet<>();
        private final Set<HostStatus> removedStatuses = new LinkedHashSet<>();
        private String newName;

        public Builder(EppSpecification specification) {
            super(specification);
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder addAddress(IpVersion version, String value) {
            addedAddresses.add(new HostAddress(version, value));
            return this;
        }

        public Builder removeAddress(IpVersion version, String value) {
            removedAddresses.add(new HostAddress(version, value));
            return this;
        }

        public Builder addStatus(HostStatus value) {
            addedStatuses.add(Objects.requireNonNull(value, "host status"));
            return this;
        }

        public Builder removeStatus(HostStatus value) {
            removedStatuses.add(Objects.requireNonNull(value, "host status"));
            return this;
        }

        public Builder newName(String value) {
            newName = value;
            return this;
        }

        public HostUpdate build() {
            return new HostUpdate(this);
        }
    }
}
