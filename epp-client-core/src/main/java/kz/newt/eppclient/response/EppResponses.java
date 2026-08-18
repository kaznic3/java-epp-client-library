package kz.newt.eppclient.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import kz.newt.eppclient.EppXml;
import kz.newt.eppclient.command.ContactDisclosureField;

/** Public immutable response payloads for the supported EPP object mappings. */
public final class EppResponses {
    private EppResponses() {}

    public enum NoData implements EppResponseData {
        INSTANCE
    }

    public record Availability(
            String identifier, boolean available, String reason, String reasonLanguage) {
        public Availability(String identifier, boolean available, String reason) {
            this(identifier, available, reason, null);
        }
    }

    public record ObjectStatus(String value, String reason, String language) {
        public ObjectStatus(String value, String reason) {
            this(value, reason, null);
        }
    }

    public record PostalData(
            String type,
            String name,
            String organization,
            List<String> streets,
            String city,
            String province,
            String postalCode,
            String country) {
        public PostalData {
            streets = List.copyOf(streets);
        }
    }

    public record PhoneData(String number, String extension) {}

    public record AuthInfoData(String password, String roid) {
        @Override
        public String toString() {
            return "AuthInfoData[password=***, roid=" + roid + "]";
        }
    }

    public record DisclosureData(boolean allow, Set<ContactDisclosureField> fields) {
        public DisclosureData {
            fields = Set.copyOf(fields);
        }
    }

    public record ResidenceDetails(String country, String externalIdType, String externalIdValue) {
        /** externalIdValue содержит ИИН/БИН и не должен попадать в журналы. */
        @Override
        public String toString() {
            return "ResidenceDetails[country="
                    + country
                    + ", externalIdType="
                    + externalIdType
                    + ", externalIdValue=***]";
        }
    }

    public record DomainContactData(String type, String id) {}

    public record ContactCheck(List<Availability> items) implements EppResponseData {
        public ContactCheck {
            items = List.copyOf(items);
        }
    }

    public record ContactCreate(String id, Instant creationDate) implements EppResponseData {}

    public record ContactInfo(
            String id,
            String roid,
            List<ObjectStatus> statuses,
            List<PostalData> postalInfo,
            PhoneData voice,
            PhoneData fax,
            String email,
            AuthInfoData authInfo,
            String clientId,
            String creatorId,
            Instant creationDate,
            String updaterId,
            Instant updateDate,
            Instant transferDate,
            DisclosureData disclosure,
            ResidenceDetails residenceDetails)
            implements EppResponseData {
        public ContactInfo {
            statuses = List.copyOf(statuses);
            postalInfo = List.copyOf(postalInfo);
        }

        @Override
        public String toString() {
            return "ContactInfo[id="
                    + id
                    + ", roid="
                    + roid
                    + ", statuses="
                    + statuses
                    + ", postalInfo="
                    + postalInfo
                    + ", voice="
                    + voice
                    + ", fax="
                    + fax
                    + ", email="
                    + email
                    + ", authInfo=***, clientId="
                    + clientId
                    + ", creatorId="
                    + creatorId
                    + ", creationDate="
                    + creationDate
                    + ", updaterId="
                    + updaterId
                    + ", updateDate="
                    + updateDate
                    + ", transferDate="
                    + transferDate
                    + ", disclosure="
                    + disclosure
                    + ", residenceDetails="
                    + residenceDetails
                    + "]";
        }
    }

    public record ContactTransfer(
            String id,
            String transferStatus,
            String requestingClientId,
            Instant requestDate,
            String actionClientId,
            Instant actionDate)
            implements EppResponseData {}

    public record ContactUpdate() implements EppResponseData {}

    public record ContactDelete() implements EppResponseData {}

    public record DomainCheck(List<Availability> items) implements EppResponseData {
        public DomainCheck {
            items = List.copyOf(items);
        }
    }

    public record DomainCreate(String name, Instant creationDate, LocalDate expirationDate)
            implements EppResponseData {}

    public record DomainInfo(
            String name,
            String roid,
            List<ObjectStatus> statuses,
            String registrant,
            List<DomainContactData> contacts,
            List<String> nameServers,
            List<String> subordinateHosts,
            String clientId,
            String creatorId,
            Instant creationDate,
            String updaterId,
            Instant updateDate,
            LocalDate expirationDate,
            Instant transferDate,
            String authInfo,
            DomainExtensions extensions)
            implements EppResponseData {
        public DomainInfo {
            statuses = List.copyOf(statuses);
            contacts = List.copyOf(contacts);
            nameServers = List.copyOf(nameServers);
            subordinateHosts = List.copyOf(subordinateHosts);
        }

        @Override
        public String toString() {
            return "DomainInfo[name="
                    + name
                    + ", roid="
                    + roid
                    + ", statuses="
                    + statuses
                    + ", registrant="
                    + registrant
                    + ", contacts="
                    + contacts
                    + ", nameServers="
                    + nameServers
                    + ", subordinateHosts="
                    + subordinateHosts
                    + ", clientId="
                    + clientId
                    + ", creatorId="
                    + creatorId
                    + ", creationDate="
                    + creationDate
                    + ", updaterId="
                    + updaterId
                    + ", updateDate="
                    + updateDate
                    + ", expirationDate="
                    + expirationDate
                    + ", transferDate="
                    + transferDate
                    + ", authInfo=***, extensions="
                    + extensions
                    + "]";
        }
    }

    public record DomainRenew(String name, LocalDate expirationDate) implements EppResponseData {}

    public record DomainTransfer(
            String name,
            String transferStatus,
            String requestingClientId,
            Instant requestDate,
            String actionClientId,
            Instant actionDate,
            LocalDate expirationDate)
            implements EppResponseData {}

    public record DomainUpdate(List<String> digitalSignatureHashes) implements EppResponseData {
        public DomainUpdate {
            digitalSignatureHashes = List.copyOf(digitalSignatureHashes);
        }
    }

    public record DomainDelete() implements EppResponseData {}

    public record HostCheck(List<Availability> items) implements EppResponseData {
        public HostCheck {
            items = List.copyOf(items);
        }
    }

    public record HostAddressData(String ipVersion, String address) {}

    public record HostInfo(
            String name,
            String roid,
            List<ObjectStatus> statuses,
            List<HostAddressData> addresses,
            String clientId,
            String creatorId,
            Instant creationDate,
            String updaterId,
            Instant updateDate,
            Instant transferDate)
            implements EppResponseData {
        public HostInfo {
            statuses = List.copyOf(statuses);
            addresses = List.copyOf(addresses);
        }
    }

    public record HostCreate(String name, Instant creationDate) implements EppResponseData {}

    public record HostUpdate() implements EppResponseData {}

    public record HostDelete() implements EppResponseData {}

    public record LockedDomain(String name, int period, BigDecimal amount) {}

    public record AccountInfo(
            BigDecimal balance,
            BigDecimal creditLimit,
            BigDecimal lockedAmount,
            List<LockedDomain> lockedDomains)
            implements EppResponseData {
        public AccountInfo {
            lockedDomains = List.copyOf(lockedDomains);
        }
    }

    public sealed interface PollEvent
            permits DomainChanged, DomainDeleted, PendingAction, TransferEvent, UnknownPollEvent {}

    public record DomainChanged(
            String name,
            Instant operationDate,
            List<ObjectStatus> addedStatuses,
            List<ObjectStatus> removedStatuses)
            implements PollEvent {
        public DomainChanged {
            addedStatuses = List.copyOf(addedStatuses);
            removedStatuses = List.copyOf(removedStatuses);
        }
    }

    public record DomainDeleted(String name, Instant operationDate) implements PollEvent {}

    public record PendingAction(
            String objectType,
            String identifier,
            boolean successful,
            String clientTransactionId,
            String serverTransactionId,
            Instant actionDate)
            implements PollEvent {}

    public record TransferEvent(
            String objectType,
            String identifier,
            String transferStatus,
            String requestingClientId,
            Instant requestDate,
            String actionClientId,
            Instant actionDate)
            implements PollEvent {}

    public record UnknownPollEvent(String namespace, String localName, String xml)
            implements PollEvent {
        @Override
        public String toString() {
            return "UnknownPollEvent[namespace="
                    + namespace
                    + ", localName="
                    + localName
                    + ", xml="
                    + EppXml.redactSecrets(xml)
                    + "]";
        }
    }

    public record Poll(PollEvent event) implements EppResponseData {}

    public record PollAck() implements EppResponseData {}

    public record RawResponse(String responseDataXml, String extensionXml)
            implements EppResponseData {
        @Override
        public String toString() {
            return "RawResponse[responseDataXml="
                    + EppXml.redactSecrets(responseDataXml)
                    + ", extensionXml="
                    + EppXml.redactSecrets(extensionXml)
                    + "]";
        }
    }

    public record RgpRestore(String status) implements EppResponseData {}

    public record DnsSecKeyData(int flags, int protocol, int algorithm, String publicKey) {}

    public record DnsSecDsData(
            int keyTag, int algorithm, int digestType, String digest, DnsSecKeyData keyData) {}

    public record DnsSecInfo(
            Integer maxSignatureLifetime, List<DnsSecDsData> dsData, List<DnsSecKeyData> keyData) {
        public DnsSecInfo {
            dsData = List.copyOf(dsData);
            keyData = List.copyOf(keyData);
        }
    }

    public record ServerLocation(String street, String city, String province) {}

    public record DomainExtensions(
            ServerLocation serverLocation,
            String registrationPurpose,
            List<String> digitalSignatureHashes,
            List<String> rgpStatuses,
            DnsSecInfo dnsSec) {
        public DomainExtensions {
            digitalSignatureHashes = List.copyOf(digitalSignatureHashes);
            rgpStatuses = List.copyOf(rgpStatuses);
        }
    }
}
