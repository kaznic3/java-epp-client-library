package kz.newt.eppclient.response;

import java.time.Instant;
import java.util.List;

/** Typed domain:info data; authInfo is intentionally not exposed. */
public record DomainInfoResult(
        String name,
        String roid,
        List<String> statuses,
        String registrant,
        List<Contact> contacts,
        List<String> nameservers,
        List<String> subordinateHosts,
        String sponsoringClientId,
        Instant createdAt,
        Instant updatedAt,
        Instant expiresAt,
        LegalInfo legalInfo) {
    public DomainInfoResult {
        statuses = statuses == null ? List.of() : List.copyOf(statuses);
        contacts = contacts == null ? List.of() : List.copyOf(contacts);
        nameservers = nameservers == null ? List.of() : List.copyOf(nameservers);
        subordinateHosts = subordinateHosts == null ? List.of() : List.copyOf(subordinateHosts);
    }

    public record Contact(String type, String id) {}

    /** KazNIC kz-law-ext data; null when the selected profile or the server does not provide it. */
    public record LegalInfo(String registrationPurpose, List<SignatureHash> signatures) {
        public LegalInfo {
            registrationPurpose = registrationPurpose == null ? "" : registrationPurpose;
            signatures = signatures == null ? List.of() : List.copyOf(signatures);
        }
    }

    /** The server returns only the SHA-256 of a registrant signature, never the CMS itself. */
    public record SignatureHash(
            String actionType, String docSpecAlg, String signerRole, String sha256) {}
}
