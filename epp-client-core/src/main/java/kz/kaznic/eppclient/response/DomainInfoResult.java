package kz.kaznic.eppclient.response;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Typed domain:info data; authorization information is intentionally excluded. {@code
 * createdAtText} preserves the registry's original time representation. Profile-specific extension
 * data is available through {@link #extension(Class)}.
 *
 * @param name Domain name returned by the registry.
 * @param roid Registry object identifier assigned by the server.
 * @param statuses Statuses currently assigned to the domain.
 * @param registrant Registrant contact identifier.
 * @param contacts Administrative, billing, and technical contact references.
 * @param nameservers Host object nameservers associated with the domain.
 * @param subordinateHosts Host objects subordinate to the domain.
 * @param sponsoringClientId Identifier of the sponsoring registrar.
 * @param createdAt Domain creation timestamp.
 * @param updatedAt Most recent domain update timestamp, when provided.
 * @param expiresAt Domain expiration timestamp, when provided.
 * @param legalInfo .KZ registry legal information, when returned.
 * @param createdAtText Original creation-time text returned by the registry.
 * @param secDns DNSSEC data returned for the domain.
 * @param rgpStatuses Redemption Grace Period statuses returned by the server.
 * @param extensions Profile-specific extension values returned with the domain.
 * @param nameServerAttributes Host attributes and addresses returned for the domain.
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
    /**
     * Copies response lists, replaces null lists with empty lists, and preserves absent scalar
     * values. A missing creation-time text becomes an empty string.
     *
     * @throws NullPointerException if a supplied list contains null
     */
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

    /**
     * Creates a response without host attribute nameservers.
     *
     * @param name Domain name returned by the registry.
     * @param roid Registry object identifier assigned by the server.
     * @param statuses Statuses currently assigned to the domain.
     * @param registrant Registrant contact identifier.
     * @param contacts Administrative, billing, and technical contact references.
     * @param nameservers Host object nameservers associated with the domain.
     * @param subordinateHosts Host objects subordinate to the domain.
     * @param sponsoringClientId Identifier of the sponsoring registrar.
     * @param createdAt Domain creation timestamp.
     * @param updatedAt Most recent domain update timestamp, when provided.
     * @param expiresAt Domain expiration timestamp, when provided.
     * @param legalInfo .KZ registry legal information, when returned.
     * @param createdAtText Original creation-time text returned by the registry.
     * @param secDns DNSSEC data returned for the domain.
     * @param rgpStatuses Redemption Grace Period statuses returned by the server.
     * @param extensions Profile-specific extension values returned with the domain.
     * @throws NullPointerException if a supplied list contains null
     */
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

    /**
     * First extension datum of the requested type returned by the selected profile.
     *
     * @param <T> extension value type
     * @param type class token used to select the extension
     * @return the first matching extension, or empty when none was returned
     */
    public <T> Optional<T> extension(Class<T> type) {
        return extensions.stream().filter(type::isInstance).map(type::cast).findFirst();
    }

    /**
     * Contact reference returned for a domain.
     *
     * @param type contact role, such as admin, billing, or tech
     * @param id client identifier of the contact object
     */
    public record Contact(String type, String id) {}

    /**
     * RFC 5731 hostAttr name server, including optional glue addresses.
     *
     * @param hostName host name included as an external name server
     * @param addresses glue IP addresses supplied for the host
     */
    public record NameServerAttribute(String hostName, List<Address> addresses) {
        /**
         * Copies glue addresses, treating a missing address list as empty.
         *
         * @throws NullPointerException if a supplied list contains null
         */
        public NameServerAttribute {
            addresses = addresses == null ? List.of() : List.copyOf(addresses);
        }
    }

    /**
     * IP address and address family returned by the registry.
     *
     * @param value text value of the IP address
     * @param ipVersion address family, either IPv4 or IPv6
     */
    public record Address(String value, String ipVersion) {}

    /**
     * kz-law-ext data of the .KZ registry; null when the selected profile or the server does not
     * provide it.
     *
     * @param registrationPurpose registration purpose recorded for the domain
     * @param signatures hashes and metadata for submitted registrant signatures
     */
    public record LegalInfo(String registrationPurpose, List<SignatureHash> signatures) {
        /**
         * Copies signature metadata and maps an absent purpose to an empty string.
         *
         * @throws NullPointerException if a supplied list contains null
         */
        public LegalInfo {
            registrationPurpose = registrationPurpose == null ? "" : registrationPurpose;
            signatures = signatures == null ? List.of() : List.copyOf(signatures);
        }
    }

    /**
     * The server returns only the SHA-256 of a registrant signature, never the CMS itself.
     *
     * @param actionType signature action type
     * @param docSpecAlg document canonicalization algorithm identifier
     * @param signerRole role assigned to the signer
     * @param sha256 SHA-256 digest of the signature document
     */
    public record SignatureHash(
            String actionType, String docSpecAlg, String signerRole, String sha256) {}

    /**
     * RFC 5910 secDNS:infData as published by the server; values are not re-validated.
     *
     * @param maxSigLife maximum signature lifetime in seconds, when supplied
     * @param dsData DS digest records published for the domain
     * @param keyData DNSKEY records published for the domain
     */
    public record SecDnsInfo(Integer maxSigLife, List<Ds> dsData, List<Key> keyData) {
        /**
         * Copies DNSSEC records, treating absent lists as empty.
         *
         * @throws NullPointerException if a supplied list contains null
         */
        public SecDnsInfo {
            dsData = dsData == null ? List.of() : List.copyOf(dsData);
            keyData = keyData == null ? List.of() : List.copyOf(keyData);
        }
    }

    /**
     * DS digest information returned by the registry.
     *
     * @param keyTag DNSKEY key tag
     * @param algorithm DNSKEY algorithm number
     * @param digestType digest algorithm number
     * @param digest digest of the DNSKEY record
     * @param keyData related DNSKEY data, when returned
     */
    public record Ds(
            Integer keyTag, Integer algorithm, Integer digestType, String digest, Key keyData) {
        /**
         * Creates a DS response value without embedded DNSKEY data.
         *
         * @param keyTag DNSKEY key tag returned by the registry
         * @param algorithm DNSKEY algorithm number
         * @param digestType digest algorithm number
         * @param digest digest text returned by the registry
         */
        public Ds(Integer keyTag, Integer algorithm, Integer digestType, String digest) {
            this(keyTag, algorithm, digestType, digest, null);
        }
    }

    /**
     * DNSKEY record returned by the registry.
     *
     * @param flags DNSKEY flags value
     * @param protocol DNSKEY protocol value
     * @param algorithm DNSKEY algorithm value
     * @param publicKey base64-encoded DNSKEY public key
     */
    public record Key(Integer flags, Integer protocol, Integer algorithm, String publicKey) {}
}
