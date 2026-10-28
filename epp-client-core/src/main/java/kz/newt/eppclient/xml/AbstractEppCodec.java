package kz.newt.eppclient.xml;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import kz.newt.eppclient.EppClientException;
import kz.newt.eppclient.EppExtendedError;
import kz.newt.eppclient.EppReply;
import kz.newt.eppclient.EppResult;
import kz.newt.eppclient.command.CommandExtension;
import kz.newt.eppclient.command.ContactCheck;
import kz.newt.eppclient.command.ContactCreate;
import kz.newt.eppclient.command.ContactDelete;
import kz.newt.eppclient.command.ContactInfo;
import kz.newt.eppclient.command.ContactReference;
import kz.newt.eppclient.command.ContactTransfer;
import kz.newt.eppclient.command.ContactUpdate;
import kz.newt.eppclient.command.Disclose;
import kz.newt.eppclient.command.DomainCheck;
import kz.newt.eppclient.command.DomainCreate;
import kz.newt.eppclient.command.DomainDelete;
import kz.newt.eppclient.command.DomainHostAttribute;
import kz.newt.eppclient.command.DomainInfo;
import kz.newt.eppclient.command.DomainRenew;
import kz.newt.eppclient.command.DomainTransfer;
import kz.newt.eppclient.command.DomainUpdate;
import kz.newt.eppclient.command.DsData;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.command.HostAddress;
import kz.newt.eppclient.command.HostCheck;
import kz.newt.eppclient.command.HostCreate;
import kz.newt.eppclient.command.HostDelete;
import kz.newt.eppclient.command.HostInfo;
import kz.newt.eppclient.command.HostUpdate;
import kz.newt.eppclient.command.KeyData;
import kz.newt.eppclient.command.Poll;
import kz.newt.eppclient.command.PostalInfo;
import kz.newt.eppclient.command.ResidenceDetails;
import kz.newt.eppclient.command.RgpRestore;
import kz.newt.eppclient.command.SecDnsCreate;
import kz.newt.eppclient.command.SecDnsUpdate;
import kz.newt.eppclient.command.TransferAction;
import kz.newt.eppclient.profile.EppGreeting;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.Availability;
import kz.newt.eppclient.response.CheckResult;
import kz.newt.eppclient.response.ContactCreateResult;
import kz.newt.eppclient.response.ContactInfoResult;
import kz.newt.eppclient.response.CreatedResult;
import kz.newt.eppclient.response.DomainInfoResult;
import kz.newt.eppclient.response.DomainRenewResult;
import kz.newt.eppclient.response.EmptyResult;
import kz.newt.eppclient.response.HostInfoResult;
import kz.newt.eppclient.response.PendingActionResult;
import kz.newt.eppclient.response.PollResult;
import kz.newt.eppclient.response.TransferResult;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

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
        envelope.command.clTRID = "epp-" + UUID.randomUUID();
        EppWire.Command target = envelope.command;
        List<Object> extensions = new ArrayList<>();

        if (command instanceof ContactCreate create) {
            target.create = container(createRequest(create));
            Object residence = createExtension(create);
            if (residence != null) extensions.add(residence);
            extensions.addAll(extensionElements(command, create.extensions(), greeting));
        } else if (command instanceof ContactCheck check) {
            var request = new ContactWire.CheckRequest();
            request.ids.addAll(check.ids());
            target.check = container(request);
        } else if (command instanceof ContactInfo info) {
            var request = new ContactWire.InfoRequest();
            request.id = info.id();
            if (!info.authInfo().isBlank())
                request.auth = new ContactWire.AuthInfo(info.authInfo());
            target.info = container(request);
        } else if (command instanceof ContactDelete delete) {
            var request = new ContactWire.DeleteRequest();
            request.id = delete.id();
            target.delete = container(request);
        } else if (command instanceof ContactUpdate update) {
            target.update = container(contactUpdateRequest(update));
            extensions.addAll(extensionElements(command, update.extensions(), greeting));
        } else if (command instanceof ContactTransfer transfer) {
            var request = new ContactWire.TransferRequest();
            request.id = transfer.id();
            if (!transfer.authInfo().isBlank())
                request.auth = new ContactWire.AuthInfo(transfer.authInfo());
            target.transfer = transferContainer(request, transfer.action());
        } else if (command instanceof DomainCheck check) {
            var request = new DomainWire.CheckRequest();
            request.names.addAll(check.names());
            target.check = container(request);
        } else if (command instanceof DomainInfo info) {
            var request = new DomainWire.InfoRequest();
            request.name = new DomainWire.Name(info.name(), info.hosts().wireValue());
            if (!info.authInfo().isBlank()) request.auth = new DomainWire.AuthInfo(info.authInfo());
            target.info = container(request);
        } else if (command instanceof DomainCreate create) {
            var request = new DomainWire.CreateRequest();
            request.name = create.name();
            request.period = period(create.years(), create.periodUnit());
            request.ns = nameservers(create.nameservers(), create.hostAttributes());
            request.registrant = blankToNull(create.registrant());
            for (var reference : create.contacts()) request.contacts.add(contact(reference));
            request.auth = new DomainWire.AuthInfo(create.authInfo());
            target.create = container(request);
            extensions.addAll(extensionElements(command, create.extensions(), greeting));
        } else if (command instanceof DomainDelete delete) {
            var request = new DomainWire.DeleteRequest();
            request.name = delete.name();
            target.delete = container(request);
        } else if (command instanceof DomainUpdate update) {
            target.update = container(domainUpdateRequest(update));
            extensions.addAll(extensionElements(command, update.extensions(), greeting));
        } else if (command instanceof DomainRenew renew) {
            var request = new DomainWire.RenewRequest();
            request.name = renew.name();
            request.currentExpiration = renew.currentExpiration().toString();
            request.period = period(renew.years(), "y");
            target.renew = container(request);
        } else if (command instanceof DomainTransfer transfer) {
            var request = new DomainWire.TransferRequest();
            request.name = transfer.name();
            request.period = period(transfer.years(), "y");
            if (!transfer.authInfo().isBlank())
                request.auth = new DomainWire.AuthInfo(transfer.authInfo());
            if (request.auth != null && !transfer.authInfoRoid().isBlank())
                request.auth.pw.roid = transfer.authInfoRoid();
            target.transfer = transferContainer(request, transfer.action());
        } else if (command instanceof HostCheck check) {
            var request = new HostWire.CheckRequest();
            request.names.addAll(check.names());
            target.check = container(request);
        } else if (command instanceof HostInfo info) {
            var request = new HostWire.InfoRequest();
            request.name = info.name();
            target.info = container(request);
        } else if (command instanceof HostCreate create) {
            var request = new HostWire.CreateRequest();
            request.name = create.name();
            for (var address : create.addresses()) request.addresses.add(hostAddress(address));
            target.create = container(request);
        } else if (command instanceof HostDelete delete) {
            var request = new HostWire.DeleteRequest();
            request.name = delete.name();
            target.delete = container(request);
        } else if (command instanceof HostUpdate update) {
            var request = new HostWire.UpdateRequest();
            request.name = update.name();
            request.add = hostChangeSet(update.addAddresses(), update.addStatuses());
            request.rem = hostChangeSet(update.removeAddresses(), update.removeStatuses());
            if (!update.newName().isBlank()) {
                request.chg = new HostWire.Change();
                request.chg.name = update.newName();
            }
            target.update = container(request);
        } else if (command instanceof Poll poll) {
            target.poll = new EppWire.PollRequest();
            target.poll.op = poll.acknowledge() ? "ack" : "req";
            target.poll.messageId = poll.acknowledge() ? poll.messageId() : null;
        } else if (!marshalCustom(command, target, greeting)) {
            throw new EppClientException("Unsupported command " + command.getClass().getName());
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
        if (transfer != null) {
            return new TransferResult(
                    text(transfer.name),
                    text(transfer.status),
                    text(transfer.requestedBy),
                    instant(transfer.requestedAt),
                    text(transfer.actedBy),
                    instant(transfer.actionDueAt),
                    instant(transfer.expiresAt));
        }
        var contactTransfer = value(response.resData, ContactWire.TransferData.class);
        if (contactTransfer != null) {
            return new TransferResult(
                    text(contactTransfer.id),
                    text(contactTransfer.status),
                    text(contactTransfer.requestedBy),
                    instant(contactTransfer.requestedAt),
                    text(contactTransfer.actedBy),
                    instant(contactTransfer.actionDueAt),
                    null);
        }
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
        return container == null
                ? null
                : container.values.stream()
                        .filter(type::isInstance)
                        .map(type::cast)
                        .findFirst()
                        .orElse(null);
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
        if (value == null || value.isBlank()) return null;
        try {
            return Instant.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw new EppClientException("Invalid EPP timestamp " + value, exception);
        }
    }

    protected static String text(String value) {
        return value == null ? "" : value;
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
                    elements.add(secDnsCreate(create));
                }
                case SecDnsUpdate update when command instanceof DomainUpdate -> {
                    requireAdvertised(greeting, List.of(StandardExtensions.SEC_DNS), "secDNS-1.1");
                    elements.add(secDnsUpdate(update));
                }
                case RgpRestore restore when command instanceof DomainUpdate -> {
                    requireAdvertised(greeting, List.of(StandardExtensions.RGP), "rgp-1.0");
                    elements.add(rgpUpdate(restore));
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

    private ContactWire.CreateRequest createRequest(ContactCreate command) {
        ContactWire.CreateRequest request = new ContactWire.CreateRequest();
        request.id = command.id();
        ContactWire.PostalInfo postal = new ContactWire.PostalInfo();
        postal.type = "int";
        postal.name = blankToNull(command.name());
        postal.organization = blankToNull(command.organization());
        postal.addr = new ContactWire.Address();
        postal.addr.streets.addAll(command.streets());
        postal.addr.city = command.city();
        postal.addr.province = blankToNull(command.province());
        postal.addr.postalCode = blankToNull(command.postalCode());
        postal.addr.country = command.country();
        request.postal.add(postal);
        if (command.localPostalInfo() != null)
            request.postal.add(postalInfo(command.localPostalInfo()));
        request.voice = phone(command.voice());
        request.fax = phone(command.fax());
        request.email = command.email();
        request.auth = new ContactWire.AuthInfo(command.authInfo());
        request.disclose = disclose(command.disclose());
        return request;
    }

    private static ContactWire.Disclose disclose(Disclose source) {
        if (source == null) return null;
        var result = new ContactWire.Disclose();
        result.flag = source.flag() ? "1" : "0";
        for (Disclose.Field field : Disclose.Field.values()) {
            if (!source.fields().contains(field)) continue;
            switch (field.element()) {
                case "name" -> result.names.add(new ContactWire.TypedEmpty(field.type()));
                case "org" -> result.orgs.add(new ContactWire.TypedEmpty(field.type()));
                case "addr" -> result.addrs.add(new ContactWire.TypedEmpty(field.type()));
                case "voice" -> result.voice = new EppWire.Empty();
                case "fax" -> result.fax = new EppWire.Empty();
                case "email" -> result.email = new EppWire.Empty();
                default -> throw new IllegalStateException(field.element());
            }
        }
        return result;
    }

    private ContactCreateResult createResult(EppWire.Response response) throws EppClientException {
        ContactWire.CreateData created = value(response.resData, ContactWire.CreateData.class);
        if (created == null) {
            throw new EppClientException(
                    "Successful contact:create response has no contact:creData");
        }
        return new ContactCreateResult(created.id, requiredInstant(created.createdAt, "crDate"));
    }

    private ContactInfoResult infoResult(EppWire.Response response) throws EppClientException {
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
        List<Object> extensions =
                response.extension == null ? List.of() : response.extension.values;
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
                residenceDetails(extensions),
                info.statuses.stream()
                        .map(status -> text(status.code))
                        .filter(code -> !code.isEmpty())
                        .toList(),
                text(info.sponsoringClientId));
    }

    private DomainInfoResult domainInfoResult(EppWire.Response response) throws EppClientException {
        DomainWire.InfoData info = value(response.resData, DomainWire.InfoData.class);
        if (info == null) {
            throw new EppClientException("Successful domain:info response has no domain:infData");
        }
        List<Object> extensions =
                response.extension == null ? List.of() : response.extension.values;
        var rgp = value(response.extension, RgpWire.InfoData.class);
        return new DomainInfoResult(
                text(info.name),
                text(info.roid),
                info.statuses.stream()
                        .map(status -> text(status.code))
                        .filter(code -> !code.isEmpty())
                        .toList(),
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
                legalInfo(extensions),
                text(info.createdAt).trim(),
                secDnsInfo(value(response.extension, SecDnsWire.InfoData.class)),
                rgp == null
                        ? List.of()
                        : rgp.statuses.stream()
                                .map(status -> text(status.code))
                                .filter(code -> !code.isEmpty())
                                .toList(),
                domainInfoExtensions(extensions),
                info.ns == null
                        ? List.of()
                        : info.ns.hostAttributes.stream()
                                .map(
                                        attribute ->
                                                new DomainInfoResult.NameServerAttribute(
                                                        text(attribute.hostName),
                                                        attribute.addresses.stream()
                                                                .map(
                                                                        address ->
                                                                                new DomainInfoResult
                                                                                        .Address(
                                                                                        text(
                                                                                                address.value),
                                                                                        address.ipVersion
                                                                                                        == null
                                                                                                ? "v4"
                                                                                                : address.ipVersion))
                                                                .toList()))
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
                data.keyData.stream().map(AbstractEppCodec::secDnsKey).toList());
    }

    private static DomainInfoResult.Key secDnsKey(SecDnsWire.KeyData key) {
        return new DomainInfoResult.Key(
                key.flags, key.protocol, key.alg, text(key.pubKey).replaceAll("\\s", ""));
    }

    private EppWire.Response response(String xml, Map<String, String> aliases)
            throws EppClientException {
        EppWire.Envelope envelope = binding.unmarshal(xml, aliases);
        if (envelope.response == null) throw new EppClientException("XML is not an EPP response");
        return envelope.response;
    }

    private static List<EppResult> results(EppWire.Response response) throws EppClientException {
        if (response.result == null || response.result.isEmpty()) {
            throw new EppClientException("EPP response has no result code");
        }
        List<EppResult> results = new ArrayList<>();
        for (EppWire.Result value : response.result) {
            if (value.code < 1000 || value.code >= 3000)
                throw new EppClientException("Invalid EPP result code");
            results.add(new EppResult(value.code, value.msg, extendedErrors(value.unknown)));
        }
        if (results.size() > 1 && results.stream().anyMatch(EppResult::success))
            throw new EppClientException("A successful EPP response must have one result");
        return List.copyOf(results);
    }

    /**
     * Reads RFC 5730 {@code <value>} and {@code <extValue>} of one result. KazNIC puts the
     * offending element straight into {@code extValue} without the {@code <value>} wrapper, so both
     * forms are accepted. Secrets are masked before the text leaves the codec.
     */
    private static List<EppExtendedError> extendedErrors(List<Object> resultChildren) {
        List<EppExtendedError> errors = new ArrayList<>();
        for (Object child : resultChildren) {
            if (!(child instanceof Element element)
                    || !EppWire.EPP.equals(element.getNamespaceURI())) continue;
            if ("value".equals(element.getLocalName())) {
                errors.add(extendedError(firstElement(element, null), ""));
            } else if ("extValue".equals(element.getLocalName())) {
                Element wrapper = firstElement(element, "value");
                Element reason = firstElement(element, "reason");
                Element offending =
                        wrapper != null
                                ? firstElement(wrapper, null)
                                : firstElement(element, null, "reason");
                errors.add(extendedError(offending, reason == null ? "" : normalized(reason)));
            }
        }
        return errors;
    }

    private static EppExtendedError extendedError(Element offending, String reason) {
        if (offending == null) return new EppExtendedError("", "", reason);
        Element copy = (Element) offending.cloneNode(true);
        XmlRedactor.redactNode(copy);
        return new EppExtendedError(copy.getNodeName(), normalized(copy), reason);
    }

    /**
     * First child element; a non-null EPP local name selects it, excluded EPP names are skipped.
     */
    private static Element firstElement(
            Element parent, String eppName, String... excludedEppNames) {
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (!(node instanceof Element element)) continue;
            boolean epp = EppWire.EPP.equals(element.getNamespaceURI());
            if (eppName != null) {
                if (epp && eppName.equals(element.getLocalName())) return element;
            } else if (!epp || !List.of(excludedEppNames).contains(element.getLocalName())) {
                return element;
            }
        }
        return null;
    }

    private static String normalized(Node node) {
        return node.getTextContent().replaceAll("\\s+", " ").trim();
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
        EppWire.ObjectContainer container = new EppWire.ObjectContainer();
        container.value = value;
        return container;
    }

    private static ContactWire.Phone phone(String value) {
        return value == null || value.isBlank() ? null : new ContactWire.Phone(value);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private Object readData(EppWire.Response response, EppCommand<?> command, int code, String xml)
            throws EppClientException {
        return switch (command) {
            case ContactCheck check -> contactCheckResult(response, check);
            case DomainCheck check -> domainCheckResult(response, check);
            case HostCheck check -> hostCheckResult(response, check);
            case ContactCreate create -> {
                var data = createResult(response);
                verifyIdentifier(create.id(), data.id(), contactIdentifiersIgnoreCase());
                yield data;
            }
            case ContactInfo info -> {
                var data = infoResult(response);
                verifyIdentifier(info.id(), data.id(), contactIdentifiersIgnoreCase());
                yield data;
            }
            case DomainInfo info -> {
                var data = domainInfoResult(response);
                verifyIdentifier(info.name(), data.name(), true);
                yield data;
            }
            case HostInfo info -> hostInfoResult(response, info);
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
                yield new TransferResult(
                        data.name,
                        text(data.status),
                        text(data.requestedBy),
                        instant(data.requestedAt),
                        text(data.actedBy),
                        instant(data.actionDueAt),
                        instant(data.expiresAt));
            }
            case ContactTransfer transfer -> {
                var data = requiredData(response, ContactWire.TransferData.class);
                verifyIdentifier(transfer.id(), data.id, false);
                yield new TransferResult(
                        data.id,
                        text(data.status),
                        text(data.requestedBy),
                        instant(data.requestedAt),
                        text(data.actedBy),
                        instant(data.actionDueAt),
                        null);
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

    private CheckResult contactCheckResult(EppWire.Response response, ContactCheck command)
            throws EppClientException {
        var data = requiredData(response, ContactWire.CheckData.class);
        List<Availability> items = new ArrayList<>();
        for (var item : data.items) {
            if (item.id == null) throw new EppClientException("Missing contact check identifier");
            items.add(
                    new Availability(
                            requiredText(item.id.value, "contact id"),
                            availability(item.id.available),
                            text(item.reason)));
        }
        return checked(items, command.ids(), contactIdentifiersIgnoreCase());
    }

    private static CheckResult domainCheckResult(EppWire.Response response, DomainCheck command)
            throws EppClientException {
        var data = requiredData(response, DomainWire.CheckData.class);
        List<Availability> items = new ArrayList<>();
        for (var item : data.items) {
            if (item.name == null) throw new EppClientException("Missing domain check identifier");
            items.add(
                    new Availability(
                            requiredText(item.name.value, "domain name"),
                            availability(item.name.available),
                            text(item.reason)));
        }
        return checked(items, command.names(), true);
    }

    private static CheckResult hostCheckResult(EppWire.Response response, HostCheck command)
            throws EppClientException {
        var data = requiredData(response, HostWire.CheckData.class);
        List<Availability> items = new ArrayList<>();
        for (var item : data.items) {
            if (item.name == null) throw new EppClientException("Missing host check identifier");
            items.add(
                    new Availability(
                            requiredText(item.name.value, "host name"),
                            availability(item.name.available),
                            text(item.reason)));
        }
        return checked(items, command.names(), true);
    }

    private static CheckResult checked(
            List<Availability> items, List<String> requested, boolean ignoreCase)
            throws EppClientException {
        Set<String> expected = new HashSet<>();
        for (String id : requested) expected.add(checkKey(id, ignoreCase));
        Set<String> received = new HashSet<>();
        for (Availability item : items) {
            String key = checkKey(item.id(), ignoreCase);
            if (!expected.contains(key) || !received.add(key))
                throw new EppClientException(
                        "Unexpected or duplicate check identifier: " + item.id());
        }
        if (!received.equals(expected))
            throw new EppClientException("Check response is missing requested identifiers");
        return new CheckResult(items);
    }

    private static String checkKey(String value, boolean ignoreCase) {
        return ignoreCase ? value.toLowerCase(Locale.ROOT) : value;
    }

    private static boolean availability(String value) throws EppClientException {
        return switch (text(value).trim()) {
            case "1", "true" -> true;
            case "0", "false" -> false;
            default -> throw new EppClientException("Missing or invalid avail attribute");
        };
    }

    private static HostInfoResult hostInfoResult(EppWire.Response response, HostInfo command)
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

    private static String pollObjectXml(String xml) {
        var document = SecureXml.parse(xml);
        var containers = document.getElementsByTagNameNS(EppWire.EPP, "resData");
        if (containers.getLength() == 0) return "";
        Element object = firstElement((Element) containers.item(0), null);
        if (object == null) return "";
        var copy = SecureXml.newDocument();
        copy.appendChild(copy.importNode(object, true));
        return XmlRedactor.redact(SecureXml.serializeCompact(copy));
    }

    protected static <T> T requiredData(EppWire.Response response, Class<T> type)
            throws EppClientException {
        T data = value(response.resData, type);
        if (data == null)
            throw new EppClientException("Successful response has no " + type.getSimpleName());
        return data;
    }

    private static void verifyIdentifier(String expected, String actual, boolean ignoreCase)
            throws EppClientException {
        String value = requiredText(actual, "object identifier");
        if (!(ignoreCase ? expected.equalsIgnoreCase(value) : expected.equals(value)))
            throw new EppClientException(
                    "Response identifier " + value + " does not match request " + expected);
    }

    private static String requiredText(String value, String name) throws EppClientException {
        if (value == null || value.isBlank())
            throw new EppClientException("Response missing " + name);
        return value.trim();
    }

    private static Instant requiredInstant(String value, String name) throws EppClientException {
        return instant(requiredText(value, name));
    }

    private static EppWire.ObjectContainer transferContainer(
            Object request, TransferAction action) {
        var result = container(request);
        result.op = action.wire();
        return result;
    }

    private static DomainWire.Period period(Integer value, String unit) {
        if (value == null) return null;
        var result = new DomainWire.Period();
        result.value = value;
        result.unit = unit;
        return result;
    }

    private static DomainWire.Ns nameservers(List<String> names) {
        return nameservers(names, List.of());
    }

    private static DomainWire.Ns nameservers(
            List<String> names, List<DomainHostAttribute> hostAttributes) {
        if (names.isEmpty() && hostAttributes.isEmpty()) return null;
        var result = new DomainWire.Ns();
        result.hostObjects.addAll(names);
        for (DomainHostAttribute attribute : hostAttributes) {
            var wire = new DomainWire.HostAttribute();
            wire.hostName = attribute.hostName();
            for (HostAddress address : attribute.addresses()) {
                var hostAddress = new DomainWire.HostAttributeAddress();
                hostAddress.ipVersion = address.ipVersion();
                hostAddress.value = address.address();
                wire.addresses.add(hostAddress);
            }
            result.hostAttributes.add(wire);
        }
        return result;
    }

    private static DomainWire.Contact contact(ContactReference source) {
        var result = new DomainWire.Contact();
        result.type = source.type();
        result.id = source.id();
        return result;
    }

    private static DomainWire.UpdateRequest domainUpdateRequest(DomainUpdate update) {
        var request = new DomainWire.UpdateRequest();
        request.name = update.name();
        request.add =
                domainChangeSet(
                        update.addNameservers(),
                        update.addHostAttributes(),
                        update.addContacts(),
                        update.addStatuses());
        request.rem =
                domainChangeSet(
                        update.removeNameservers(),
                        update.removeHostAttributes(),
                        update.removeContacts(),
                        update.removeStatuses());
        boolean restore = update.extensions().stream().anyMatch(RgpRestore.class::isInstance);
        if (!update.registrant().isBlank() || !update.authInfo().isBlank() || restore) {
            // RFC 3915 3.2.1: a restore is carried by a domain:update with an empty domain:chg.
            request.chg = new DomainWire.Change();
            request.chg.registrant = blankToNull(update.registrant());
            if (!update.authInfo().isBlank())
                request.chg.auth = new DomainWire.AuthInfo(update.authInfo());
        }
        return request;
    }

    private static DomainWire.ChangeSet domainChangeSet(
            List<String> names,
            List<DomainHostAttribute> hostAttributes,
            List<ContactReference> contacts,
            List<String> statuses) {
        if (names.isEmpty() && hostAttributes.isEmpty() && contacts.isEmpty() && statuses.isEmpty())
            return null;
        var result = new DomainWire.ChangeSet();
        result.ns = nameservers(names, hostAttributes);
        for (var reference : contacts) result.contacts.add(contact(reference));
        for (String status : statuses) {
            var wire = new DomainWire.Status();
            wire.code = status;
            result.statuses.add(wire);
        }
        return result;
    }

    private static SecDnsWire.Create secDnsCreate(SecDnsCreate source) {
        var result = new SecDnsWire.Create();
        result.maxSigLife = source.maxSigLife();
        source.dsData().forEach(ds -> result.dsData.add(dsData(ds)));
        source.keyData().forEach(key -> result.keyData.add(keyData(key)));
        return result;
    }

    private static SecDnsWire.Update secDnsUpdate(SecDnsUpdate source) {
        var result = new SecDnsWire.Update();
        result.urgent = source.urgent() ? Boolean.TRUE : null;
        if (source.removeAll() || !source.removeDs().isEmpty() || !source.removeKeys().isEmpty()) {
            result.rem = new SecDnsWire.Remove();
            if (source.removeAll()) result.rem.all = Boolean.TRUE;
            source.removeDs().forEach(ds -> result.rem.dsData.add(dsData(ds)));
            source.removeKeys().forEach(key -> result.rem.keyData.add(keyData(key)));
        }
        if (!source.addDs().isEmpty() || !source.addKeys().isEmpty()) {
            result.add = new SecDnsWire.Add();
            source.addDs().forEach(ds -> result.add.dsData.add(dsData(ds)));
            source.addKeys().forEach(key -> result.add.keyData.add(keyData(key)));
        }
        if (source.maxSigLife() != null) {
            result.chg = new SecDnsWire.Change();
            result.chg.maxSigLife = source.maxSigLife();
        }
        return result;
    }

    private static SecDnsWire.DsData dsData(DsData source) {
        var result = new SecDnsWire.DsData();
        result.keyTag = source.keyTag();
        result.alg = source.algorithm();
        result.digestType = source.digestType();
        result.digest = source.digest();
        result.keyData = source.keyData() == null ? null : keyData(source.keyData());
        return result;
    }

    private static SecDnsWire.KeyData keyData(KeyData source) {
        var result = new SecDnsWire.KeyData();
        result.flags = source.flags();
        result.protocol = source.protocol();
        result.alg = source.algorithm();
        result.pubKey = source.publicKey();
        return result;
    }

    private static RgpWire.Update rgpUpdate(RgpRestore source) {
        var result = new RgpWire.Update();
        result.restore = new RgpWire.Restore();
        result.restore.op = source.operation().wire();
        if (source.report() != null) {
            var report = source.report();
            var wire = new RgpWire.Report();
            wire.preData = report.preData();
            wire.postData = report.postData();
            wire.delTime = report.deletedAt().toString();
            wire.resTime = report.restoredAt().toString();
            wire.resReason = report.reason();
            wire.statements.addAll(report.statements());
            wire.other = blankToNull(report.other());
            result.restore.report = wire;
        }
        return result;
    }

    private static HostWire.Address hostAddress(HostAddress source) {
        var result = new HostWire.Address();
        result.value = source.address();
        result.ipVersion = source.ipVersion();
        return result;
    }

    private static HostWire.ChangeSet hostChangeSet(
            List<HostAddress> addresses, List<String> statuses) {
        if (addresses.isEmpty() && statuses.isEmpty()) return null;
        var result = new HostWire.ChangeSet();
        for (var address : addresses) result.addresses.add(hostAddress(address));
        for (String status : statuses) {
            var wire = new HostWire.Status();
            wire.code = status;
            result.statuses.add(wire);
        }
        return result;
    }

    private static ContactWire.ChangeSet contactChangeSet(List<String> statuses) {
        if (statuses.isEmpty()) return null;
        var result = new ContactWire.ChangeSet();
        for (String status : statuses) {
            var wire = new ContactWire.Status();
            wire.code = status;
            result.statuses.add(wire);
        }
        return result;
    }

    private static ContactWire.UpdateRequest contactUpdateRequest(ContactUpdate source) {
        var request = new ContactWire.UpdateRequest();
        request.id = source.id();
        request.add = contactChangeSet(source.addStatuses());
        request.rem = contactChangeSet(source.removeStatuses());
        if (!source.postalInfo().isEmpty()
                || source.voice() != null
                || source.fax() != null
                || source.email() != null
                || source.authInfo() != null
                || source.disclose() != null) {
            request.chg = new ContactWire.Change();
            for (var postal : source.postalInfo()) request.chg.postalInfos.add(postalInfo(postal));
            if (source.voice() != null) request.chg.voice = new ContactWire.Phone(source.voice());
            if (source.fax() != null) request.chg.fax = new ContactWire.Phone(source.fax());
            request.chg.email = source.email();
            if (source.authInfo() != null) {
                request.chg.auth = new ContactWire.AuthInfo();
                if (source.authInfo().isBlank()) request.chg.auth.clear = new EppWire.Empty();
                else request.chg.auth.pw = source.authInfo();
            }
            request.chg.disclose = disclose(source.disclose());
        }
        return request;
    }

    private static ContactWire.PostalInfo postalInfo(PostalInfo source) {
        var result = new ContactWire.PostalInfo();
        result.type = source.type();
        result.name = source.name();
        result.organization = source.organization();
        if (source.city() != null) {
            result.addr = new ContactWire.Address();
            result.addr.streets.addAll(source.streets());
            result.addr.city = source.city();
            result.addr.province = blankToNull(source.province());
            result.addr.postalCode = blankToNull(source.postalCode());
            result.addr.country = source.country();
        }
        return result;
    }
}
