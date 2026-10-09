package kz.newt.eppclient.kaznic.v2026;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import kz.newt.eppclient.EppClientException;
import kz.newt.eppclient.command.CommandExtension;
import kz.newt.eppclient.command.ContactCreate;
import kz.newt.eppclient.command.ContactUpdate;
import kz.newt.eppclient.command.DomainCreate;
import kz.newt.eppclient.command.DomainUpdate;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.command.ResidenceDetails;
import kz.newt.eppclient.profile.EppGreeting;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.DomainInfoResult;
import kz.newt.eppclient.xml.AbstractEppCodec;
import kz.newt.eppclient.xml.EppWire;

/** Wire codec of the KazNIC documentation release 01.06.2026. */
public final class Kaznic2026Codec extends AbstractEppCodec {
    public Kaznic2026Codec(ProfileId profileId) {
        super(
                profileId,
                ContactExtensionWire.Create.class,
                ContactExtensionWire.Update.class,
                ContactExtensionWire.InfoData.class,
                KzLawExtensionWire.Create.class,
                KzLawExtensionWire.Update.class,
                KzLawExtensionWire.InfoData.class,
                ServerLocationWire.Create.class,
                ServerLocationWire.Update.class,
                ServerLocationWire.InfoData.class,
                AccountWire.InfoRequest.class,
                AccountWire.InfoData.class,
                RegistryPollWire.ChangeData.class,
                RegistryPollWire.DeleteData.class);
    }

    @Override
    protected Object createExtension(ContactCreate command) {
        ResidenceDetails source = command.residenceDetails();
        if (source == null) return null;
        ContactExtensionWire.Create extension = new ContactExtensionWire.Create();
        extension.residenceDetails = residence(source);
        return extension;
    }

    @Override
    protected List<Object> profileExtensions(
            EppCommand<?> command, List<CommandExtension> extensions, EppGreeting greeting)
            throws EppClientException {
        if (extensions.isEmpty()) return List.of();
        RegistrationPurpose purpose = null;
        ServerLocation location = null;
        ResidenceDetails residence = null;
        List<DigitalSignature> signatures = new ArrayList<>();
        for (CommandExtension extension : extensions) {
            switch (extension) {
                case RegistrationPurpose value -> purpose = single(purpose, value, command);
                case ServerLocation value -> location = single(location, value, command);
                case ResidenceDetails value -> residence = single(residence, value, command);
                case DigitalSignature value -> signatures.add(value);
                default ->
                        throw new EppClientException(
                                "Profile "
                                        + profileId()
                                        + " cannot encode "
                                        + extension.getClass().getSimpleName());
            }
        }
        List<Object> elements = new ArrayList<>();
        switch (command) {
            case ContactUpdate ignored -> {
                if (purpose != null || location != null || !signatures.isEmpty())
                    throw wrongCommand(command);
                if (residence != null) {
                    requireAdvertised(
                            greeting, Kaznic2026Profile.CONTACT_EXTENSION_ALIASES, "contact-ext");
                    var update = new ContactExtensionWire.Update();
                    update.residenceDetails = residence(residence);
                    elements.add(update);
                }
            }
            case DomainCreate ignored -> {
                if (residence != null || !signatures.isEmpty()) throw wrongCommand(command);
                if (purpose != null) {
                    kzLaw(greeting, purpose, false);
                    var create = new KzLawExtensionWire.Create();
                    create.registrationPurpose = purpose.text();
                    elements.add(create);
                }
                if (location != null) elements.add(serverLocation(greeting, location, true));
            }
            case DomainUpdate ignored -> {
                if (residence != null) throw wrongCommand(command);
                if (purpose != null || !signatures.isEmpty()) {
                    kzLaw(greeting, purpose, !signatures.isEmpty());
                    elements.add(kzLawUpdate(purpose, signatures));
                }
                if (location != null) elements.add(serverLocation(greeting, location, false));
            }
            default -> throw wrongCommand(command);
        }
        return elements;
    }

    @Override
    protected boolean marshalCustom(
            EppCommand<?> command, EppWire.Command target, EppGreeting greeting)
            throws EppClientException {
        if (!(command instanceof AccountInfo info)) return false;
        requireAdvertised(greeting, Kaznic2026Profile.ACCOUNT_ALIASES, "account-1.0");
        var request = new AccountWire.InfoRequest();
        for (AccountInfo.Item item : info.items()) {
            switch (item) {
                case BALANCE -> request.balance = new EppWire.Empty();
                case CREDIT_LIMIT -> request.creditLimit = new EppWire.Empty();
                case LOCKED_AMOUNT -> request.lockedAmount = new EppWire.Empty();
                case LOCKED_DOMAINS -> request.lockedDomains = new EppWire.Empty();
            }
        }
        target.info = container(request);
        return true;
    }

    @Override
    protected Object readCustom(EppWire.Response response, EppCommand<?> command, int code)
            throws EppClientException {
        if (!(command instanceof AccountInfo)) return super.readCustom(response, command, code);
        var data = requiredData(response, AccountWire.InfoData.class);
        List<AccountInfoResult.LockedDomain> locked = new ArrayList<>();
        if (data.lockedDomains != null) {
            for (var domain : data.lockedDomains.values) {
                locked.add(
                        new AccountInfoResult.LockedDomain(
                                text(domain.domain).trim(),
                                integer(domain.period),
                                amount(domain.amount)));
            }
        }
        return new AccountInfoResult(
                amount(data.balance), amount(data.creditLimit), amount(data.lockedAmount), locked);
    }

    @Override
    protected Object pollData(EppWire.Response response) throws EppClientException {
        var change = value(response.resData, RegistryPollWire.ChangeData.class);
        if (change != null) {
            return new RegistryNotice.DomainChange(
                    text(change.name).trim(),
                    instant(change.opDate),
                    change.op == null ? List.of() : statuses(change.op.add),
                    change.op == null ? List.of() : statuses(change.op.rem));
        }
        var deletion = value(response.resData, RegistryPollWire.DeleteData.class);
        if (deletion != null) {
            return new RegistryNotice.DomainDeletion(
                    text(deletion.name).trim(), instant(deletion.opDate));
        }
        return super.pollData(response);
    }

    @Override
    protected ResidenceDetails residenceDetails(List<Object> extensionValues) {
        for (Object value : extensionValues) {
            if (value instanceof ContactExtensionWire.InfoData info
                    && info.residenceDetails != null) {
                var residence = info.residenceDetails;
                return new ResidenceDetails(
                        residence.country, residence.externalIdType, residence.externalIdValue);
            }
        }
        return null;
    }

    @Override
    protected DomainInfoResult.LegalInfo legalInfo(List<Object> extensionValues) {
        for (Object value : extensionValues) {
            if (value instanceof KzLawExtensionWire.InfoData info) {
                List<DomainInfoResult.SignatureHash> signatures =
                        info.digitalSignatures == null
                                ? List.of()
                                : info.digitalSignatures.values.stream()
                                        .filter(signature -> signature.signatureHash != null)
                                        .map(Kaznic2026Codec::signatureHash)
                                        .toList();
                return new DomainInfoResult.LegalInfo(
                        text(info.registrationPurpose).trim(), signatures);
            }
        }
        return null;
    }

    @Override
    protected List<Object> domainInfoExtensions(List<Object> extensionValues) {
        List<Object> result = new ArrayList<>();
        for (Object value : extensionValues) {
            if (value instanceof ServerLocationWire.InfoData location) {
                try {
                    result.add(new ServerLocation(location.street, location.city, location.sp));
                } catch (IllegalArgumentException ignored) {
                    // Incomplete server data stays visible in the redacted response XML.
                }
            }
        }
        return result;
    }

    @Override
    protected Map<String, List<String>> namespaceAliases() {
        return Map.of(
                ContactExtensionWire.NAMESPACE,
                Kaznic2026Profile.CONTACT_EXTENSION_ALIASES,
                KzLawExtensionWire.NAMESPACE,
                Kaznic2026Profile.KZ_LAW_EXTENSION_ALIASES,
                ServerLocationWire.NAMESPACE,
                Kaznic2026Profile.SERVER_LOCATION_ALIASES,
                AccountWire.NAMESPACE,
                Kaznic2026Profile.ACCOUNT_ALIASES);
    }

    /**
     * kz-law-ext 2.0 when advertised; otherwise 1.0, which carries only a registration purpose of
     * at most 255 characters.
     */
    private static void kzLaw(EppGreeting greeting, RegistrationPurpose purpose, boolean signatures)
            throws EppClientException {
        if (Kaznic2026Profile.matchingExtension(
                        greeting, Kaznic2026Profile.KZ_LAW_EXTENSION_2_ALIASES)
                != null) return;
        if (Kaznic2026Profile.matchingExtension(
                        greeting, Kaznic2026Profile.KZ_LAW_EXTENSION_1_ALIASES)
                == null) {
            throw new EppClientException("Server does not advertise the kz-law-ext extension");
        }
        if (signatures)
            throw new EppClientException(
                    "Server advertises kz-law-ext 1.0 only; digital signatures need 2.0");
        if (purpose != null && purpose.text().length() > 255)
            throw new EppClientException(
                    "kz-law-ext 1.0 limits registration-purpose to 255 characters");
    }

    private static KzLawExtensionWire.Update kzLawUpdate(
            RegistrationPurpose purpose, List<DigitalSignature> signatures) {
        var update = new KzLawExtensionWire.Update();
        update.registrationPurpose = purpose == null ? null : purpose.text();
        if (!signatures.isEmpty()) {
            update.digitalSignatures = new KzLawExtensionWire.DigitalSignatures();
            for (DigitalSignature signature : signatures) {
                var wire = new KzLawExtensionWire.DigitalSignature();
                wire.actionType = signature.actionType().wire();
                wire.signatureValue = new KzLawExtensionWire.SignatureValue();
                wire.signatureValue.docSpecAlg = signature.docSpecAlgorithm().wire();
                wire.signatureValue.signerRole = signature.signerRole().wire();
                wire.signatureValue.value = signature.base64Cms();
                update.digitalSignatures.values.add(wire);
            }
        }
        return update;
    }

    private static Object serverLocation(
            EppGreeting greeting, ServerLocation location, boolean create)
            throws EppClientException {
        requireAdvertised(greeting, Kaznic2026Profile.SERVER_LOCATION_ALIASES, "srvloc-1.0");
        ServerLocationWire.Data data =
                create ? new ServerLocationWire.Create() : new ServerLocationWire.Update();
        data.set(location);
        return data;
    }

    private static ContactExtensionWire.Residence residence(ResidenceDetails source) {
        var residence = new ContactExtensionWire.Residence();
        residence.country = source.country();
        residence.externalIdType = source.externalIdType();
        residence.externalIdValue = source.externalIdValue();
        return residence;
    }

    private static DomainInfoResult.SignatureHash signatureHash(
            KzLawExtensionWire.DigitalSignature signature) {
        var hash = signature.signatureHash;
        return new DomainInfoResult.SignatureHash(
                text(signature.actionType),
                text(hash.docSpecAlg),
                text(hash.signerRole),
                text(hash.value).trim());
    }

    private static List<RegistryNotice.Status> statuses(RegistryPollWire.Statuses source) {
        if (source == null) return List.of();
        return source.values.stream()
                .map(
                        status ->
                                new RegistryNotice.Status(
                                        text(status.code), text(status.text).trim()))
                .toList();
    }

    private static <T> T single(T current, T value, EppCommand<?> command)
            throws EppClientException {
        if (current != null)
            throw new EppClientException(
                    "Only one "
                            + value.getClass().getSimpleName()
                            + " is allowed in "
                            + command.operation());
        return value;
    }

    private static EppClientException wrongCommand(EppCommand<?> command) {
        return new EppClientException(
                "This KazNIC extension cannot be used with " + command.operation());
    }

    private static BigDecimal amount(String value) throws EppClientException {
        if (value == null || value.isBlank()) return null;
        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException exception) {
            throw new EppClientException("Invalid account amount " + value, exception);
        }
    }

    private static Integer integer(String value) throws EppClientException {
        if (value == null || value.isBlank()) return null;
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException exception) {
            throw new EppClientException("Invalid period " + value, exception);
        }
    }
}
