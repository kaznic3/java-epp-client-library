package kz.kaznic.eppclient.xml;

import static kz.kaznic.eppclient.xml.EppResponseValues.messageQueue;
import static kz.kaznic.eppclient.xml.EppResponseValues.pollObjectXml;
import static kz.kaznic.eppclient.xml.EppResponseValues.requiredInstant;
import static kz.kaznic.eppclient.xml.EppResponseValues.results;
import static kz.kaznic.eppclient.xml.EppResponseValues.verifyIdentifier;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import kz.kaznic.eppclient.EppClientException;
import kz.kaznic.eppclient.EppReply;
import kz.kaznic.eppclient.EppResult;
import kz.kaznic.eppclient.command.CommandExtension;
import kz.kaznic.eppclient.command.ContactCheck;
import kz.kaznic.eppclient.command.ContactCreate;
import kz.kaznic.eppclient.command.ContactDelete;
import kz.kaznic.eppclient.command.ContactInfo;
import kz.kaznic.eppclient.command.ContactTransfer;
import kz.kaznic.eppclient.command.ContactUpdate;
import kz.kaznic.eppclient.command.DomainCheck;
import kz.kaznic.eppclient.command.DomainCreate;
import kz.kaznic.eppclient.command.DomainDelete;
import kz.kaznic.eppclient.command.DomainInfo;
import kz.kaznic.eppclient.command.DomainRenew;
import kz.kaznic.eppclient.command.DomainTransfer;
import kz.kaznic.eppclient.command.DomainUpdate;
import kz.kaznic.eppclient.command.EppCommand;
import kz.kaznic.eppclient.command.HostCheck;
import kz.kaznic.eppclient.command.HostCreate;
import kz.kaznic.eppclient.command.HostDelete;
import kz.kaznic.eppclient.command.HostInfo;
import kz.kaznic.eppclient.command.HostUpdate;
import kz.kaznic.eppclient.command.Poll;
import kz.kaznic.eppclient.command.ResidenceDetails;
import kz.kaznic.eppclient.command.RgpRestore;
import kz.kaznic.eppclient.command.SecDnsCreate;
import kz.kaznic.eppclient.command.SecDnsUpdate;
import kz.kaznic.eppclient.profile.EppGreeting;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.response.CreatedResult;
import kz.kaznic.eppclient.response.DomainInfoResult;
import kz.kaznic.eppclient.response.DomainRenewResult;
import kz.kaznic.eppclient.response.EmptyResult;
import kz.kaznic.eppclient.response.PendingActionResult;
import kz.kaznic.eppclient.response.PollResult;

/**
 * Common JAXB codec for contact, domain, host and poll commands (RFC 5730-5733) and the standard
 * secDNS (RFC 5910) and RGP (RFC 3915) extensions. Profiles contribute registry extensions,
 * registry-only commands and namespace aliases through the protected hooks.
 */
public abstract class AbstractEppCodec implements EppCodec {
    private final Profile profile;
    private final EppXmlBinding binding;

    /**
     * Initializes the common EPP XML codec for a protocol profile.
     *
     * @param profile profile whose commands this codec accepts; only its {@link Profile#version()}
     *     is used, so a profile may pass itself while it is being constructed
     * @param extensionTypes JAXB classes accepted in extension blocks
     * @throws NullPointerException if profile is null
     */
    protected AbstractEppCodec(Profile profile, Class<?>... extensionTypes) {
        this.profile = java.util.Objects.requireNonNull(profile, "profile");
        binding = new EppXmlBinding(extensionTypes);
    }

    /**
     * Whether this registry compares contact handles without regard to letter case.
     *
     * @return {@code true} when contact handles are compared without regard to case.
     */
    protected boolean contactIdentifiersIgnoreCase() {
        return false;
    }

    @Override
    public final Profile profile() {
        return profile;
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
                    result,
                    typed,
                    XmlRedactor.redact(xml),
                    results.subList(1, results.size()),
                    messageQueue(response));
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
                results.subList(1, results.size()),
                messageQueue(response));
    }

    /**
     * Encodes profile-specific contact creation data when the selected profile requires it.
     *
     * @param command contact creation command
     * @return JAXB extension value, or {@code null} when no extra value is needed
     */
    protected Object createExtension(ContactCreate command) {
        return null;
    }

    /**
     * Extracts .KZ registry residence details from unmarshalled response extensions.
     *
     * @param extensionValues JAXB values in the response extension block
     * @return residence details, or {@code null} when absent
     */
    protected ResidenceDetails residenceDetails(List<Object> extensionValues) {
        return null;
    }

    /**
     * Registry legal data of a domain:info response; null when the profile has no such extension.
     *
     * @param extensionValues unmarshalled values from the response extension block
     * @return profile-specific legal data, or {@code null} when none is available
     */
    protected DomainInfoResult.LegalInfo legalInfo(List<Object> extensionValues) {
        return null;
    }

    /**
     * Further typed domain:info extension data, exposed by {@link DomainInfoResult#extension}.
     *
     * @param extensionValues unmarshalled values from the domain:info response extension block
     * @return typed extension values to expose through {@link DomainInfoResult#extension(Class)}
     */
    protected List<Object> domainInfoExtensions(List<Object> extensionValues) {
        return List.of();
    }

    /**
     * JAXB elements for the registry extensions of one command. The core has already consumed the
     * standard secDNS and RGP extensions; any value left over that the profile does not know must
     * be rejected.
     *
     * @param command command whose extension block is being encoded
     * @param extensions profile-specific extension values not consumed by the core codec
     * @param greeting server capabilities used for extension negotiation
     * @return JAXB values to append to the EPP extension block
     * @throws EppClientException if an extension value cannot be encoded by this profile
     */
    protected List<Object> profileExtensions(
            EppCommand<?> command, List<CommandExtension> extensions, EppGreeting greeting)
            throws EppClientException {
        if (!extensions.isEmpty()) {
            throw new EppClientException(
                    "Profile "
                            + profile.version()
                            + " cannot encode "
                            + extensions.getFirst().getClass().getSimpleName()
                            + " for "
                            + command.operation());
        }
        return List.of();
    }

    /**
     * Encodes a registry-only command; returns false when the command is unknown.
     *
     * @param command command to encode
     * @param target JAXB command element to populate
     * @param greeting server capabilities used for extension negotiation
     * @return {@code true} when this profile encoded the command; {@code false} when it is unknown
     * @throws EppClientException if the profile cannot encode the command
     */
    protected boolean marshalCustom(
            EppCommand<?> command, EppWire.Command target, EppGreeting greeting)
            throws EppClientException {
        return false;
    }

    /**
     * Typed data of a successful registry-only command response.
     *
     * @param response unmarshalled EPP response
     * @param command command whose response is being decoded
     * @param code numeric EPP result code
     * @return profile-specific typed response data
     * @throws EppClientException if the command or response data is unsupported or malformed
     */
    protected Object readCustom(EppWire.Response response, EppCommand<?> command, int code)
            throws EppClientException {
        throw new EppClientException("Unsupported response for " + command.getClass().getName());
    }

    /**
     * Typed payload of a poll message; profiles add registry notices and fall back to super. A
     * failure here only drops the typed payload: the message ID and raw object XML stay in the
     * {@link PollResult}, so the message can still be read and acknowledged.
     *
     * @param response unmarshalled poll response containing the message queue payload
     * @return decoded typed payload, or {@code null} when the message has no supported data
     * @throws EppClientException if the response payload is malformed
     */
    protected Object pollData(EppWire.Response response) throws EppClientException {
        if (response.resData == null) return null;
        var transfer = value(response.resData, DomainWire.TransferData.class);
        if (transfer != null) return ObjectResponseDecoder.transfer(transfer);
        var contactTransfer = value(response.resData, ContactWire.TransferData.class);
        if (contactTransfer != null) return ObjectResponseDecoder.transfer(contactTransfer);
        var pending = value(response.resData, DomainWire.PanData.class);
        if (pending != null && pending.name != null) {
            return pendingAction(
                    pending.name.value,
                    pending.name.result,
                    pending.transaction == null ? null : pending.transaction.clTRID,
                    pending.transaction == null ? null : pending.transaction.svTRID,
                    pending.date);
        }
        var contactPending = value(response.resData, ContactWire.PanData.class);
        if (contactPending != null && contactPending.id != null) {
            return pendingAction(
                    contactPending.id.value,
                    contactPending.id.result,
                    contactPending.transaction == null ? null : contactPending.transaction.clTRID,
                    contactPending.transaction == null ? null : contactPending.transaction.svTRID,
                    contactPending.date);
        }
        return null;
    }

    /** RFC 5731/5733 panData; paResult is an XML boolean. */
    private static PendingActionResult pendingAction(
            String name, String result, String clientTrid, String serverTrid, String date) {
        String flag = text(result).trim();
        return new PendingActionResult(
                text(name).trim(),
                flag.equals("1") || flag.equals("true"),
                text(clientTrid).trim(),
                text(serverTrid).trim(),
                optionalInstant(date));
    }

    /**
     * Canonical namespace to every accepted server alias.
     *
     * @return mapping from canonical namespace URIs to server-accepted aliases
     */
    protected Map<String, List<String>> namespaceAliases() {
        return Map.of();
    }

    /**
     * Typed value of one container ({@code resData} or {@code extension}), or null.
     *
     * @param <T> type of the requested extension value
     * @param container JAXB container whose values are searched
     * @param type class token of the requested value
     * @return first value of the requested type, or {@code null} when absent
     */
    protected static <T> T value(EppWire.Extension container, Class<T> type) {
        return EppResponseValues.value(container, type);
    }

    /**
     * Fails early when the command needs an extension the server did not announce.
     *
     * @param greeting server capabilities advertised during session setup
     * @param acceptedUris canonical or alternate namespace URIs accepted by the profile
     * @param extension display name used in the exception message
     * @throws EppClientException if the server advertises none of the accepted URIs
     */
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

    /**
     * Parses an optional EPP timestamp.
     *
     * @param value timestamp text returned by the registry
     * @return parsed timestamp, or {@code null} when blank
     * @throws EppClientException if the timestamp is malformed
     */
    protected static Instant instant(String value) throws EppClientException {
        return EppResponseValues.instant(value);
    }

    /**
     * Parses an informative timestamp, such as the date of a poll notice, without failing.
     *
     * @param value timestamp text returned by the registry
     * @return parsed timestamp, or {@code null} when blank or malformed; the raw XML keeps it
     */
    protected static Instant optionalInstant(String value) {
        return EppResponseValues.lenientInstant(value);
    }

    /**
     * Converts a nullable JAXB text value to a non-null string.
     *
     * @param value JAXB text value
     * @return the supplied text, or an empty string when {@code value} is {@code null}
     */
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
        if (!profile.version().equals(command.profile().version())) {
            throw new EppClientException(
                    "Command profile "
                            + command.profile().version()
                            + " does not match codec "
                            + profile.version());
        }
    }

    /**
     * Wraps a value in the standard EPP object container.
     *
     * @param value JAXB value to wrap
     * @return object container accepted by the standard command encoder
     */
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

    /**
     * Decodes a poll reply tolerantly. Only a 1301 without a message ID is rejected, because such a
     * message could never be acknowledged; a missing count, a malformed qDate or an unknown or
     * malformed payload keep the message usable with whatever could be read.
     */
    private PollResult pollResult(EppWire.Response response, int code, String xml)
            throws EppClientException {
        var queue = response.msgQ;
        if (queue == null) {
            if (code == 1300 || code == 1000) return new PollResult(0, "", "", null, "", null);
            throw new EppClientException("Poll response has no msgQ");
        }
        String id = text(queue.id).trim();
        if (code == 1301 && id.isEmpty())
            throw new EppClientException("Pending poll message has no ID");
        int count = queue.count == null ? 0 : Math.max(0, queue.count);
        Object data = null;
        if (code == 1301) {
            try {
                data = pollData(response);
            } catch (EppClientException | RuntimeException malformed) {
                // The payload stays readable in rawObjectXml; the message can still be acked.
            }
        }
        return new PollResult(
                count, id, text(queue.msg), optionalInstant(queue.qDate), pollObjectXml(xml), data);
    }

    /**
     * Reads required typed data from a successful EPP response.
     *
     * @param <T> expected JAXB data type
     * @param response unmarshalled EPP response
     * @param type class token for the expected response data
     * @return decoded response data
     * @throws EppClientException if the response does not contain the requested data
     */
    protected static <T> T requiredData(EppWire.Response response, Class<T> type)
            throws EppClientException {
        return EppResponseValues.requiredData(response, type);
    }
}
