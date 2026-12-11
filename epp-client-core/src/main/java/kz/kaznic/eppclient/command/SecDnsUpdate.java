package kz.kaznic.eppclient.command;

import java.util.List;

/**
 * RFC 5910 secDNS:update for domain:update. {@code removeAll} sends {@code <secDNS:all>true}; it
 * cannot be combined with individual removals. {@code urgent} asks the server for a high priority
 * change.
 *
 * @param urgent Whether the DNSSEC update is urgent.
 * @param removeAll Whether all DNSSEC data should be removed.
 * @param removeDs DS digest records to remove.
 * @param removeKeys DNSKEY records to remove.
 * @param addDs DS digest records to add.
 * @param addKeys DNSKEY records to add.
 * @param maxSigLife Maximum signature lifetime in seconds, when supplied.
 */
public record SecDnsUpdate(
        boolean urgent,
        boolean removeAll,
        List<DsData> removeDs,
        List<KeyData> removeKeys,
        List<DsData> addDs,
        List<KeyData> addKeys,
        Integer maxSigLife)
        implements CommandExtension {
    /**
     * Copies the record lists and validates the combination.
     *
     * @throws IllegalArgumentException if maxSigLife is not positive, removeAll is combined with
     *     listed removals, DS and key data interfaces are mixed, or no change is supplied
     * @throws NullPointerException if a list element is null
     */
    public SecDnsUpdate {
        removeDs = CommandValidation.copy(removeDs);
        removeKeys = CommandValidation.copy(removeKeys);
        addDs = CommandValidation.copy(addDs);
        addKeys = CommandValidation.copy(addKeys);
        maxSigLife(maxSigLife);
        if (removeAll && (!removeDs.isEmpty() || !removeKeys.isEmpty()))
            throw new IllegalArgumentException("secDNS:rem uses either all or a list of records");
        if ((!removeDs.isEmpty() || !addDs.isEmpty())
                && (!removeKeys.isEmpty() || !addKeys.isEmpty()))
            throw new IllegalArgumentException(
                    "Use either the DS data or the key data interface (RFC 5910 4.2)");
        if (!removeAll
                && removeDs.isEmpty()
                && removeKeys.isEmpty()
                && addDs.isEmpty()
                && addKeys.isEmpty()
                && maxSigLife == null)
            throw new IllegalArgumentException("secDNS:update has no changes");
    }

    /**
     * Creates an update that adds DS records.
     *
     * @param values one or more DS records
     * @return secDNS:update extension
     * @throws IllegalArgumentException if no records are given
     */
    public static SecDnsUpdate addDs(DsData... values) {
        return new SecDnsUpdate(
                false, false, List.of(), List.of(), List.of(values), List.of(), null);
    }

    /**
     * Creates an update that removes the listed DS records.
     *
     * @param values one or more DS records
     * @return secDNS:update extension
     * @throws IllegalArgumentException if no records are given
     */
    public static SecDnsUpdate removeDs(DsData... values) {
        return new SecDnsUpdate(
                false, false, List.of(values), List.of(), List.of(), List.of(), null);
    }

    /**
     * Creates an update that removes all DNSSEC data of the domain.
     *
     * @return secDNS:update extension with secDNS:all
     */
    public static SecDnsUpdate removeAllRecords() {
        return new SecDnsUpdate(false, true, List.of(), List.of(), List.of(), List.of(), null);
    }

    static void maxSigLife(Integer value) {
        if (value != null && value < 1)
            throw new IllegalArgumentException("maxSigLife must be a positive number of seconds");
    }
}
