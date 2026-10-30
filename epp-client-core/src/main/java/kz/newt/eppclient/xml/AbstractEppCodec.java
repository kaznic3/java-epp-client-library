package kz.newt.eppclient.xml;

import static kz.newt.eppclient.xml.EppResponseValues.pollObjectXml;
import static kz.newt.eppclient.xml.EppResponseValues.requiredInstant;
import static kz.newt.eppclient.xml.EppResponseValues.results;
import static kz.newt.eppclient.xml.EppResponseValues.verifyIdentifier;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import kz.newt.eppclient.EppClientException;
import kz.newt.eppclient.EppReply;
import kz.newt.eppclient.EppResult;
import kz.newt.eppclient.command.CommandExtension;
import kz.newt.eppclient.command.ContactCheck;
import kz.newt.eppclient.command.ContactCreate;
import kz.newt.eppclient.command.ContactDelete;
import kz.newt.eppclient.command.ContactInfo;
import kz.newt.eppclient.command.ContactTransfer;
import kz.newt.eppclient.command.ContactUpdate;
import kz.newt.eppclient.command.DomainCheck;
import kz.newt.eppclient.command.DomainCreate;
import kz.newt.eppclient.command.DomainDelete;
import kz.newt.eppclient.command.DomainInfo;
import kz.newt.eppclient.command.DomainRenew;
import kz.newt.eppclient.command.DomainTransfer;
import kz.newt.eppclient.command.DomainUpdate;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.command.HostCheck;
import kz.newt.eppclient.command.HostCreate;
import kz.newt.eppclient.command.HostDelete;
import kz.newt.eppclient.command.HostInfo;
import kz.newt.eppclient.command.HostUpdate;
import kz.newt.eppclient.command.Poll;
import kz.newt.eppclient.command.ResidenceDetails;
import kz.newt.eppclient.command.RgpRestore;
import kz.newt.eppclient.command.SecDnsCreate;
import kz.newt.eppclient.command.SecDnsUpdate;
import kz.newt.eppclient.profile.EppGreeting;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.CreatedResult;
import kz.newt.eppclient.response.DomainInfoResult;
import kz.newt.eppclient.response.DomainRenewResult;
import kz.newt.eppclient.response.EmptyResult;
import kz.newt.eppclient.response.PendingActionResult;
import kz.newt.eppclient.response.PollResult;

/**
 * Common JAXB codec for contact, domain, host and poll commands (RFC 5730-5733) and the standard
 * secDNS (RFC 5910) and RGP (RFC 3915) extensions. Profiles contribute registry extensions,
 * registry-only commands and namespace aliases through the protected hooks.
 */
public abstract class AbstractEppCodec implements EppCodec {
    private final ProfileId profileId;
    private final EppXmlBinding binding;

    protected AbstractEppCodec(ProfileId profileId, Class<?>... extensionTypes) {
        this.profileId = java.util.Objects.requireNonNull(profileId, "profileId");
        binding = new EppXmlBinding(extensionTypes);
    }

    /** Whether this registry compares contact handles without regard to letter case. */
    protected boolean contactIdentifiersIgnoreCase() {
        return false;
    }

    @Override
    public final ProfileId profileId() {
        return profileId;
    }

    @Override
    public final String marshal(EppCommand<?> command, EppGreeting greeting)
            throws EppClientException {
        requireProfile(command);
        EppWire.Envelope envelope = new EppWire.Envelope();
        envelope.command = new EppWire.Command();
        EppWire.Command target = envelope.command;
        target.clTRID = "epp-" + UUID.randomUUID();
        if (!StandardCommandXml.encode(command, target)
                && !marshalCustom(command, target, greeting)) {
            throw new EppClientException("Unsupported command " + command.getClass().getName());
        }
        List<Object> extensions = new ArrayList<>();
        switch (command) {
            case ContactCreate create -> {
                Object residence = createExtension(create);
                if (residence != null) extensions.add(residence);
                extensions.addAll(extensionElements(command, create.extensions(), greeting));
            }
            case ContactUpdate update ->
                    extensions.addAll(extensionElements(command, update.extensions(), greeting));
            case DomainCreate create ->
                    extensions.addAll(extensionElements(command, create.extensions(), greeting));
            case DomainUpdate update ->
                    extensions.addAll(extensionElements(command, update.extensions(), greeting));
            default -> {}
        }
        if (!extensions.isEmpty()) {
            target.extension = new EppWire.Extension();
            target.extension.values.addAll(extensions);
        }
        return rewriteOutbound(binding.marshal(envelope), greeting);
    }

    @Override
    public final <R> EppReply<R> unmarshal(String xml, EppCommand<R> command, EppGreeting greeting)
            throws EppClientException {
        requireProfile(command);
        try {
            EppWire.Response response = response(xml, inboundAliases());
            List<EppResult> results = results(response);
            EppResult result = results.getFirst();
            Object data = result.success() ? readData(response, command, result.code(), xml) : null;
            @SuppressWarnings("unchecked")
            R typed = (R) data;
            return new EppReply<>(
                    result, typed, XmlRedactor.redact(xml), results.subList(1, results.size()));
        } catch (EppClientException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new EppClientException(
                    "Cannot decode " + command.operation() + " response", exception);
        }
    }

    @Override
    public final EppReply<Void> unmarshalSession(String xml) throws EppClientException {
        EppWire.Response response = response(xml, Map.of());
        List<EppResult> results = results(response);
        return new EppReply<>(
                results.getFirst(),
                null,
                XmlRedactor.redact(xml),
                results.subList(1, results.size()));
    }

    protected Object createExtension(ContactCreate command) {
        return null;
    }

    protected ResidenceDetails residenceDetails(List<Object> extensionValues) {
        return null;
    }

    /**
     * Registry legal data of a domain:info response; null when the profile has no such extension.
     */
    protected DomainInfoResult.LegalInfo legalInfo(List<Object> extensionValues) {
        return null;
    }

    /** Further typed domain:info extension data, exposed by {@link DomainInfoResult#extension}. */
    protected List<Object> domainInfoExtensions(List<Object> extensionValues) {
        return List.of();
    }

    /**
     * JAXB elements for the registry extensions of one command. The core has already consumed the
     * standard secDNS and RGP extensions; any value left over that the profile does not know must
     * be rejected.
     */
    protected List<Object> profileExtensions(
            EppCommand<?> command, List<CommandExtension> extensions, EppGreeting greeting)
            throws EppClientException {
        if (!extensions.isEmpty()) {
            throw new EppClientException(
                    "Profile "
                            + profileId
                            + " cannot encode "
                            + extensions.getFirst().getClass().getSimpleName()
                            + " for "
                            + command.operation());
        }
        return List.of();
    }

    /** Encodes a registry-only command; returns false when the command is unknown. */
    protected boolean marshalCustom(
            EppCommand<?> command, EppWire.Command target, EppGreeting greeting)
            throws EppClientException {
        return false;
    }

    /** Typed data of a successful registry-only command response. */
    protected Object readCustom(EppWire.Response response, EppCommand<?> command, int code)
            throws EppClientException {
        throw new EppClientException("Unsupported response for " + command.getClass().getName());
    }

    /** Typed payload of a poll message; profiles add registry notices and fall back to super. */
    protected Object pollData(EppWire.Response response) throws EppClientException {
        if (response.resData == null) return null;
        var transfer = value(response.resData, DomainWire.TransferData.class);
        if (transfer != null) return ObjectResponseDecoder.transfer(transfer);
        var contactTransfer = value(response.resData, ContactWire.TransferData.class);
        if (contactTransfer != null) return ObjectResponseDecoder.transfer(contactTransfer);
        var pending = value(response.resData, DomainWire.PanData.class);
        if (pending != null && pending.name != null) {
            String flag = text(pending.name.result).trim();
            return new PendingActionResult(
                    text(pending.name.value).trim(),
                    flag.equals("1") || flag.equals("true"),
                    pending.transaction == null ? "" : text(pending.transaction.clTRID),
                    pending.transaction == null ? "" : text(pending.transaction.svTRID),
                    instant(pending.date));
        }
        return null;
    }

    /** Canonical namespace to every accepted server alias. */
    protected Map<String, List<String>> namespaceAliases() {
        return Map.of();
    }

    /** Typed value of one container ({@code resData} or {@code extension}), or null. */
    protected static <T> T value(EppWire.Extension container, Class<T> type) {
        return EppResponseValues.value(container, type);
    }

    /** Fails early when the command needs an extension the server did not announce. */
    protected static void requireAdvertised(
            EppGreeting greeting, List<String> acceptedUris, String extension)
            throws EppClientException {
        if (acceptedUris.stream().noneMatch(greeting.extensionUris()::contains)) {
            throw new EppClientException(
                    "Server does not advertise the "
                            + extension
                            + " extension ("
                            + String.join(" or ", acceptedUris)
                            + ")");
        }
    }

    protected static Instant instant(String value) throws EppClientException {
        return EppResponseValues.instant(value);
    }

    protected static String text(String value) {
        return EppResponseValues.text(value);
    }

    private List<Object> extensionElements(
            EppCommand<?> command, List<CommandExtension> values, EppGreeting greeting)
            throws EppClientException {
        List<Object> elements = new ArrayList<>();
        List<CommandExtension> remaining = new ArrayList<>();
        for (CommandExtension value : values) {
            switch (value) {
                case SecDnsCreate create when command instanceof DomainCreate -> {
                    requireAdvertised(greeting, List.of(StandardExtensions.SEC_DNS), "secDNS-1.1");
                    elements.add(StandardCommandXml.secDnsCreate(create));
                }
                case SecDnsUpdate update when command instanceof DomainUpdate -> {
                    requireAdvertised(greeting, List.of(StandardExtensions.SEC_DNS), "secDNS-1.1");
                    elements.add(StandardCommandXml.secDnsUpdate(update));
                }
                case RgpRestore restore when command instanceof DomainUpdate -> {
                    requireAdvertised(greeting, List.of(StandardExtensions.RGP), "rgp-1.0");
                    elements.add(StandardCommandXml.rgpUpdate(restore));
                }
                case SecDnsCreate ignored -> throw misplaced(value, command);
                case SecDnsUpdate ignored -> throw misplaced(value, command);
                case RgpRestore ignored -> throw misplaced(value, command);
                default -> remaining.add(value);
            }
        }
        elements.addAll(profileExtensions(command, remaining, greeting));
        return elements;
    }

    private static EppClientException misplaced(CommandExtension value, EppCommand<?> command) {
        return new EppClientException(
                value.getClass().getSimpleName() + " cannot be used with " + command.operation());
    }

    private String rewriteOutbound(String xml, EppGreeting greeting) {
        Map<String, String> replacements = new LinkedHashMap<>();
        for (var entry : namespaceAliases().entrySet()) {
            for (String alias : entry.getValue()) {
                if (greeting.extensionUris().contains(alias)) {
                    if (!entry.getKey().equals(alias)) replacements.put(entry.getKey(), alias);
                    break;
                }
            }
        }
        return SecureXml.rewriteNamespaces(xml, replacements);
    }

    private Map<String, String> inboundAliases() {
        Map<String, String> replacements = new LinkedHashMap<>();
        for (var entry : namespaceAliases().entrySet()) {
            for (String alias : entry.getValue()) {
                if (!entry.getKey().equals(alias)) replacements.put(alias, entry.getKey());
            }
        }
        return replacements;
    }

    private EppWire.Response response(String xml, Map<String, String> aliases)
            throws EppClientException {
        EppWire.Envelope envelope = binding.unmarshal(xml, aliases);
        if (envelope.response == null) throw new EppClientException("XML is not an EPP response");
        return envelope.response;
    }

    private void requireProfile(EppCommand<?> command) throws EppClientException {
        if (!profileId.equals(command.profileId())) {
            throw new EppClientException(
                    "Command profile "
                            + command.profileId()
                            + " does not match codec "
                            + profileId);
        }
    }

    protected static EppWire.ObjectContainer container(Object value) {
        return StandardCommandXml.container(value);
    }

    private Object readData(EppWire.Response response, EppCommand<?> command, int code, String xml)
            throws EppClientException {
        return switch (command) {
            case ContactCheck check ->
                    CheckResponseDecoder.contactCheckResult(
                            response, check, contactIdentifiersIgnoreCase());
            case DomainCheck check -> CheckResponseDecoder.domainCheckResult(response, check);
            case HostCheck check -> CheckResponseDecoder.hostCheckResult(response, check);
            case ContactCreate create -> {
                var data = ObjectResponseDecoder.contactCreate(response);
                verifyIdentifier(create.id(), data.id(), contactIdentifiersIgnoreCase());
                yield data;
            }
            case ContactInfo info -> {
                var data = ObjectResponseDecoder.contactInfo(response, this::residenceDetails);
                verifyIdentifier(info.id(), data.id(), contactIdentifiersIgnoreCase());
                yield data;
            }
            case DomainInfo info -> {
                var data =
                        ObjectResponseDecoder.domainInfo(
                                response, this::legalInfo, this::domainInfoExtensions);
                verifyIdentifier(info.name(), data.name(), true);
                yield data;
            }
            case HostInfo info -> ObjectResponseDecoder.hostInfo(response, info);
            case DomainCreate create -> {
                var data = requiredData(response, DomainWire.CreateData.class);
                verifyIdentifier(create.name(), data.name, true);
                yield new CreatedResult(
                        data.name,
                        requiredInstant(data.createdAt, "crDate"),
                        instant(data.expiresAt));
            }
            case HostCreate create -> {
                var data = requiredData(response, HostWire.CreateData.class);
                verifyIdentifier(create.name(), data.name, true);
                yield new CreatedResult(data.name, requiredInstant(data.createdAt, "crDate"), null);
            }
            case DomainRenew renew -> {
                var data = requiredData(response, DomainWire.RenewData.class);
                verifyIdentifier(renew.name(), data.name, true);
                yield new DomainRenewResult(data.name, requiredInstant(data.expiresAt, "exDate"));
            }
            case DomainTransfer transfer -> {
                var data = requiredData(response, DomainWire.TransferData.class);
                verifyIdentifier(transfer.name(), data.name, true);
                yield ObjectResponseDecoder.transfer(data);
            }
            case ContactTransfer transfer -> {
                var data = requiredData(response, ContactWire.TransferData.class);
                verifyIdentifier(transfer.id(), data.id, false);
                yield ObjectResponseDecoder.transfer(data);
            }
            case Poll ignored -> pollResult(response, code, xml);
            case ContactDelete ignored -> EmptyResult.INSTANCE;
            case DomainDelete ignored -> EmptyResult.INSTANCE;
            case HostDelete ignored -> EmptyResult.INSTANCE;
            case ContactUpdate ignored -> EmptyResult.INSTANCE;
            case DomainUpdate ignored -> EmptyResult.INSTANCE;
            case HostUpdate ignored -> EmptyResult.INSTANCE;
            default -> readCustom(response, command, code);
        };
    }

    private PollResult pollResult(EppWire.Response response, int code, String xml)
            throws EppClientException {
        var queue = response.msgQ;
        if (queue == null) {
            if (code == 1300 || code == 1000) return new PollResult(0, "", "", null, "", null);
            throw new EppClientException("Poll response has no msgQ");
        }
        if (queue.count == null || queue.count < 0)
            throw new EppClientException("Missing or invalid poll count");
        if (code == 1301 && (queue.count == 0 || text(queue.id).isBlank()))
            throw new EppClientException("Pending poll message has no count or ID");
        return new PollResult(
                queue.count,
                text(queue.id),
                text(queue.msg),
                instant(queue.qDate),
                pollObjectXml(xml),
                code == 1301 ? pollData(response) : null);
    }

    protected static <T> T requiredData(EppWire.Response response, Class<T> type)
            throws EppClientException {
        return EppResponseValues.requiredData(response, type);
    }
}
