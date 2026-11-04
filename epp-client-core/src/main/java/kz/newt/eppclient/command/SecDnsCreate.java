package kz.newt.eppclient.command;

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
    public SecDnsCreate {
        SecDnsUpdate.maxSigLife(maxSigLife);
        dsData = CommandValidation.copy(dsData);
        keyData = CommandValidation.copy(keyData);
        if (dsData.isEmpty() == keyData.isEmpty())
            throw new IllegalArgumentException("secDNS:create needs either dsData or keyData");
    }

    public static SecDnsCreate ds(DsData... values) {
        return new SecDnsCreate(null, List.of(values), List.of());
    }
}
