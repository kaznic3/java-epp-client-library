package kz.newt.eppclient.response;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Typed domain:info data; authInfo is intentionally not exposed. {@code createdAtText} keeps the
 * crDate exactly as the server sent it, which registry documents (for example the KazNIC signature
 * manifest) must quote verbatim. Profile-specific extension data is available through {@link
 * #extension(Class)}.
 */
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
        LegalInfo legalInfo,
        String createdAtText,
        SecDnsInfo secDns,
        List<String> rgpStatuses,
        List<Object> extensions,
        List<NameServerAttribute> nameServerAttributes) {
    public DomainInfoResult {
        statuses = statuses == null ? List.of() : List.copyOf(statuses);
        contacts = contacts == null ? List.of() : List.copyOf(contacts);
        nameservers = nameservers == null ? List.of() : List.copyOf(nameservers);
        subordinateHosts = subordinateHosts == null ? List.of() : List.copyOf(subordinateHosts);
        createdAtText = createdAtText == null ? "" : createdAtText;
        rgpStatuses = rgpStatuses == null ? List.of() : List.copyOf(rgpStatuses);
        extensions = extensions == null ? List.of() : List.copyOf(extensions);
        nameServerAttributes =
                nameServerAttributes == null ? List.of() : List.copyOf(nameServerAttributes);
    }

    public DomainInfoResult(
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
            LegalInfo legalInfo,
            String createdAtText,
            SecDnsInfo secDns,
            List<String> rgpStatuses,
            List<Object> extensions) {
        this(
                name,
                roid,
                statuses,
                registrant,
                contacts,
                nameservers,
                subordinateHosts,
                sponsoringClientId,
                createdAt,
                updatedAt,
                expiresAt,
                legalInfo,
                createdAtText,
                secDns,
                rgpStatuses,
                extensions,
                List.of());
    }

    /** First extension datum of the given type returned by the selected profile. */
    public <T> Optional<T> extension(Class<T> type) {
        return extensions.stream().filter(type::isInstance).map(type::cast).findFirst();
    }

    public record Contact(String type, String id) {}

    /** RFC 5731 hostAttr name server, including optional glue addresses. */
    public record NameServerAttribute(String hostName, List<Address> addresses) {
        public NameServerAttribute {
            addresses = addresses == null ? List.of() : List.copyOf(addresses);
        }
    }

    public record Address(String value, String ipVersion) {}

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

    /** RFC 5910 secDNS:infData as published by the server; values are not re-validated. */
    public record SecDnsInfo(Integer maxSigLife, List<Ds> dsData, List<Key> keyData) {
        public SecDnsInfo {
            dsData = dsData == null ? List.of() : List.copyOf(dsData);
            keyData = keyData == null ? List.of() : List.copyOf(keyData);
        }
    }

    public record Ds(
            Integer keyTag, Integer algorithm, Integer digestType, String digest, Key keyData) {
        public Ds(Integer keyTag, Integer algorithm, Integer digestType, String digest) {
            this(keyTag, algorithm, digestType, digest, null);
        }
    }

    public record Key(Integer flags, Integer protocol, Integer algorithm, String publicKey) {}
}
