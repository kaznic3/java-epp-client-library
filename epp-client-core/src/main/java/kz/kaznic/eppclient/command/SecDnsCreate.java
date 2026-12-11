package kz.kaznic.eppclient.command;

import java.util.List;

/**
 * RFC 5910 secDNS:create for domain:create. Exactly one interface is used per command: DS data
 * (optionally with key data) or key data alone.
 *
 * @param maxSigLife Maximum signature lifetime in seconds, when supplied.
 * @param dsData DS digest records to publish.
 * @param keyData DNSKEY records to publish.
 */
public record SecDnsCreate(Integer maxSigLife, List<DsData> dsData, List<KeyData> keyData)
        implements CommandExtension {
    /**
     * Copies the record lists and checks that exactly one interface is used.
     *
     * @throws IllegalArgumentException if maxSigLife is not positive, or both or neither of the
     *     record lists are empty
     * @throws NullPointerException if a list element is null
     */
    public SecDnsCreate {
        SecDnsUpdate.maxSigLife(maxSigLife);
        dsData = CommandValidation.copy(dsData);
        keyData = CommandValidation.copy(keyData);
        if (dsData.isEmpty() == keyData.isEmpty())
            throw new IllegalArgumentException("secDNS:create needs either dsData or keyData");
    }

    /**
     * Creates an extension that publishes DS records without a signature lifetime.
     *
     * @param values one or more DS records
     * @return secDNS:create extension
     * @throws IllegalArgumentException if no records are given
     */
    public static SecDnsCreate ds(DsData... values) {
        return new SecDnsCreate(null, List.of(values), List.of());
    }
}
