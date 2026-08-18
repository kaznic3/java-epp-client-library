package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.optional;
import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import kz.newt.eppclient.response.EppResponses;

/** Изменение адресов, статусов или имени хост-объекта. */
public abstract non-sealed class HostUpdate implements EppCommand<EppResponses.HostUpdate> {
    private final String name;
    private final Set<HostAddress> addedAddresses;
    private final Set<HostAddress> removedAddresses;
    private final Set<HostStatus> addedStatuses;
    private final Set<HostStatus> removedStatuses;
    private final String newName;

    protected HostUpdate(Builder<?> builder) {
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
    public final String operation() {
        return "host:update";
    }

    public final String name() {
        return name;
    }

    public final Set<HostAddress> addedAddresses() {
        return addedAddresses;
    }

    public final Set<HostAddress> removedAddresses() {
        return removedAddresses;
    }

    public final Set<HostStatus> addedStatuses() {
        return addedStatuses;
    }

    public final Set<HostStatus> removedStatuses() {
        return removedStatuses;
    }

    public final String newName() {
        return newName;
    }

    public final boolean hasAdditions() {
        return !addedAddresses.isEmpty() || !addedStatuses.isEmpty();
    }

    public final boolean hasRemovals() {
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

    public abstract static class Builder<B extends Builder<B>> {
        private String name;
        private final Set<HostAddress> addedAddresses = new LinkedHashSet<>();
        private final Set<HostAddress> removedAddresses = new LinkedHashSet<>();
        private final Set<HostStatus> addedStatuses = new LinkedHashSet<>();
        private final Set<HostStatus> removedStatuses = new LinkedHashSet<>();
        private String newName;

        protected Builder() {}

        public final B name(String value) {
            name = value;
            return self();
        }

        public final B addAddress(IpVersion version, String value) {
            addedAddresses.add(new HostAddress(version, value));
            return self();
        }

        public final B removeAddress(IpVersion version, String value) {
            removedAddresses.add(new HostAddress(version, value));
            return self();
        }

        public final B addStatus(HostStatus value) {
            addedStatuses.add(Objects.requireNonNull(value, "host status"));
            return self();
        }

        public final B removeStatus(HostStatus value) {
            removedStatuses.add(Objects.requireNonNull(value, "host status"));
            return self();
        }

        public final B newName(String value) {
            newName = value;
            return self();
        }

        protected abstract B self();

        public abstract HostUpdate build();
    }
}
