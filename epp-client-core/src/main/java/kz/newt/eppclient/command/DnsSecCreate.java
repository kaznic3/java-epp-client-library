package kz.newt.eppclient.command;

import java.util.LinkedHashSet;
import java.util.Set;

/** Optional DNSSEC data attached to domain:create. */
public final class DnsSecCreate {
    private final Integer maxSignatureLifetime;
    private final Set<DnsSecDsData> dsData;
    private final Set<DnsSecKeyData> keyData;

    private DnsSecCreate(Builder builder) {
        maxSignatureLifetime = positive(builder.maxSignatureLifetime);
        if (!builder.dsData.isEmpty() && !builder.keyData.isEmpty()) {
            throw new IllegalArgumentException(
                    "DNSSEC DS Data and Key Data interfaces cannot be mixed");
        }
        dsData = Set.copyOf(builder.dsData);
        keyData = Set.copyOf(builder.keyData);
        if (maxSignatureLifetime == null && dsData.isEmpty() && keyData.isEmpty()) {
            throw new IllegalArgumentException("Enter at least one DNSSEC create value");
        }
    }

    public Integer maxSignatureLifetime() {
        return maxSignatureLifetime;
    }

    public Set<DnsSecDsData> dsData() {
        return dsData;
    }

    public Set<DnsSecKeyData> keyData() {
        return keyData;
    }

    static Integer positive(Integer value) {
        if (value != null && value < 1)
            throw new IllegalArgumentException("DNSSEC maxSigLife must be at least 1");
        return value;
    }

    public static final class Builder {
        private Integer maxSignatureLifetime;
        private final Set<DnsSecDsData> dsData = new LinkedHashSet<>();
        private final Set<DnsSecKeyData> keyData = new LinkedHashSet<>();

        public Builder maxSignatureLifetime(int value) {
            maxSignatureLifetime = value;
            return this;
        }

        public Builder addDsData(DnsSecDsData value) {
            dsData.add(value);
            return this;
        }

        public Builder addKeyData(DnsSecKeyData value) {
            keyData.add(value);
            return this;
        }

        public DnsSecCreate build() {
            return new DnsSecCreate(this);
        }
    }
}
