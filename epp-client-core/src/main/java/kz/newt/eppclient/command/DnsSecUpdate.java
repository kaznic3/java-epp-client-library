package kz.newt.eppclient.command;

import java.util.LinkedHashSet;
import java.util.Set;

/** RFC 5910 DNSSEC remove/add/change payload for domain:update. */
public final class DnsSecUpdate {
    private final boolean urgent;
    private final boolean removeAll;
    private final Set<DnsSecDsData> removedDsData;
    private final Set<DnsSecKeyData> removedKeyData;
    private final Set<DnsSecDsData> addedDsData;
    private final Set<DnsSecKeyData> addedKeyData;
    private final Integer maxSignatureLifetime;

    private DnsSecUpdate(Builder builder) {
        urgent = builder.urgent;
        removeAll = builder.removeAll;
        maxSignatureLifetime = DnsSecCreate.positive(builder.maxSignatureLifetime);
        if (removeAll && (!builder.removedDsData.isEmpty() || !builder.removedKeyData.isEmpty())) {
            throw new IllegalArgumentException(
                    "DNSSEC remove-all cannot be combined with individual removals");
        }
        boolean usesDs = !builder.removedDsData.isEmpty() || !builder.addedDsData.isEmpty();
        boolean usesKeys = !builder.removedKeyData.isEmpty() || !builder.addedKeyData.isEmpty();
        if (usesDs && usesKeys)
            throw new IllegalArgumentException(
                    "DNSSEC DS Data and Key Data interfaces cannot be mixed");
        rejectOverlap(builder.removedDsData, builder.addedDsData, "DNSSEC DS data");
        rejectOverlap(builder.removedKeyData, builder.addedKeyData, "DNSSEC key data");
        removedDsData = Set.copyOf(builder.removedDsData);
        removedKeyData = Set.copyOf(builder.removedKeyData);
        addedDsData = Set.copyOf(builder.addedDsData);
        addedKeyData = Set.copyOf(builder.addedKeyData);
        if (!removeAll && !usesDs && !usesKeys && maxSignatureLifetime == null) {
            throw new IllegalArgumentException("Enter at least one DNSSEC update value");
        }
    }

    public boolean urgent() {
        return urgent;
    }

    public boolean removeAll() {
        return removeAll;
    }

    public Set<DnsSecDsData> removedDsData() {
        return removedDsData;
    }

    public Set<DnsSecKeyData> removedKeyData() {
        return removedKeyData;
    }

    public Set<DnsSecDsData> addedDsData() {
        return addedDsData;
    }

    public Set<DnsSecKeyData> addedKeyData() {
        return addedKeyData;
    }

    public Integer maxSignatureLifetime() {
        return maxSignatureLifetime;
    }

    public boolean hasRemovals() {
        return removeAll || !removedDsData.isEmpty() || !removedKeyData.isEmpty();
    }

    public boolean hasAdditions() {
        return !addedDsData.isEmpty() || !addedKeyData.isEmpty();
    }

    private static <T> void rejectOverlap(Set<T> removed, Set<T> added, String name) {
        Set<T> both = new LinkedHashSet<>(removed);
        both.retainAll(added);
        if (!both.isEmpty())
            throw new IllegalArgumentException(
                    name + " cannot be added and removed at the same time: " + both);
    }

    public static final class Builder {
        private boolean urgent;
        private boolean removeAll;
        private final Set<DnsSecDsData> removedDsData = new LinkedHashSet<>();
        private final Set<DnsSecKeyData> removedKeyData = new LinkedHashSet<>();
        private final Set<DnsSecDsData> addedDsData = new LinkedHashSet<>();
        private final Set<DnsSecKeyData> addedKeyData = new LinkedHashSet<>();
        private Integer maxSignatureLifetime;

        public Builder urgent(boolean value) {
            urgent = value;
            return this;
        }

        public Builder removeAll() {
            removeAll = true;
            return this;
        }

        public Builder removeDsData(DnsSecDsData value) {
            removedDsData.add(value);
            return this;
        }

        public Builder removeKeyData(DnsSecKeyData value) {
            removedKeyData.add(value);
            return this;
        }

        public Builder addDsData(DnsSecDsData value) {
            addedDsData.add(value);
            return this;
        }

        public Builder addKeyData(DnsSecKeyData value) {
            addedKeyData.add(value);
            return this;
        }

        public Builder maxSignatureLifetime(int value) {
            maxSignatureLifetime = value;
            return this;
        }

        public DnsSecUpdate build() {
            return new DnsSecUpdate(this);
        }
    }
}
