package kz.kaznic.eppclient.profile.v1;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import kz.kaznic.eppclient.EppClientException;
import kz.kaznic.eppclient.command.CommandExtension;
import kz.kaznic.eppclient.command.ContactCreate;
import kz.kaznic.eppclient.command.ContactUpdate;
import kz.kaznic.eppclient.command.DomainCreate;
import kz.kaznic.eppclient.command.DomainUpdate;
import kz.kaznic.eppclient.command.EppCommand;
import kz.kaznic.eppclient.command.ResidenceDetails;
import kz.kaznic.eppclient.profile.EppGreeting;
import kz.kaznic.eppclient.response.DomainInfoResult;
import kz.kaznic.eppclient.xml.AbstractEppCodec;
import kz.kaznic.eppclient.xml.EppWire;

/** Wire codec of the .KZ registry documentation release 01.06.2026. */
public final class Codec extends AbstractEppCodec {
    /**
     * Creates the codec with the registry extension types registered for JAXB.
     *
     * @param profile profile whose commands this codec accepts
     * @throws NullPointerException if profile is null
     */
    public Codec(kz.kaznic.eppclient.profile.Profile profile) {
        super(
                profile,
                ContactExtensionWire.Create.class,
                ContactExtensionWire.Update.class,
                ContactExtensionWire.InfoData.class,
                LawExtensionWire.Create.class,
                LawExtensionWire.Update.class,
                LawExtensionWire.InfoData.class,
                ServerLocationWire.Create.class,
                ServerLocationWire.Update.class,
                ServerLocationWire.InfoData.class,
                AccountWire.InfoRequest.class,
                AccountWire.InfoData.class,
                RegistryPollWire.ChangeData.class,
                RegistryPollWire.DeleteData.class);
    }

    /**
     * The registry compares contact handles without regard to letter case.
     *
     * @return always {@code true}
     */
    @Override
    protected boolean contactIdentifiersIgnoreCase() {
        return true;
    }

    /**
     * Adds contact-ext residence details to contact:create when the command carries them.
     *
     * @param command contact creation command
     * @return contact-ext create element, or {@code null} without residence details
     */
    @Override
    protected Object createExtension(ContactCreate command) {
        ResidenceDetails source = command.residenceDetails();
        if (source == null) return null;
        ContactExtensionWire.Create extension = new ContactExtensionWire.Create();
        extension.residenceDetails = residence(source);
        return extension;
    }

    /**
     * Encodes the registry extensions: residence details on contact:update, registration purpose
     * and server location on domain:create, and purpose, signatures and server location on
     * domain:update. Each extension may appear once per command, except signatures.
     *
     * @param command command whose extension block is being encoded
     * @param extensions profile extensions left after secDNS and RGP
     * @param greeting server capabilities; each extension must be advertised
     * @return JAXB elements for the extension block
     * @throws EppClientException if an extension does not belong to the command, repeats, is not
     *     advertised, or needs kz-law-ext 2.0 while only 1.0 is advertised
     */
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
                                        + profile().version()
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
                    requireAdvertised(greeting, Profile.CONTACT_EXTENSION_ALIASES, "contact-ext");
                    var update = new ContactExtensionWire.Update();
                    update.residenceDetails = residence(residence);
                    elements.add(update);
                }
            }
            case DomainCreate ignored -> {
                if (residence != null || !signatures.isEmpty()) throw wrongCommand(command);
                if (purpose != null) {
                    kzLaw(greeting, purpose, false);
                    var create = new LawExtensionWire.Create();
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

    /**
     * Encodes account:info, the only command the registry adds to the RFC set. It is sent even when
     * the greeting does not list the account extension; the registry answer decides.
     *
     * @param command command to encode
     * @param target command element to fill
     * @param greeting server capabilities; not consulted
     * @return {@code true} for account:info, {@code false} for any other command
     * @throws EppClientException if the request cannot be built
     */
    @Override
    protected boolean marshalCustom(
            EppCommand<?> command, EppWire.Command target, EppGreeting greeting)
            throws EppClientException {
        if (!(command instanceof AccountInfo info)) return false;
        // This read-only query remains available when account is absent from the greeting.
        // The registry response determines whether this endpoint supports the command.
        target.info = container(AccountInfoXml.encode(info));
        return true;
    }

    /**
     * Decodes the account:infData of a successful account:info response.
     *
     * @param response unmarshalled EPP response
     * @param command command whose response is being decoded
     * @param code EPP result code
     * @return {@link AccountInfoResult} for account:info
     * @throws EppClientException if the response lacks account data or the command is unknown
     */
    @Override
    protected Object readCustom(EppWire.Response response, EppCommand<?> command, int code)
            throws EppClientException {
        if (!(command instanceof AccountInfo)) return super.readCustom(response, command, code);
        return AccountInfoXml.decode(requiredData(response, AccountWire.InfoData.class));
    }

    /**
     * Decodes registry notices (domain:chgData and domain:delData) and falls back to the standard
     * transfer and pending action messages. A malformed opDate is left out (null) rather than
     * discarding the whole notice; the raw XML still carries it.
     *
     * @param response poll response containing the message payload
     * @return {@link RegistryNotice}, a standard typed payload, or {@code null}
     * @throws EppClientException if a standard payload is malformed
     */
    @Override
    protected Object pollData(EppWire.Response response) throws EppClientException {
        var change = value(response.resData, RegistryPollWire.ChangeData.class);
        if (change != null) {
            return new RegistryNotice.DomainChange(
                    text(change.name).trim(),
                    optionalInstant(change.opDate),
                    change.op == null ? List.of() : statuses(change.op.add),
                    change.op == null ? List.of() : statuses(change.op.rem));
        }
        var deletion = value(response.resData, RegistryPollWire.DeleteData.class);
        if (deletion != null) {
            return new RegistryNotice.DomainDeletion(
                    text(deletion.name).trim(), optionalInstant(deletion.opDate));
        }
        return super.pollData(response);
    }

    /**
     * Reads contact-ext residence details from a contact:info response.
     *
     * @param extensionValues values of the response extension block
     * @return residence details, or {@code null} when the response has none
     */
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

    /**
     * Reads the kz-law-ext registration purpose and signature hashes from a domain:info response.
     *
     * @param extensionValues values of the response extension block
     * @return legal data, or {@code null} when the response has no kz-law-ext element
     */
    @Override
    protected DomainInfoResult.LegalInfo legalInfo(List<Object> extensionValues) {
        for (Object value : extensionValues) {
            if (value instanceof LawExtensionWire.InfoData info) {
                List<DomainInfoResult.SignatureHash> signatures =
                        info.digitalSignatures == null
                                ? List.of()
                                : info.digitalSignatures.values.stream()
                                        .filter(signature -> signature.signatureHash != null)
                                        .map(Codec::signatureHash)
                                        .toList();
                return new DomainInfoResult.LegalInfo(
                        text(info.registrationPurpose).trim(), signatures);
            }
        }
        return null;
    }

    /**
     * Exposes the srvloc server location of a domain:info response as {@link ServerLocation};
     * incomplete data is skipped and remains visible in the redacted XML.
     *
     * @param extensionValues values of the response extension block
     * @return server location values, possibly empty
     */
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

    /**
     * Maps each registry extension namespace to the URI forms found in the registry documents.
     *
     * @return canonical namespace to its accepted aliases
     */
    @Override
    protected Map<String, List<String>> namespaceAliases() {
        return Map.of(
                ContactExtensionWire.NAMESPACE,
                Profile.CONTACT_EXTENSION_ALIASES,
                LawExtensionWire.NAMESPACE,
                Profile.KZ_LAW_EXTENSION_ALIASES,
                ServerLocationWire.NAMESPACE,
                Profile.SERVER_LOCATION_ALIASES,
                AccountWire.NAMESPACE,
                Profile.ACCOUNT_ALIASES);
    }

    /**
     * kz-law-ext 2.0 when advertised; otherwise 1.0, which carries only a registration purpose of
     * at most 255 characters.
     */
    private static void kzLaw(EppGreeting greeting, RegistrationPurpose purpose, boolean signatures)
            throws EppClientException {
        if (Profile.matchingExtension(greeting, Profile.KZ_LAW_EXTENSION_2_ALIASES) != null) return;
        if (Profile.matchingExtension(greeting, Profile.KZ_LAW_EXTENSION_1_ALIASES) == null) {
            throw new EppClientException("Server does not advertise the kz-law-ext extension");
        }
        if (signatures)
            throw new EppClientException(
                    "Server advertises kz-law-ext 1.0 only; digital signatures need 2.0");
        if (purpose != null && purpose.text().length() > 255)
            throw new EppClientException(
                    "kz-law-ext 1.0 limits registration-purpose to 255 characters");
    }

    private static LawExtensionWire.Update kzLawUpdate(
            RegistrationPurpose purpose, List<DigitalSignature> signatures) {
        var update = new LawExtensionWire.Update();
        update.registrationPurpose = purpose == null ? null : purpose.text();
        if (!signatures.isEmpty()) {
            update.digitalSignatures = new LawExtensionWire.DigitalSignatures();
            for (DigitalSignature signature : signatures) {
                var wire = new LawExtensionWire.DigitalSignature();
                wire.actionType = signature.actionType().wire();
                wire.signatureValue = new LawExtensionWire.SignatureValue();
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
        requireAdvertised(greeting, Profile.SERVER_LOCATION_ALIASES, "srvloc-1.0");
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
            LawExtensionWire.DigitalSignature signature) {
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
                "This registry extension cannot be used with " + command.operation());
    }
}
