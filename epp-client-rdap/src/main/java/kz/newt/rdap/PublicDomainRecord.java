package kz.newt.rdap;

import java.net.URI;
import java.time.Instant;
import java.util.List;

/**
 * Allowlisted public domain data. Registrant contacts, identifiers and raw protocol bodies are
 * deliberately absent from this model shared by the lookup screen and the WHOIS gateway.
 *
 * @param asciiName normalized A-label domain name
 * @param unicodeName display name derived from asciiName
 * @param statuses published domain statuses
 * @param events published, parseable domain events
 * @param nameservers published normalized nameserver names
 * @param delegationSigned published DNSSEC flag, or null when absent
 * @param dsData published DS records
 * @param registrarName published name of the entity with the registrar role, or empty
 * @param registrarId published registrar handle, or empty
 * @param source URI from which the public data was obtained
 * @param fetchedAt instant when this answer was received
 */
public record PublicDomainRecord(
        String asciiName,
        String unicodeName,
        List<String> statuses,
        List<Event> events,
        List<String> nameservers,
        Boolean delegationSigned,
        List<Ds> dsData,
        String registrarName,
        String registrarId,
        URI source,
        Instant fetchedAt) {
    /**
     * Copies collections so a cached record cannot be modified by its caller.
     *
     * @param asciiName normalized A-label domain name
     * @param unicodeName display name derived from asciiName
     * @param statuses published domain statuses
     * @param events published, parseable domain events
     * @param nameservers published normalized nameserver names
     * @param delegationSigned published DNSSEC flag, or null when absent
     * @param dsData published DS records
     * @param registrarName published name of the entity with the registrar role, or empty
     * @param registrarId published registrar handle, or empty
     * @param source URI from which the public data was obtained
     * @param fetchedAt instant when this answer was received
     */
    public PublicDomainRecord {
        statuses = List.copyOf(statuses);
        events = List.copyOf(events);
        nameservers = List.copyOf(nameservers);
        dsData = List.copyOf(dsData);
    }

    /**
     * Published domain event.
     *
     * @param action RDAP event action
     * @param date event timestamp
     */
    public record Event(String action, Instant date) {}

    /**
     * Published delegation signer record.
     *
     * @param keyTag key tag
     * @param algorithm DNSSEC algorithm
     * @param digestType digest type
     * @param digest hexadecimal digest
     */
    public record Ds(int keyTag, int algorithm, int digestType, String digest) {}
}
