package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Objects;

/** DS record represented by RFC 5910 secDNS:dsData, optionally with validating key data. */
public record DnsSecDsData(
        int keyTag, int algorithm, int digestType, String digest, DnsSecKeyData keyData) {
    public DnsSecDsData {
        DnsSecKeyData.unsignedShort(keyTag, "DNSSEC key tag");
        DnsSecKeyData.unsignedByte(algorithm, "DNSSEC algorithm");
        DnsSecKeyData.unsignedByte(digestType, "DNSSEC digest type");
        digest = required(digest, "DNSSEC digest").replaceAll("\\s+", "").toUpperCase();
        if (!digest.matches("(?:[0-9A-F]{2})+"))
            throw new IllegalArgumentException(
                    "DNSSEC digest must be non-empty even-length hexadecimal");
    }

    /**
     * RFC 5910 identifies DS data by the four DS fields; optional keyData is validation material.
     */
    @Override
    public boolean equals(Object other) {
        return this == other
                || other instanceof DnsSecDsData value
                        && keyTag == value.keyTag
                        && algorithm == value.algorithm
                        && digestType == value.digestType
                        && digest.equals(value.digest);
    }

    @Override
    public int hashCode() {
        return Objects.hash(keyTag, algorithm, digestType, digest);
    }
}
