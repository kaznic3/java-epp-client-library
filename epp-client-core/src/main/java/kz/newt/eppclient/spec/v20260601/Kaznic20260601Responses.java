package kz.newt.eppclient.spec.v20260601;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import kz.newt.eppclient.command.ContactCheck;
import kz.newt.eppclient.command.ContactDelete;
import kz.newt.eppclient.command.ContactDisclosureField;
import kz.newt.eppclient.command.ContactInfo;
import kz.newt.eppclient.command.ContactTransfer;
import kz.newt.eppclient.command.DomainCheck;
import kz.newt.eppclient.command.DomainCreate;
import kz.newt.eppclient.command.DomainDelete;
import kz.newt.eppclient.command.DomainInfo;
import kz.newt.eppclient.command.DomainRenew;
import kz.newt.eppclient.command.DomainRestore;
import kz.newt.eppclient.command.DomainTransfer;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.command.HostCheck;
import kz.newt.eppclient.command.HostCreate;
import kz.newt.eppclient.command.HostDelete;
import kz.newt.eppclient.command.HostInfo;
import kz.newt.eppclient.command.HostUpdate;
import kz.newt.eppclient.command.PollAck;
import kz.newt.eppclient.command.PollRequest;
import kz.newt.eppclient.command.RawEppCommand;
import kz.newt.eppclient.protocol.EppRawXml;
import kz.newt.eppclient.protocol.EppXmlBinding;
import kz.newt.eppclient.protocol.EppXmlTypes;
import kz.newt.eppclient.response.EppResponseData;
import kz.newt.eppclient.response.EppResponses;
import kz.newt.eppclient.xml.account.AccountInfData;
import kz.newt.eppclient.xml.contactext.ContactExtInfData;
import kz.newt.eppclient.xml.epp.ExtAnyType;
import kz.newt.eppclient.xml.epp.ResponseType;
import kz.newt.eppclient.xml.kaznicpoll.DomainChgData;
import kz.newt.eppclient.xml.kaznicpoll.DomainDelData;
import kz.newt.eppclient.xml.kzlaw20.DigitalSignature;
import kz.newt.eppclient.xml.kzlaw20.DigitalSignatures;
import kz.newt.eppclient.xml.kzlaw20.KzLawInfData;
import kz.newt.eppclient.xml.srvloc.SrvLocInfData;

/**
 * Переводит разобранный JAXB-ответ профиля KazNIC 2026-06-01 в публичные записи {@link
 * EppResponses}.
 *
 * <p>Диспетчеризация идёт по типу команды, а не по строке {@code operation()}: {@link EppCommand} —
 * sealed-интерфейс, поэтому компилятор не даст добавить новую команду и забыть разбор её ответа.
 */
public class Kaznic20260601Responses {

    /**
     * @param wireXml исходный ответ сервера — нужен там, где оператор должен видеть XML как есть
     */
    public final EppResponseData payload(
            EppCommand<?> command, ResponseType response, String wireXml) {
        return switch (command) {
            case RawEppCommand ignored -> EppRawXml.rawResponse(wireXml);
            case ContactCheck ignored -> contactCheck(response);
            case kz.newt.eppclient.command.ContactCreate ignored -> contactCreate(response);
            case ContactInfo ignored -> contactInfo(response);
            case kz.newt.eppclient.command.ContactUpdate ignored ->
                    new EppResponses.ContactUpdate();
            case ContactDelete ignored -> new EppResponses.ContactDelete();
            case ContactTransfer ignored -> contactTransfer(response);
            case DomainCheck ignored -> domainCheck(response);
            case DomainCreate ignored -> domainCreate(response);
            case DomainInfo ignored -> domainInfo(response);
            case kz.newt.eppclient.command.DomainUpdate ignored -> domainUpdate(response);
            case DomainDelete ignored -> new EppResponses.DomainDelete();
            case DomainRenew ignored -> domainRenew(response);
            case DomainTransfer ignored -> domainTransfer(response);
            case DomainRestore ignored -> rgpRestore(response);
            case HostCheck ignored -> hostCheck(response);
            case HostCreate ignored -> hostCreate(response);
            case HostInfo ignored -> hostInfo(response);
            case HostUpdate ignored -> new EppResponses.HostUpdate();
            case HostDelete ignored -> new EppResponses.HostDelete();
            case kz.newt.eppclient.command.AccountInfo ignored -> accountInfo(response);
            case PollRequest ignored -> new EppResponses.Poll(pollEvent(response, wireXml));
            case PollAck ignored -> new EppResponses.PollAck();
        };
    }

    // --- contact ----------------------------------------------------------

    protected EppResponses.ContactCheck contactCheck(ResponseType response) {
        kz.newt.eppclient.xml.contact.ChkData data =
                requiredResData(
                        response, kz.newt.eppclient.xml.contact.ChkData.class, "contact:chkData");
        List<EppResponses.Availability> items = new ArrayList<>();
        for (kz.newt.eppclient.xml.contact.CheckType item : data.getCds()) {
            items.add(
                    new EppResponses.Availability(
                            item.getId().getValue(),
                            Boolean.TRUE.equals(item.getId().isAvail()),
                            reason(item.getReason()),
                            language(item.getReason())));
        }
        return new EppResponses.ContactCheck(items);
    }

    protected EppResponses.ContactCreate contactCreate(ResponseType response) {
        kz.newt.eppclient.xml.contact.CreData data =
                requiredResData(
                        response, kz.newt.eppclient.xml.contact.CreData.class, "contact:creData");
        return new EppResponses.ContactCreate(data.getId(), data.getCrDate());
    }

    protected EppResponses.ContactInfo contactInfo(ResponseType response) {
        kz.newt.eppclient.xml.contact.InfData data =
                requiredResData(
                        response, kz.newt.eppclient.xml.contact.InfData.class, "contact:infData");
        List<EppResponses.ObjectStatus> statuses = new ArrayList<>();
        for (kz.newt.eppclient.xml.contact.StatusType status : data.getStatuses()) {
            statuses.add(
                    new EppResponses.ObjectStatus(
                            status.getS() == null ? "" : status.getS().value(),
                            status.getValue(),
                            status.getLang()));
        }
        List<EppResponses.PostalData> postal = new ArrayList<>();
        for (kz.newt.eppclient.xml.contact.PostalInfoType info : data.getPostalInfos()) {
            postal.add(postalData(info));
        }
        return new EppResponses.ContactInfo(
                data.getId(),
                data.getRoid(),
                statuses,
                postal,
                phone(data.getVoice()),
                phone(data.getFax()),
                data.getEmail(),
                authInfo(data.getAuthInfo()),
                data.getClID(),
                data.getCrID(),
                data.getCrDate(),
                data.getUpID(),
                data.getUpDate(),
                data.getTrDate(),
                disclosure(data.getDisclose()),
                residence(response));
    }

    protected EppResponses.ContactTransfer contactTransfer(ResponseType response) {
        kz.newt.eppclient.xml.contact.TrnData data =
                requiredResData(
                        response, kz.newt.eppclient.xml.contact.TrnData.class, "contact:trnData");
        return new EppResponses.ContactTransfer(
                data.getId(),
                data.getTrStatus() == null ? "" : data.getTrStatus().value(),
                data.getReID(),
                data.getReDate(),
                data.getAcID(),
                data.getAcDate());
    }

    // --- domain -----------------------------------------------------------

    protected EppResponses.DomainCheck domainCheck(ResponseType response) {
        kz.newt.eppclient.xml.domain.ChkData data =
                requiredResData(
                        response, kz.newt.eppclient.xml.domain.ChkData.class, "domain:chkData");
        List<EppResponses.Availability> items = new ArrayList<>();
        for (kz.newt.eppclient.xml.domain.CheckType item : data.getCds()) {
            items.add(
                    new EppResponses.Availability(
                            item.getName().getValue(),
                            Boolean.TRUE.equals(item.getName().isAvail()),
                            reason(item.getReason()),
                            language(item.getReason())));
        }
        return new EppResponses.DomainCheck(items);
    }

    protected EppResponses.DomainCreate domainCreate(ResponseType response) {
        kz.newt.eppclient.xml.domain.CreData data =
                requiredResData(
                        response, kz.newt.eppclient.xml.domain.CreData.class, "domain:creData");
        return new EppResponses.DomainCreate(
                data.getName(), data.getCrDate(), EppXmlTypes.toLocalDateUtc(data.getExDate()));
    }

    protected EppResponses.DomainInfo domainInfo(ResponseType response) {
        kz.newt.eppclient.xml.domain.InfData data =
                requiredResData(
                        response, kz.newt.eppclient.xml.domain.InfData.class, "domain:infData");
        List<EppResponses.ObjectStatus> statuses = new ArrayList<>();
        for (kz.newt.eppclient.xml.domain.StatusType status : data.getStatuses()) {
            statuses.add(
                    new EppResponses.ObjectStatus(
                            status.getS() == null ? "" : status.getS().value(),
                            status.getValue(),
                            status.getLang()));
        }
        List<EppResponses.DomainContactData> contacts = new ArrayList<>();
        for (kz.newt.eppclient.xml.domain.ContactType contact : data.getContacts()) {
            contacts.add(
                    new EppResponses.DomainContactData(
                            contact.getType() == null ? "" : contact.getType().value(),
                            contact.getValue()));
        }
        List<String> nameServers =
                data.getNs() == null ? List.of() : List.copyOf(data.getNs().getHostObjs());
        return new EppResponses.DomainInfo(
                data.getName(),
                data.getRoid(),
                statuses,
                data.getRegistrant(),
                contacts,
                nameServers,
                List.copyOf(data.getHosts()),
                data.getClID(),
                data.getCrID(),
                data.getCrDate(),
                data.getUpID(),
                data.getUpDate(),
                EppXmlTypes.toLocalDateUtc(data.getExDate()),
                data.getTrDate(),
                password(data.getAuthInfo()),
                domainExtensions(response));
    }

    protected EppResponses.DomainUpdate domainUpdate(ResponseType response) {
        return new EppResponses.DomainUpdate(signatureHashes(response));
    }

    protected EppResponses.DomainRenew domainRenew(ResponseType response) {
        kz.newt.eppclient.xml.domain.RenData data =
                requiredResData(
                        response, kz.newt.eppclient.xml.domain.RenData.class, "domain:renData");
        return new EppResponses.DomainRenew(
                data.getName(), EppXmlTypes.toLocalDateUtc(data.getExDate()));
    }

    protected EppResponses.DomainTransfer domainTransfer(ResponseType response) {
        kz.newt.eppclient.xml.domain.TrnData data =
                requiredResData(
                        response, kz.newt.eppclient.xml.domain.TrnData.class, "domain:trnData");
        return new EppResponses.DomainTransfer(
                data.getName(),
                data.getTrStatus() == null ? "" : data.getTrStatus().value(),
                data.getReID(),
                data.getReDate(),
                data.getAcID(),
                data.getAcDate(),
                EppXmlTypes.toLocalDateUtc(data.getExDate()));
    }

    protected EppResponses.RgpRestore rgpRestore(ResponseType response) {
        kz.newt.eppclient.xml.rgp.RespDataType data =
                find(response.getExtension(), kz.newt.eppclient.xml.rgp.RespDataType.class);
        if (data == null || data.getRgpStatuses().isEmpty()) {
            return new EppResponses.RgpRestore("");
        }
        kz.newt.eppclient.xml.rgp.StatusType status = data.getRgpStatuses().get(0);
        return new EppResponses.RgpRestore(status.getS() == null ? "" : status.getS().value());
    }

    // --- host -------------------------------------------------------------

    protected EppResponses.HostCheck hostCheck(ResponseType response) {
        kz.newt.eppclient.xml.host.ChkData data =
                requiredResData(response, kz.newt.eppclient.xml.host.ChkData.class, "host:chkData");
        List<EppResponses.Availability> items = new ArrayList<>();
        for (kz.newt.eppclient.xml.host.CheckType item : data.getCds()) {
            items.add(
                    new EppResponses.Availability(
                            item.getName().getValue(),
                            Boolean.TRUE.equals(item.getName().isAvail()),
                            reason(item.getReason()),
                            language(item.getReason())));
        }
        return new EppResponses.HostCheck(items);
    }

    protected EppResponses.HostCreate hostCreate(ResponseType response) {
        kz.newt.eppclient.xml.host.CreData data =
                requiredResData(response, kz.newt.eppclient.xml.host.CreData.class, "host:creData");
        return new EppResponses.HostCreate(data.getName(), data.getCrDate());
    }

    protected EppResponses.HostInfo hostInfo(ResponseType response) {
        kz.newt.eppclient.xml.host.InfData data =
                requiredResData(response, kz.newt.eppclient.xml.host.InfData.class, "host:infData");
        List<EppResponses.ObjectStatus> statuses = new ArrayList<>();
        for (kz.newt.eppclient.xml.host.StatusType status : data.getStatuses()) {
            statuses.add(
                    new EppResponses.ObjectStatus(
                            status.getS() == null ? "" : status.getS().value(),
                            status.getValue(),
                            status.getLang()));
        }
        List<EppResponses.HostAddressData> addresses = new ArrayList<>();
        for (kz.newt.eppclient.xml.host.AddrType address : data.getAddrs()) {
            addresses.add(
                    new EppResponses.HostAddressData(
                            address.getIp() == null ? "v4" : address.getIp().value(),
                            address.getValue()));
        }
        return new EppResponses.HostInfo(
                data.getName(),
                data.getRoid(),
                statuses,
                addresses,
                data.getClID(),
                data.getCrID(),
                data.getCrDate(),
                data.getUpID(),
                data.getUpDate(),
                data.getTrDate());
    }

    // --- реестр -----------------------------------------------------------

    protected EppResponses.AccountInfo accountInfo(ResponseType response) {
        AccountInfData data = find(response.getResData(), AccountInfData.class);
        if (data == null) data = find(response.getExtension(), AccountInfData.class);
        if (data == null) return null;
        List<EppResponses.LockedDomain> domains = new ArrayList<>();
        if (data.lockedDomains != null) {
            for (AccountInfData.LockedDomain locked : data.lockedDomains.lockedDomains) {
                domains.add(
                        new EppResponses.LockedDomain(
                                locked.domain,
                                locked.period == null ? 0 : locked.period,
                                locked.amount));
            }
        }
        return new EppResponses.AccountInfo(
                data.balance, data.creditLimit, data.lockedAmount, domains);
    }

    protected EppResponses.PollEvent pollEvent(ResponseType response, String wireXml) {
        Object payload = first(response.getResData());
        return switch (payload) {
            case DomainChgData changed -> domainChanged(changed);
            case DomainDelData deleted ->
                    new EppResponses.DomainDeleted(deleted.name, deleted.operationDate);
            case kz.newt.eppclient.xml.domain.PanData pending -> pendingAction("domain", pending);
            case kz.newt.eppclient.xml.contact.PanData pending -> pendingAction("contact", pending);
            case kz.newt.eppclient.xml.domain.TrnData transfer -> transferEvent("domain", transfer);
            case kz.newt.eppclient.xml.contact.TrnData transfer ->
                    transferEvent("contact", transfer);
            case null -> null;
            default -> EppRawXml.unknownPollEvent(wireXml);
        };
    }

    // --- общие части ------------------------------------------------------

    protected EppResponses.DomainChanged domainChanged(DomainChgData changed) {
        return new EppResponses.DomainChanged(
                changed.name,
                changed.operationDate,
                changed.operation == null ? List.of() : statuses(changed.operation.added),
                changed.operation == null ? List.of() : statuses(changed.operation.removed));
    }

    protected List<EppResponses.ObjectStatus> statuses(DomainChgData.StatusList list) {
        if (list == null) return List.of();
        List<EppResponses.ObjectStatus> result = new ArrayList<>();
        for (DomainChgData.Status status : list.statuses) {
            result.add(new EppResponses.ObjectStatus(status.value, status.reason, status.language));
        }
        return result;
    }

    protected EppResponses.PendingAction pendingAction(
            String objectType, kz.newt.eppclient.xml.domain.PanData pending) {
        return new EppResponses.PendingAction(
                objectType,
                pending.getName() == null ? "" : pending.getName().getValue(),
                pending.getName() != null && Boolean.TRUE.equals(pending.getName().isPaResult()),
                pending.getPaTRID() == null ? "" : pending.getPaTRID().getClTRID(),
                pending.getPaTRID() == null ? "" : pending.getPaTRID().getSvTRID(),
                pending.getPaDate());
    }

    protected EppResponses.PendingAction pendingAction(
            String objectType, kz.newt.eppclient.xml.contact.PanData pending) {
        return new EppResponses.PendingAction(
                objectType,
                pending.getId() == null ? "" : pending.getId().getValue(),
                pending.getId() != null && Boolean.TRUE.equals(pending.getId().isPaResult()),
                pending.getPaTRID() == null ? "" : pending.getPaTRID().getClTRID(),
                pending.getPaTRID() == null ? "" : pending.getPaTRID().getSvTRID(),
                pending.getPaDate());
    }

    protected EppResponses.TransferEvent transferEvent(
            String objectType, kz.newt.eppclient.xml.domain.TrnData transfer) {
        return new EppResponses.TransferEvent(
                objectType,
                transfer.getName(),
                transfer.getTrStatus() == null ? "" : transfer.getTrStatus().value(),
                transfer.getReID(),
                transfer.getReDate(),
                transfer.getAcID(),
                transfer.getAcDate());
    }

    protected EppResponses.TransferEvent transferEvent(
            String objectType, kz.newt.eppclient.xml.contact.TrnData transfer) {
        return new EppResponses.TransferEvent(
                objectType,
                transfer.getId(),
                transfer.getTrStatus() == null ? "" : transfer.getTrStatus().value(),
                transfer.getReID(),
                transfer.getReDate(),
                transfer.getAcID(),
                transfer.getAcDate());
    }

    protected EppResponses.DomainExtensions domainExtensions(ResponseType response) {
        SrvLocInfData location = find(response.getExtension(), SrvLocInfData.class);
        EppResponses.ServerLocation serverLocation =
                location == null
                        ? null
                        : new EppResponses.ServerLocation(
                                location.street, location.city, location.province);
        KzLawInfData kzLaw = find(response.getExtension(), KzLawInfData.class);
        List<String> rgpStatuses = new ArrayList<>();
        kz.newt.eppclient.xml.rgp.RespDataType rgp =
                find(response.getExtension(), kz.newt.eppclient.xml.rgp.RespDataType.class);
        if (rgp != null) {
            for (kz.newt.eppclient.xml.rgp.StatusType status : rgp.getRgpStatuses()) {
                if (status.getS() != null) rgpStatuses.add(status.getS().value());
            }
        }
        return new EppResponses.DomainExtensions(
                serverLocation,
                kzLaw == null ? null : kzLaw.registrationPurpose,
                signatureHashes(response),
                rgpStatuses,
                dnsSec(response));
    }

    protected List<String> signatureHashes(ResponseType response) {
        List<String> hashes = new ArrayList<>();
        for (Object candidate : allExtensions(response)) {
            DigitalSignatures signatures =
                    switch (candidate) {
                        case KzLawInfData data -> data.digitalSignatures;
                        case kz.newt.eppclient.xml.kzlaw20.KzLawUpdate data ->
                                data.digitalSignatures;
                        default -> null;
                    };
            if (signatures == null) continue;
            for (DigitalSignature signature : signatures.digitalSignatures) {
                if (signature.signatureHash != null && signature.signatureHash.value != null) {
                    hashes.add(signature.signatureHash.value.trim());
                }
            }
        }
        return hashes;
    }

    protected EppResponses.DnsSecInfo dnsSec(ResponseType response) {
        kz.newt.eppclient.xml.secdns.DsOrKeyType data =
                find(response.getExtension(), kz.newt.eppclient.xml.secdns.DsOrKeyType.class);
        if (data == null) return null;
        List<EppResponses.DnsSecDsData> ds = new ArrayList<>();
        for (kz.newt.eppclient.xml.secdns.DsDataType item : data.getDsDatas()) {
            ds.add(
                    new EppResponses.DnsSecDsData(
                            item.getKeyTag(),
                            item.getAlg(),
                            item.getDigestType(),
                            item.getDigest(),
                            item.getKeyData() == null ? null : keyData(item.getKeyData())));
        }
        List<EppResponses.DnsSecKeyData> keys = new ArrayList<>();
        for (kz.newt.eppclient.xml.secdns.KeyDataType item : data.getKeyDatas()) {
            keys.add(keyData(item));
        }
        return new EppResponses.DnsSecInfo(data.getMaxSigLife(), ds, keys);
    }

    protected EppResponses.DnsSecKeyData keyData(kz.newt.eppclient.xml.secdns.KeyDataType key) {
        return new EppResponses.DnsSecKeyData(
                key.getFlags(), key.getProtocol(), key.getAlg(), key.getPubKey());
    }

    protected EppResponses.ResidenceDetails residence(ResponseType response) {
        ContactExtInfData data = find(response.getExtension(), ContactExtInfData.class);
        if (data == null || data.residenceDetails == null) return null;
        String country = data.residenceDetails.country;
        String type = data.residenceDetails.externalIdType;
        String value = data.residenceDetails.externalIdValue;
        if (country == null || country.isBlank() || type == null || value == null) {
            throw new IllegalArgumentException(
                    "Contact residenceDetails extension requires the country "
                            + "attribute, externalIdType and externalIdValue");
        }
        return new EppResponses.ResidenceDetails(country, type, value);
    }

    protected EppResponses.PostalData postalData(
            kz.newt.eppclient.xml.contact.PostalInfoType info) {
        kz.newt.eppclient.xml.contact.AddrType address = info.getAddr();
        return new EppResponses.PostalData(
                info.getType() == null ? "" : info.getType().value(),
                info.getName(),
                info.getOrg(),
                address == null ? List.of() : List.copyOf(address.getStreets()),
                address == null ? null : address.getCity(),
                address == null ? null : address.getSp(),
                address == null ? null : address.getPc(),
                address == null ? null : address.getCc());
    }

    protected EppResponses.PhoneData phone(kz.newt.eppclient.xml.contact.E164Type phone) {
        return phone == null ? null : new EppResponses.PhoneData(phone.getValue(), phone.getX());
    }

    protected EppResponses.AuthInfoData authInfo(
            kz.newt.eppclient.xml.contact.AuthInfoType authInfo) {
        if (authInfo == null || authInfo.getPw() == null) return null;
        return new EppResponses.AuthInfoData(
                authInfo.getPw().getValue(), authInfo.getPw().getRoid());
    }

    protected String password(kz.newt.eppclient.xml.domain.AuthInfoType authInfo) {
        return authInfo == null || authInfo.getPw() == null ? null : authInfo.getPw().getValue();
    }

    protected EppResponses.DisclosureData disclosure(
            kz.newt.eppclient.xml.contact.DiscloseType disclose) {
        if (disclose == null) return null;
        Set<ContactDisclosureField> fields = EnumSet.noneOf(ContactDisclosureField.class);
        for (kz.newt.eppclient.xml.contact.IntLocType name : disclose.getNames()) {
            fields.add(
                    international(name)
                            ? ContactDisclosureField.NAME_INTERNATIONAL
                            : ContactDisclosureField.NAME_LOCALIZED);
        }
        for (kz.newt.eppclient.xml.contact.IntLocType org : disclose.getOrgs()) {
            fields.add(
                    international(org)
                            ? ContactDisclosureField.ORGANIZATION_INTERNATIONAL
                            : ContactDisclosureField.ORGANIZATION_LOCALIZED);
        }
        for (kz.newt.eppclient.xml.contact.IntLocType addr : disclose.getAddrs()) {
            fields.add(
                    international(addr)
                            ? ContactDisclosureField.ADDRESS_INTERNATIONAL
                            : ContactDisclosureField.ADDRESS_LOCALIZED);
        }
        if (disclose.getVoice() != null) fields.add(ContactDisclosureField.VOICE);
        if (disclose.getFax() != null) fields.add(ContactDisclosureField.FAX);
        if (disclose.getEmail() != null) fields.add(ContactDisclosureField.EMAIL);
        return new EppResponses.DisclosureData(Boolean.TRUE.equals(disclose.isFlag()), fields);
    }

    protected boolean international(kz.newt.eppclient.xml.contact.IntLocType value) {
        return value.getType() == null
                || value.getType() == kz.newt.eppclient.xml.contact.PostalInfoEnumType.INT;
    }

    protected String reason(kz.newt.eppclient.xml.eppcom.ReasonType reason) {
        return reason == null ? null : reason.getValue();
    }

    protected String language(kz.newt.eppclient.xml.eppcom.ReasonType reason) {
        return reason == null ? null : reason.getLang();
    }

    /** Обязательная часть resData успешного ответа: без неё payload считается повреждённым. */
    protected final <T> T requiredResData(ResponseType response, Class<T> type, String element) {
        return require(find(response.getResData(), type), element);
    }

    protected final <T> T find(ExtAnyType container, Class<T> type) {
        if (container == null) return null;
        for (Object candidate : container.getAnies()) {
            Object value = EppXmlBinding.unwrap(candidate);
            if (type.isInstance(value)) return type.cast(value);
        }
        return null;
    }

    protected Object first(ExtAnyType container) {
        if (container == null || container.getAnies().isEmpty()) return null;
        return EppXmlBinding.unwrap(container.getAnies().get(0));
    }

    protected List<Object> allExtensions(ResponseType response) {
        if (response.getExtension() == null) return List.of();
        List<Object> values = new ArrayList<>();
        for (Object candidate : response.getExtension().getAnies()) {
            values.add(EppXmlBinding.unwrap(candidate));
        }
        return values;
    }

    /** Обязательная часть успешного ответа: без неё payload считается повреждённым. */
    protected final <T> T require(T value, String element) {
        if (value == null) {
            throw new IllegalArgumentException(
                    "Successful EPP response is missing the required " + element);
        }
        return value;
    }
}
