package kz.newt.eppclient;

import static kz.newt.eppclient.protocol.EppDomSupport.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import kz.newt.eppclient.command.ContactDisclosureField;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.response.EppResponseData;
import kz.newt.eppclient.response.EppResponses;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/** Secure namespace-aware parsing and XML helpers used by the EPP client. */
public final class EppXml {
    private static final int MAX_RAW_COMMAND_BYTES = 1024 * 1024;
    public static final String EPP_URI = "urn:ietf:params:xml:ns:epp-1.0";
    public static final String CONTACT_URI = "urn:ietf:params:xml:ns:contact-1.0";
    public static final String DOMAIN_URI = "urn:ietf:params:xml:ns:domain-1.0";
    public static final String HOST_URI = "urn:ietf:params:xml:ns:host-1.0";
    public static final String CONTACT_EXTENSION_URI = "urn:kaznic:params:xml:ns:contact-ext-1.0";
    public static final String SERVER_LOCATION_EXTENSION_URI =
            "urn:kaznic:params:xml:ns:srvloc-1.0";
    public static final String KZ_LAW_EXTENSION_1_URI = "urn:kaznic:params:xml:ns:kz-law-ext-1.0";
    public static final String KZ_LAW_EXTENSION_2_URI = "urn:kaznic:params:xml:ns:kz-law-ext-2.0";
    public static final String ACCOUNT_EXTENSION_URI = "urn:kaznic:params:xml:ns:account-1.0";
    public static final String RGP_EXTENSION_URI = "urn:ietf:params:xml:ns:rgp-1.0";
    public static final String DNSSEC_EXTENSION_URI = "urn:ietf:params:xml:ns:secDNS-1.1";

    /**
     * externalIdValue содержит ИИН/БИН — персональный идентификатор, скрываемый наравне с паролями.
     */
    private static final Set<String> SECRET_ELEMENTS =
            Set.of("pw", "password", "signatureValue", "publicKey", "digest", "externalIdValue");

    private EppXml() {}

    public static String escape(String value) {
        return Objects.requireNonNull(value)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    /** Validates an expert-mode XML frame without executing it. */
    public static void validateRawCommand(String xml) {
        Objects.requireNonNull(xml, "xml");
        if (xml.getBytes(StandardCharsets.UTF_8).length > MAX_RAW_COMMAND_BYTES) {
            throw new IllegalArgumentException("Raw EPP XML must not exceed 1 MiB");
        }
        Document document = parse(xml);
        Element root = document.getDocumentElement();
        if (root == null
                || !"epp".equals(root.getLocalName())
                || !EPP_URI.equals(root.getNamespaceURI())) {
            throw new IllegalArgumentException("Raw XML must have an EPP 1.0 <epp> root element");
        }
        Element command = child(root, "command");
        if (command == null) {
            throw new IllegalArgumentException("Expert mode accepts only an EPP <command> frame");
        }
        if (child(command, "login") != null || child(command, "logout") != null) {
            throw new IllegalArgumentException(
                    "Login and logout are controlled by the application session");
        }
    }

    static EppGreeting greeting(String xml) {
        Document document = parse(xml);
        Element root = requireEppRoot(document);
        Element greeting = child(root, EPP_URI, "greeting");
        if (greeting == null)
            throw new IllegalArgumentException(
                    "The server response does not contain an EPP greeting");
        return new EppGreeting(
                textSame(greeting, "svID"),
                instant(textSame(greeting, "svDate")),
                textsSame(greeting, "version"),
                textsSame(greeting, "lang"),
                textsSame(greeting, "objURI"),
                textsSame(greeting, "extURI"),
                xml);
    }

    static EppReply<EppResponses.NoData> reply(String xml) {
        return reply(xml, null, EppNamespaces.canonical());
    }

    static <R extends EppResponseData> EppReply<R> reply(String xml, EppCommand<R> command) {
        return reply(xml, command, EppNamespaces.canonical());
    }

    static <R extends EppResponseData> EppReply<R> reply(
            String xml, EppCommand<R> command, EppNamespaces namespaces) {
        Document document = parse(xml);
        Element root = requireEppRoot(document);
        Element response = child(root, EPP_URI, "response");
        if (response == null)
            throw new IllegalArgumentException(
                    "The server response does not contain an EPP response");
        List<Element> resultNodes = children(response, EPP_URI, "result");
        if (resultNodes.isEmpty()) {
            throw new IllegalArgumentException(
                    "The server response does not contain an EPP result");
        }
        List<EppResult> results = new ArrayList<>();
        for (Element result : resultNodes) {
            List<EppExtendedError> errors = new ArrayList<>();
            for (Element extValue : children(result, "extValue")) {
                Element value = child(extValue, "value");
                errors.add(
                        new EppExtendedError(
                                value == null ? "" : innerXml(value), text(extValue, "reason")));
            }
            results.add(
                    new EppResult(
                            integer(result.getAttribute("code"), "EPP result code"),
                            text(result, "msg"),
                            errors));
        }

        Element transaction = child(response, EPP_URI, "trID");
        EppPollQueue queue = parseQueue(child(response, EPP_URI, "msgQ"));
        R data = null;
        if (results.stream().allMatch(result -> result.code() >= 1_000 && result.code() < 2_000)) {
            data = parsePayload(document, command, namespaces);
        }
        return new EppReply<>(
                results,
                data,
                queue,
                transaction == null ? "" : text(transaction, "clTRID"),
                transaction == null ? "" : text(transaction, "svTRID"),
                xml);
    }

    @SuppressWarnings("unchecked")
    private static <R extends EppResponseData> R parsePayload(
            Document document, EppCommand<R> command, EppNamespaces namespaces) {
        if (command == null) return (R) EppResponses.NoData.INSTANCE;
        String operation = command.operation();
        Object data =
                switch (operation) {
                    case "contact:check" -> contactCheck(document);
                    case "contact:create" -> contactCreate(document);
                    case "contact:info" -> contactInfo(document, namespaces);
                    case "contact:update" -> new EppResponses.ContactUpdate();
                    case "contact:delete" -> new EppResponses.ContactDelete();
                    case "contact:transfer:query",
                            "contact:transfer:request",
                            "contact:transfer:approve",
                            "contact:transfer:reject",
                            "contact:transfer:cancel" ->
                            contactTransfer(document);
                    case "domain:check" -> domainCheck(document);
                    case "domain:create" -> domainCreate(document);
                    case "domain:info" -> domainInfo(document, namespaces, kzLawNamespace(command));
                    case "domain:renew" -> domainRenew(document);
                    case "domain:transfer:query",
                            "domain:transfer:request",
                            "domain:transfer:approve",
                            "domain:transfer:reject",
                            "domain:transfer:cancel" ->
                            domainTransfer(document);
                    case "domain:update" ->
                            new EppResponses.DomainUpdate(
                                    textsInNamespace(
                                            document,
                                            namespaces.uri(kzLawNamespace(command)),
                                            "signatureHash"));
                    case "domain:delete" -> new EppResponses.DomainDelete();
                    case "domain:restore:request", "domain:restore:report" ->
                            new EppResponses.RgpRestore(
                                    attribute(
                                            firstInNamespace(
                                                    document,
                                                    namespaces.uri(RGP_EXTENSION_URI),
                                                    "rgpStatus"),
                                            "s"));
                    case "host:check" -> hostCheck(document);
                    case "host:create" -> hostCreate(document);
                    case "host:info" -> hostInfo(document);
                    case "host:update" -> new EppResponses.HostUpdate();
                    case "host:delete" -> new EppResponses.HostDelete();
                    case "account:info" -> accountInfo(document, namespaces);
                    case "poll:req" -> new EppResponses.Poll(pollEvent(document));
                    case "poll:ack" -> new EppResponses.PollAck();
                    case "raw:command" -> rawResponse(document);
                    default -> EppResponses.NoData.INSTANCE;
                };
        if (data == null && requiresPayload(operation)) {
            throw new IllegalArgumentException(
                    "Successful EPP response is missing the required payload for " + operation);
        }
        return (R) data;
    }

    private static boolean requiresPayload(String operation) {
        return operation.endsWith(":check")
                || operation.endsWith(":create")
                || operation.endsWith(":info")
                || operation.contains(":transfer:")
                || "domain:renew".equals(operation);
    }

    private static String kzLawNamespace(EppCommand<?> command) {
        return command.specification() == EppSpecification.KAZNIC_2025_01_01
                ? KZ_LAW_EXTENSION_1_URI
                : KZ_LAW_EXTENSION_2_URI;
    }

    private static EppResponses.ContactCheck contactCheck(Document document) {
        List<EppResponses.Availability> items = availability(document, CONTACT_URI, "cd", "id");
        return items.isEmpty() ? null : new EppResponses.ContactCheck(items);
    }

    private static EppResponses.DomainCheck domainCheck(Document document) {
        return new EppResponses.DomainCheck(availability(document, DOMAIN_URI, "cd", "name"));
    }

    private static EppResponses.HostCheck hostCheck(Document document) {
        return new EppResponses.HostCheck(availability(document, HOST_URI, "cd", "name"));
    }

    private static List<EppResponses.Availability> availability(
            Document document, String namespace, String rowName, String valueName) {
        List<EppResponses.Availability> result = new ArrayList<>();
        NodeList rows = document.getElementsByTagNameNS(namespace, rowName);
        for (int i = 0; i < rows.getLength(); i++) {
            Element row = (Element) rows.item(i);
            Element value = child(row, namespace, valueName);
            if (value != null) {
                if (!value.hasAttribute("avail")) {
                    throw new IllegalArgumentException(
                            "EPP check response item is missing the avail attribute: "
                                    + value.getTextContent().trim());
                }
                Element reason = childSame(row, "reason");
                result.add(
                        new EppResponses.Availability(
                                value.getTextContent().trim(),
                                booleanValue(value.getAttribute("avail")),
                                reason == null ? "" : reason.getTextContent().trim(),
                                reason == null ? null : language(reason)));
            }
        }
        return result;
    }

    private static EppResponses.ContactCreate contactCreate(Document document) {
        Element data = firstInNamespace(document, CONTACT_URI, "creData");
        if (data == null) return null;
        Instant created = instant(textSame(data, "crDate"));
        if (created == null) {
            throw new IllegalArgumentException("Contact create response is missing contact:crDate");
        }
        return new EppResponses.ContactCreate(
                requireText(textSame(data, "id"), "contact:id"), created);
    }

    private static EppResponses.ContactInfo contactInfo(
            Document document, EppNamespaces namespaces) {
        Element data = firstInNamespace(document, CONTACT_URI, "infData");
        if (data == null) return null;
        return new EppResponses.ContactInfo(
                requireText(textSame(data, "id"), "contact:id"),
                requireText(textSame(data, "roid"), "contact:roid"),
                statuses(data),
                postalInfo(data),
                phone(data, "voice"),
                phone(data, "fax"),
                requireText(textSame(data, "email"), "contact:email"),
                contactAuthInfo(data),
                requireText(textSame(data, "clID"), "contact:clID"),
                textSame(data, "crID"),
                instant(textSame(data, "crDate")),
                textSame(data, "upID"),
                instant(textSame(data, "upDate")),
                instant(textSame(data, "trDate")),
                disclosure(data),
                residence(document, namespaces));
    }

    private static EppResponses.ContactTransfer contactTransfer(Document document) {
        Element data = firstInNamespace(document, CONTACT_URI, "trnData");
        if (data == null) return null;
        Instant requestDate = instant(textSame(data, "reDate"));
        Instant actionDate = instant(textSame(data, "acDate"));
        if (requestDate == null || actionDate == null) {
            throw new IllegalArgumentException(
                    "Contact transfer response is missing contact:reDate or contact:acDate");
        }
        return new EppResponses.ContactTransfer(
                requireText(textSame(data, "id"), "contact:id"),
                requireText(textSame(data, "trStatus"), "contact:trStatus"),
                requireText(textSame(data, "reID"), "contact:reID"),
                requestDate,
                requireText(textSame(data, "acID"), "contact:acID"),
                actionDate);
    }

    private static EppResponses.DomainCreate domainCreate(Document document) {
        Element data = firstInNamespace(document, DOMAIN_URI, "creData");
        return data == null
                ? null
                : new EppResponses.DomainCreate(
                        textSame(data, "name"),
                        instant(textSame(data, "crDate")),
                        date(textSame(data, "exDate")));
    }

    private static EppResponses.DomainRenew domainRenew(Document document) {
        Element data = firstInNamespace(document, DOMAIN_URI, "renData");
        return data == null
                ? null
                : new EppResponses.DomainRenew(
                        textSame(data, "name"), date(textSame(data, "exDate")));
    }

    private static EppResponses.DomainTransfer domainTransfer(Document document) {
        Element data = firstInNamespace(document, DOMAIN_URI, "trnData");
        return data == null
                ? null
                : new EppResponses.DomainTransfer(
                        textSame(data, "name"),
                        textSame(data, "trStatus"),
                        textSame(data, "reID"),
                        instant(textSame(data, "reDate")),
                        textSame(data, "acID"),
                        instant(textSame(data, "acDate")),
                        date(textSame(data, "exDate")));
    }

    private static EppResponses.DomainInfo domainInfo(
            Document document, EppNamespaces namespaces, String kzLawCanonicalNamespace) {
        Element data = firstInNamespace(document, DOMAIN_URI, "infData");
        if (data == null) return null;
        List<EppResponses.DomainContactData> contacts = new ArrayList<>();
        for (Element contact : childrenSame(data, "contact")) {
            contacts.add(
                    new EppResponses.DomainContactData(
                            contact.getAttribute("type"), contact.getTextContent().trim()));
        }
        List<String> nameServers = new ArrayList<>();
        Element ns = childSame(data, "ns");
        if (ns != null) {
            nameServers.addAll(texts(ns, "hostObj"));
            nameServers.addAll(texts(ns, "hostName"));
        }
        return new EppResponses.DomainInfo(
                textSame(data, "name"),
                textSame(data, "roid"),
                statuses(data),
                textSame(data, "registrant"),
                contacts,
                nameServers,
                textsSame(data, "host"),
                textSame(data, "clID"),
                textSame(data, "crID"),
                instant(textSame(data, "crDate")),
                textSame(data, "upID"),
                instant(textSame(data, "upDate")),
                date(textSame(data, "exDate")),
                instant(textSame(data, "trDate")),
                authInfo(data),
                domainExtensions(document, namespaces, kzLawCanonicalNamespace));
    }

    private static EppResponses.HostCreate hostCreate(Document document) {
        Element data = firstInNamespace(document, HOST_URI, "creData");
        return data == null
                ? null
                : new EppResponses.HostCreate(
                        textSame(data, "name"), instant(textSame(data, "crDate")));
    }

    private static EppResponses.HostInfo hostInfo(Document document) {
        Element data = firstInNamespace(document, HOST_URI, "infData");
        if (data == null) return null;
        List<EppResponses.HostAddressData> addresses = new ArrayList<>();
        for (Element address : childrenSame(data, "addr")) {
            addresses.add(
                    new EppResponses.HostAddressData(
                            address.getAttribute("ip"), address.getTextContent().trim()));
        }
        return new EppResponses.HostInfo(
                textSame(data, "name"),
                textSame(data, "roid"),
                statuses(data),
                addresses,
                textSame(data, "clID"),
                textSame(data, "crID"),
                instant(textSame(data, "crDate")),
                textSame(data, "upID"),
                instant(textSame(data, "upDate")),
                instant(textSame(data, "trDate")));
    }

    private static EppResponses.AccountInfo accountInfo(
            Document document, EppNamespaces namespaces) {
        Element data = firstInNamespace(document, namespaces.uri(ACCOUNT_EXTENSION_URI), "infData");
        if (data == null) return null;
        List<EppResponses.LockedDomain> domains = new ArrayList<>();
        for (Element locked : childrenSame(childSame(data, "lockedDomains"), "lockedDomain")) {
            domains.add(
                    new EppResponses.LockedDomain(
                            textSame(locked, "domain"),
                            integer(textSame(locked, "period"), "locked domain period"),
                            decimal(textSame(locked, "amount"))));
        }
        return new EppResponses.AccountInfo(
                decimal(textSame(data, "balance")),
                decimal(textSame(data, "creditLimit")),
                decimal(textSame(data, "lockedAmount")),
                domains);
    }

    private static EppResponses.PollEvent pollEvent(Document document) {
        Element changed = firstInNamespace(document, DOMAIN_URI, "chgData");
        if (changed != null) {
            Element add = childSame(childSame(changed, "op"), "add");
            Element rem = childSame(childSame(changed, "op"), "rem");
            return new EppResponses.DomainChanged(
                    textSame(changed, "name"),
                    instant(textSame(changed, "opDate")),
                    add == null ? List.of() : statuses(add),
                    rem == null ? List.of() : statuses(rem));
        }
        Element deleted = firstInNamespace(document, DOMAIN_URI, "delData");
        if (deleted != null) {
            return new EppResponses.DomainDeleted(
                    textSame(deleted, "name"), instant(textSame(deleted, "opDate")));
        }
        Element pending = first(document, "panData");
        if (pending != null) {
            String type = objectType(pending.getNamespaceURI());
            Element transaction = child(pending, "paTRID");
            return new EppResponses.PendingAction(
                    type,
                    objectIdentifier(pending),
                    booleanValue(text(pending, "paResult")),
                    transaction == null ? "" : text(transaction, "clTRID"),
                    transaction == null ? "" : text(transaction, "svTRID"),
                    instant(text(pending, "paDate")));
        }
        Element transfer = first(document, "trnData");
        if (transfer != null) {
            String type = objectType(transfer.getNamespaceURI());
            return new EppResponses.TransferEvent(
                    type,
                    objectIdentifier(transfer),
                    text(transfer, "trStatus"),
                    text(transfer, "reID"),
                    instant(text(transfer, "reDate")),
                    text(transfer, "acID"),
                    instant(text(transfer, "acDate")));
        }
        Element resData = first(document, "resData");
        Element unknown = resData == null ? null : firstElementChild(resData);
        return unknown == null
                ? null
                : new EppResponses.UnknownPollEvent(
                        unknown.getNamespaceURI(), unknown.getLocalName(), outerXml(unknown));
    }

    private static EppResponses.RawResponse rawResponse(Document document) {
        Element responseData = first(document, "resData");
        Element extension = first(document, "extension");
        return new EppResponses.RawResponse(
                responseData == null ? "" : innerXml(responseData),
                extension == null ? "" : innerXml(extension));
    }

    private static String objectType(String namespace) {
        if (CONTACT_URI.equals(namespace)) return "contact";
        if (DOMAIN_URI.equals(namespace)) return "domain";
        if (HOST_URI.equals(namespace)) return "host";
        return namespace == null ? "unknown" : namespace;
    }

    private static String objectIdentifier(Element data) {
        String value = text(data, "name");
        return value.isEmpty() ? text(data, "id") : value;
    }

    private static EppResponses.DomainExtensions domainExtensions(
            Document document, EppNamespaces namespaces, String kzLawCanonicalNamespace) {
        Element location =
                firstInNamespace(
                        document, namespaces.uri(SERVER_LOCATION_EXTENSION_URI), "infData");
        EppResponses.ServerLocation serverLocation = null;
        if (location != null) {
            serverLocation =
                    new EppResponses.ServerLocation(
                            textSame(location, "street"),
                            textSame(location, "city"),
                            textSame(location, "sp"));
        }
        String kzLaw = namespaces.uri(kzLawCanonicalNamespace);
        return new EppResponses.DomainExtensions(
                serverLocation,
                firstTextInNamespace(document, kzLaw, "registration-purpose"),
                textsInNamespace(document, kzLaw, "signatureHash"),
                attributesInNamespace(
                        document, namespaces.uri(RGP_EXTENSION_URI), "rgpStatus", "s"),
                dnsSec(document, namespaces));
    }

    private static EppResponses.DnsSecInfo dnsSec(Document document, EppNamespaces namespaces) {
        Element data = firstInNamespace(document, namespaces.uri(DNSSEC_EXTENSION_URI), "infData");
        if (data == null) return null;
        List<EppResponses.DnsSecDsData> ds = new ArrayList<>();
        for (Element item : childrenSame(data, "dsData")) ds.add(dsData(item));
        List<EppResponses.DnsSecKeyData> keys = new ArrayList<>();
        for (Element item : childrenSame(data, "keyData")) keys.add(keyData(item));
        String max = textSame(data, "maxSigLife");
        return new EppResponses.DnsSecInfo(
                max.isEmpty() ? null : integer(max, "maxSigLife"), ds, keys);
    }

    private static EppResponses.DnsSecDsData dsData(Element element) {
        Element key = childSame(element, "keyData");
        return new EppResponses.DnsSecDsData(
                integer(textSame(element, "keyTag"), "DNSSEC key tag"),
                integer(textSame(element, "alg"), "DNSSEC algorithm"),
                integer(textSame(element, "digestType"), "DNSSEC digest type"),
                textSame(element, "digest"),
                key == null ? null : keyData(key));
    }

    private static EppResponses.DnsSecKeyData keyData(Element element) {
        return new EppResponses.DnsSecKeyData(
                integer(textSame(element, "flags"), "DNSSEC flags"),
                integer(textSame(element, "protocol"), "DNSSEC protocol"),
                integer(textSame(element, "alg"), "DNSSEC algorithm"),
                textSame(element, "pubKey"));
    }

    private static EppResponses.ResidenceDetails residence(
            Document document, EppNamespaces namespaces) {
        Element data =
                firstInNamespace(
                        document, namespaces.uri(CONTACT_EXTENSION_URI), "residenceDetails");
        if (data == null) return null;
        String country = data.getAttribute("country");
        String type = textSame(data, "externalIdType");
        String value = textSame(data, "externalIdValue");
        if (country.isBlank() || type.isEmpty() || value.isEmpty()) {
            throw new IllegalArgumentException(
                    "Contact residenceDetails extension requires the country "
                            + "attribute, externalIdType and externalIdValue");
        }
        return new EppResponses.ResidenceDetails(country, type, value);
    }

    /** Непустой обязательный элемент успешного ответа; иначе payload считается повреждённым. */
    private static String requireText(String value, String name) {
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException("Successful EPP response is missing " + name);
        }
        return value;
    }

    private static List<EppResponses.PostalData> postalInfo(Element parent) {
        List<EppResponses.PostalData> result = new ArrayList<>();
        for (Element postal : childrenSame(parent, "postalInfo")) {
            String type = postal.getAttribute("type");
            if (!"int".equals(type) && !"loc".equals(type)) {
                throw new IllegalArgumentException(
                        "Contact postalInfo response block has an invalid type: " + type);
            }
            requireText(textSame(postal, "name"), "contact postalInfo name");
            Element address = childSame(postal, "addr");
            result.add(
                    new EppResponses.PostalData(
                            postal.getAttribute("type"),
                            textSame(postal, "name"),
                            textSame(postal, "org"),
                            address == null ? List.of() : textsSame(address, "street"),
                            address == null ? "" : textSame(address, "city"),
                            address == null ? "" : textSame(address, "sp"),
                            address == null ? "" : textSame(address, "pc"),
                            address == null ? "" : textSame(address, "cc")));
        }
        return result;
    }

    private static EppResponses.PhoneData phone(Element parent, String localName) {
        Element value = childSame(parent, localName);
        return value == null
                ? null
                : new EppResponses.PhoneData(
                        value.getTextContent().trim(), optionalAttribute(value, "x"));
    }

    private static EppResponses.DisclosureData disclosure(Element parent) {
        Element disclose = childSame(parent, "disclose");
        if (disclose == null) return null;
        EnumSet<ContactDisclosureField> fields = EnumSet.noneOf(ContactDisclosureField.class);
        for (Node node = disclose.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (!(node instanceof Element child)) continue;
            if (!CONTACT_URI.equals(child.getNamespaceURI())) {
                throw new IllegalArgumentException(
                        "Contact disclosure field has an unexpected namespace: "
                                + child.getNamespaceURI());
            }
            String type = optionalAttribute(child, "type");
            fields.add(
                    switch (child.getLocalName()) {
                        case "name" ->
                                disclosurePostalField(
                                        type,
                                        ContactDisclosureField.NAME_INTERNATIONAL,
                                        ContactDisclosureField.NAME_LOCALIZED);
                        case "org" ->
                                disclosurePostalField(
                                        type,
                                        ContactDisclosureField.ORGANIZATION_INTERNATIONAL,
                                        ContactDisclosureField.ORGANIZATION_LOCALIZED);
                        case "addr" ->
                                disclosurePostalField(
                                        type,
                                        ContactDisclosureField.ADDRESS_INTERNATIONAL,
                                        ContactDisclosureField.ADDRESS_LOCALIZED);
                        case "voice" -> ContactDisclosureField.VOICE;
                        case "fax" -> ContactDisclosureField.FAX;
                        case "email" -> ContactDisclosureField.EMAIL;
                        default ->
                                throw new IllegalArgumentException(
                                        "Unknown contact disclosure field: "
                                                + child.getLocalName());
                    });
        }
        if (fields.isEmpty()) {
            throw new IllegalArgumentException("Contact disclosure response contains no fields");
        }
        return new EppResponses.DisclosureData(booleanValue(disclose.getAttribute("flag")), fields);
    }

    private static ContactDisclosureField disclosurePostalField(
            String type, ContactDisclosureField international, ContactDisclosureField localized) {
        return switch (type) {
            case "int" -> international;
            case "loc" -> localized;
            default ->
                    throw new IllegalArgumentException(
                            "Invalid contact disclosure postal type: " + type);
        };
    }

    private static String optionalAttribute(Element element, String name) {
        String value = element.getAttribute(name);
        return value.isBlank() ? null : value.trim();
    }

    private static List<EppResponses.ObjectStatus> statuses(Element parent) {
        List<EppResponses.ObjectStatus> result = new ArrayList<>();
        for (Element status : childrenSame(parent, "status")) {
            result.add(
                    new EppResponses.ObjectStatus(
                            status.getAttribute("s"),
                            status.getTextContent().trim(),
                            language(status)));
        }
        return result;
    }

    private static String language(Element element) {
        String language = optionalAttribute(element, "lang");
        return language == null ? "en" : language;
    }

    private static String authInfo(Element parent) {
        Element auth = childSame(parent, "authInfo");
        return auth == null ? "" : textSame(auth, "pw");
    }

    private static EppResponses.AuthInfoData contactAuthInfo(Element parent) {
        Element auth = childSame(parent, "authInfo");
        Element password = childSame(auth, "pw");
        return password == null
                ? null
                : new EppResponses.AuthInfoData(
                        password.getTextContent().trim(), optionalAttribute(password, "roid"));
    }

    private static EppPollQueue parseQueue(Element queue) {
        if (queue == null) return null;
        return new EppPollQueue(
                longValue(queue.getAttribute("count"), "poll queue count"),
                queue.getAttribute("id"),
                instant(text(queue, "qDate")),
                text(queue, "msg"));
    }

    public static String redactSecrets(String xml) {
        try {
            Document document = parse(xml);
            for (String localName : SECRET_ELEMENTS) {
                NodeList nodes = document.getElementsByTagNameNS("*", localName);
                for (int i = 0; i < nodes.getLength(); i++) nodes.item(i).setTextContent("***");
            }
            return outerXml(document);
        } catch (IllegalArgumentException exception) {
            return xml.replaceAll(
                    "(?is)(<(?:[\\w.-]+:)?(?:pw|password|signatureValue|publicKey|digest|externalIdValue)\\b[^>]*>).*?(</(?:[\\w.-]+:)?(?:pw|password|signatureValue|publicKey|digest|externalIdValue)>)",
                    "$1***$2");
        }
    }
}
