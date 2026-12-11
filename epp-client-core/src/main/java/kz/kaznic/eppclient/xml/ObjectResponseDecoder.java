package kz.kaznic.eppclient.xml;

import static kz.kaznic.eppclient.xml.EppResponseValues.instant;
import static kz.kaznic.eppclient.xml.EppResponseValues.requiredData;
import static kz.kaznic.eppclient.xml.EppResponseValues.requiredInstant;
import static kz.kaznic.eppclient.xml.EppResponseValues.requiredText;
import static kz.kaznic.eppclient.xml.EppResponseValues.text;
import static kz.kaznic.eppclient.xml.EppResponseValues.value;
import static kz.kaznic.eppclient.xml.EppResponseValues.verifyIdentifier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import kz.kaznic.eppclient.EppClientException;
import kz.kaznic.eppclient.command.HostAddress;
import kz.kaznic.eppclient.command.HostInfo;
import kz.kaznic.eppclient.command.ResidenceDetails;
import kz.kaznic.eppclient.response.ContactCreateResult;
import kz.kaznic.eppclient.response.ContactInfoResult;
import kz.kaznic.eppclient.response.DomainInfoResult;
import kz.kaznic.eppclient.response.HostInfoResult;
import kz.kaznic.eppclient.response.TransferResult;

/**
 * Typed data of the standard contact, domain and host responses (RFC 5731-5733). Profile hooks
 * receive the raw extension values and are called only once the object data is present.
 */
final class ObjectResponseDecoder {
    private ObjectResponseDecoder() {}

    static ContactCreateResult contactCreate(EppWire.Response response) throws EppClientException {
        ContactWire.CreateData created = value(response.resData, ContactWire.CreateData.class);
        if (created == null) {
            throw new EppClientException(
                    "Successful contact:create response has no contact:creData");
        }
        return new ContactCreateResult(created.id, requiredInstant(created.createdAt, "crDate"));
    }

    static ContactInfoResult contactInfo(
            EppWire.Response response, Function<List<Object>, ResidenceDetails> residence)
            throws EppClientException {
        ContactWire.InfoData info = value(response.resData, ContactWire.InfoData.class);
        if (info == null) {
            throw new EppClientException("Successful contact:info response has no contact:infData");
        }
        ContactWire.PostalInfo postal =
                info.postal.stream()
                        .filter(item -> "int".equals(item.type))
                        .findFirst()
                        .orElseGet(() -> info.postal.stream().findFirst().orElse(null));
        ContactWire.Address address = postal == null ? null : postal.addr;
        return new ContactInfoResult(
                text(info.id),
                text(info.roid),
                postal == null ? "" : text(postal.name),
                postal == null ? "" : text(postal.organization),
                address == null ? List.of() : address.streets,
                address == null ? "" : text(address.city),
                address == null ? "" : text(address.province),
                address == null ? "" : text(address.postalCode),
                address == null ? "" : text(address.country),
                info.voice == null ? "" : text(info.voice.number),
                info.fax == null ? "" : text(info.fax.number),
                text(info.email),
                residence.apply(extensionValues(response)),
                codes(info.statuses, status -> status.code),
                text(info.sponsoringClientId));
    }

    static DomainInfoResult domainInfo(
            EppWire.Response response,
            Function<List<Object>, DomainInfoResult.LegalInfo> legal,
            Function<List<Object>, List<Object>> profileData)
            throws EppClientException {
        DomainWire.InfoData info = value(response.resData, DomainWire.InfoData.class);
        if (info == null) {
            throw new EppClientException("Successful domain:info response has no domain:infData");
        }
        List<Object> extensions = extensionValues(response);
        var rgp = value(response.extension, RgpWire.InfoData.class);
        return new DomainInfoResult(
                text(info.name),
                text(info.roid),
                codes(info.statuses, status -> status.code),
                text(info.registrant),
                info.contacts.stream()
                        .map(
                                contact ->
                                        new DomainInfoResult.Contact(
                                                text(contact.type), text(contact.id)))
                        .toList(),
                info.ns == null ? List.of() : info.ns.hostNames(),
                info.hosts,
                text(info.sponsoringClientId),
                instant(info.createdAt),
                instant(info.updatedAt),
                instant(info.expiresAt),
                legal.apply(extensions),
                text(info.createdAt).trim(),
                secDnsInfo(value(response.extension, SecDnsWire.InfoData.class)),
                rgp == null ? List.of() : codes(rgp.statuses, status -> status.code),
                profileData.apply(extensions),
                info.ns == null
                        ? List.of()
                        : info.ns.hostAttributes.stream()
                                .map(ObjectResponseDecoder::nameServerAttribute)
                                .toList());
    }

    static HostInfoResult hostInfo(EppWire.Response response, HostInfo command)
            throws EppClientException {
        var data = requiredData(response, HostWire.InfoData.class);
        verifyIdentifier(command.name(), data.name, true);
        List<HostAddress> addresses = new ArrayList<>();
        for (var address : data.addresses)
            addresses.add(
                    new HostAddress(
                            requiredText(address.value, "host address"), address.ipVersion));
        return new HostInfoResult(
                data.name,
                text(data.roid),
                data.statuses.stream().map(status -> text(status.code)).toList(),
                addresses,
                text(data.sponsoringClient),
                instant(data.createdAt),
                instant(data.updatedAt));
    }

    static TransferResult transfer(DomainWire.TransferData data) throws EppClientException {
        return new TransferResult(
                text(data.name),
                text(data.status),
                text(data.requestedBy),
                instant(data.requestedAt),
                text(data.actedBy),
                instant(data.actionDueAt),
                instant(data.expiresAt));
    }

    static TransferResult transfer(ContactWire.TransferData data) throws EppClientException {
        return new TransferResult(
                text(data.id),
                text(data.status),
                text(data.requestedBy),
                instant(data.requestedAt),
                text(data.actedBy),
                instant(data.actionDueAt),
                null);
    }

    private static List<Object> extensionValues(EppWire.Response response) {
        return response.extension == null ? List.of() : response.extension.values;
    }

    /** Status codes in wire order; empty codes are dropped. */
    private static <T> List<String> codes(List<T> statuses, Function<T, String> code) {
        return statuses.stream()
                .map(status -> text(code.apply(status)))
                .filter(value -> !value.isEmpty())
                .toList();
    }

    private static DomainInfoResult.NameServerAttribute nameServerAttribute(
            DomainWire.HostAttribute attribute) {
        return new DomainInfoResult.NameServerAttribute(
                text(attribute.hostName),
                attribute.addresses.stream()
                        .map(
                                address ->
                                        new DomainInfoResult.Address(
                                                text(address.value),
                                                address.ipVersion == null
                                                        ? "v4"
                                                        : address.ipVersion))
                        .toList());
    }

    private static DomainInfoResult.SecDnsInfo secDnsInfo(SecDnsWire.InfoData data) {
        if (data == null) return null;
        return new DomainInfoResult.SecDnsInfo(
                data.maxSigLife,
                data.dsData.stream()
                        .map(
                                ds ->
                                        new DomainInfoResult.Ds(
                                                ds.keyTag,
                                                ds.alg,
                                                ds.digestType,
                                                text(ds.digest).trim(),
                                                ds.keyData == null ? null : secDnsKey(ds.keyData)))
                        .toList(),
                data.keyData.stream().map(ObjectResponseDecoder::secDnsKey).toList());
    }

    private static DomainInfoResult.Key secDnsKey(SecDnsWire.KeyData key) {
        return new DomainInfoResult.Key(
                key.flags, key.protocol, key.alg, text(key.pubKey).replaceAll("\\s", ""));
    }
}
