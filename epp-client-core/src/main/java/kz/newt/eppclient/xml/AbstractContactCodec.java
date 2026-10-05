package kz.newt.eppclient.xml;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.Marshaller;
import java.io.StringWriter;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import kz.newt.eppclient.EppClientException;
import kz.newt.eppclient.EppReply;
import kz.newt.eppclient.EppResult;
import kz.newt.eppclient.command.ContactCreate;
import kz.newt.eppclient.command.ContactDelete;
import kz.newt.eppclient.command.ContactInfo;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.command.ResidenceDetails;
import kz.newt.eppclient.profile.EppGreeting;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.ContactCreateResult;
import kz.newt.eppclient.response.ContactInfoResult;
import kz.newt.eppclient.response.EmptyResult;
import org.w3c.dom.Document;

/** Template Method codec: core owns RFC XML, profiles contribute only version extensions. */
public abstract class AbstractContactCodec implements EppCodec {
    private final ProfileId profileId;
    private final JAXBContext context;

    protected AbstractContactCodec(ProfileId profileId, Class<?>... extensionTypes) {
        this.profileId = java.util.Objects.requireNonNull(profileId, "profileId");
        List<Class<?>> types = new ArrayList<>();
        types.add(ContactWire.Envelope.class);
        types.add(ContactWire.CreateRequest.class);
        types.add(ContactWire.InfoRequest.class);
        types.add(ContactWire.DeleteRequest.class);
        types.add(ContactWire.CreateData.class);
        types.add(ContactWire.InfoData.class);
        types.addAll(List.of(extensionTypes));
        try {
            context = JAXBContext.newInstance(types.toArray(Class<?>[]::new));
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot initialize JAXB for " + profileId, exception);
        }
    }

    @Override
    public final ProfileId profileId() {
        return profileId;
    }

    @Override
    public final String marshal(EppCommand<?> command, EppGreeting greeting)
            throws EppClientException {
        requireProfile(command);
        ContactWire.Envelope envelope = new ContactWire.Envelope();
        envelope.command = new ContactWire.Command();
        envelope.command.clTRID = "epp-" + UUID.randomUUID();

        if (command instanceof ContactCreate create) {
            envelope.command.create = container(createRequest(create));
            Object extension = createExtension(create);
            if (extension != null) {
                envelope.command.extension = new ContactWire.Extension();
                envelope.command.extension.values.add(extension);
            }
        } else if (command instanceof ContactInfo info) {
            ContactWire.InfoRequest request = new ContactWire.InfoRequest();
            request.id = info.id();
            if (!info.authInfo().isBlank())
                request.auth = new ContactWire.AuthInfo(info.authInfo());
            envelope.command.info = container(request);
        } else if (command instanceof ContactDelete delete) {
            ContactWire.DeleteRequest request = new ContactWire.DeleteRequest();
            request.id = delete.id();
            envelope.command.delete = container(request);
        } else {
            throw new EppClientException("Unsupported command " + command.getClass().getName());
        }

        try {
            Marshaller marshaller = context.createMarshaller();
            marshaller.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, true);
            marshaller.setProperty(Marshaller.JAXB_ENCODING, "UTF-8");
            StringWriter output = new StringWriter();
            marshaller.marshal(envelope, output);
            return rewriteOutbound(output.toString(), greeting);
        } catch (Exception exception) {
            throw new EppClientException("Cannot marshal " + command.operation(), exception);
        }
    }

    @Override
    public final <R> EppReply<R> unmarshal(String xml, EppCommand<R> command, EppGreeting greeting)
            throws EppClientException {
        requireProfile(command);
        ContactWire.Response response = response(rewriteInbound(xml));
        EppResult result = result(response);
        Object data = null;
        if (result.success()) {
            if (command instanceof ContactCreate) data = createResult(response);
            if (command instanceof ContactInfo) data = infoResult(response);
            if (command instanceof ContactDelete) data = EmptyResult.INSTANCE;
        }
        @SuppressWarnings("unchecked")
        R typed = (R) data;
        return new EppReply<>(result, typed, XmlRedactor.redact(xml));
    }

    @Override
    public final EppReply<Void> unmarshalSession(String xml) throws EppClientException {
        ContactWire.Response response = response(xml);
        return new EppReply<>(result(response), null, XmlRedactor.redact(xml));
    }

    protected Object createExtension(ContactCreate command) {
        return null;
    }

    protected ResidenceDetails residenceDetails(List<Object> extensionValues) {
        return null;
    }

    /** Canonical namespace to every accepted server alias. */
    protected Map<String, List<String>> namespaceAliases() {
        return Map.of();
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

    private String rewriteInbound(String xml) {
        Map<String, String> replacements = new LinkedHashMap<>();
        for (var entry : namespaceAliases().entrySet()) {
            for (String alias : entry.getValue()) {
                if (!entry.getKey().equals(alias)) replacements.put(alias, entry.getKey());
            }
        }
        return SecureXml.rewriteNamespaces(xml, replacements);
    }

    private ContactWire.CreateRequest createRequest(ContactCreate command) {
        ContactWire.CreateRequest request = new ContactWire.CreateRequest();
        request.id = command.id();
        ContactWire.PostalInfo postal = new ContactWire.PostalInfo();
        postal.type = "int";
        postal.name = command.name();
        postal.organization = blankToNull(command.organization());
        postal.addr = new ContactWire.Address();
        postal.addr.streets.addAll(command.streets());
        postal.addr.city = command.city();
        postal.addr.province = blankToNull(command.province());
        postal.addr.postalCode = command.postalCode();
        postal.addr.country = command.country();
        request.postal.add(postal);
        request.voice = phone(command.voice());
        request.fax = phone(command.fax());
        request.email = command.email();
        request.auth = new ContactWire.AuthInfo(command.authInfo());
        return request;
    }

    private ContactCreateResult createResult(ContactWire.Response response)
            throws EppClientException {
        ContactWire.CreateData created = value(response.resData, ContactWire.CreateData.class);
        if (created == null) {
            throw new EppClientException(
                    "Successful contact:create response has no contact:creData");
        }
        return new ContactCreateResult(created.id, instant(created.createdAt));
    }

    private ContactInfoResult infoResult(ContactWire.Response response) throws EppClientException {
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
                residenceDetails(extensions));
    }

    private ContactWire.Response response(String xml) throws EppClientException {
        try {
            Document document = SecureXml.parse(xml);
            var root = document.getDocumentElement();
            if (!ContactWire.EPP.equals(root.getNamespaceURI())
                    || !"epp".equals(root.getLocalName())) {
                throw new EppClientException("XML is not an EPP envelope");
            }
            ContactWire.Envelope envelope =
                    context.createUnmarshaller()
                            .unmarshal(document, ContactWire.Envelope.class)
                            .getValue();
            if (envelope.response == null)
                throw new EppClientException("XML is not an EPP response");
            return envelope.response;
        } catch (EppClientException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new EppClientException("Cannot parse EPP response", exception);
        }
    }

    private static EppResult result(ContactWire.Response response) throws EppClientException {
        if (response.result == null || response.result.isEmpty()) {
            throw new EppClientException("EPP response has no result code");
        }
        ContactWire.Result primary = response.result.getFirst();
        if (primary.code < 1000 || primary.code >= 3000) {
            throw new EppClientException("Invalid EPP result code");
        }
        return new EppResult(primary.code, primary.msg);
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

    private static ContactWire.ObjectContainer container(Object value) {
        ContactWire.ObjectContainer container = new ContactWire.ObjectContainer();
        container.value = value;
        return container;
    }

    private static <T> T value(ContactWire.Extension container, Class<T> type) {
        return container == null
                ? null
                : container.values.stream()
                        .filter(type::isInstance)
                        .map(type::cast)
                        .findFirst()
                        .orElse(null);
    }

    private static ContactWire.Phone phone(String value) {
        return value == null || value.isBlank() ? null : new ContactWire.Phone(value);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    private static Instant instant(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }
}
