package kz.kaznic.eppclient.web.session;

import java.util.ArrayList;
import java.util.List;
import kz.kaznic.eppclient.command.EppCommand;
import kz.kaznic.eppclient.command.EppCommandFactory;
import kz.kaznic.eppclient.xml.ContactWire;
import kz.kaznic.eppclient.xml.DomainWire;
import kz.kaznic.eppclient.xml.EppWire;
import kz.kaznic.eppclient.xml.HostWire;
import kz.kaznic.eppclient.xml.SecureXml;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Derives a typed response decoder from a manually submitted read-only EPP object command. */
final class ReadOnlyObjectXml {
    private ReadOnlyObjectXml() {}

    static EppCommand<?> responseType(EppCommandFactory factory, String xml) {
        Element root = SecureXml.parse(xml).getDocumentElement();
        if (!is(root, EppWire.EPP, "epp")) throw rejected();
        Element command = onlyElement(root);
        if (command == null || !is(command, EppWire.EPP, "command")) throw rejected();

        Element operation = null;
        for (Node child = command.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (!(child instanceof Element element)) continue;
            if (is(element, EppWire.EPP, "clTRID")) continue;
            if (operation != null || is(element, EppWire.EPP, "extension")) throw rejected();
            operation = element;
        }
        if (operation == null || !EppWire.EPP.equals(operation.getNamespaceURI())) throw rejected();
        String action = operation.getLocalName();
        if (!"check".equals(action) && !"info".equals(action)) throw rejected();
        Element object = onlyElement(operation);
        if (object == null || !action.equals(object.getLocalName())) throw rejected();

        String namespace = object.getNamespaceURI();
        String identifierElement = ContactWire.CONTACT.equals(namespace) ? "id" : "name";
        if (!DomainWire.DOMAIN.equals(namespace)
                && !ContactWire.CONTACT.equals(namespace)
                && !HostWire.HOST.equals(namespace)) throw rejected();
        List<String> identifiers = identifiers(object, namespace, identifierElement, action);
        if ("check".equals(action)) {
            return switch (namespace) {
                case DomainWire.DOMAIN -> {
                    var builder = factory.domainCheck();
                    identifiers.forEach(builder::name);
                    yield builder.build();
                }
                case ContactWire.CONTACT -> {
                    var builder = factory.contactCheck();
                    identifiers.forEach(builder::id);
                    yield builder.build();
                }
                case HostWire.HOST -> {
                    var builder = factory.hostCheck();
                    identifiers.forEach(builder::name);
                    yield builder.build();
                }
                default -> throw rejected();
            };
        }
        if (identifiers.size() != 1) throw rejected();
        String identifier = identifiers.getFirst();
        return switch (namespace) {
            case DomainWire.DOMAIN ->
                    factory.domainInfo()
                            .name(identifier)
                            .hosts(
                                    switch (object.hasAttribute("hosts")
                                            ? object.getAttribute("hosts")
                                            : "all") {
                                        case "all" ->
                                                kz.kaznic.eppclient.command.DomainInfo.Hosts.ALL;
                                        case "del" ->
                                                kz.kaznic.eppclient.command.DomainInfo.Hosts.DEL;
                                        case "sub" ->
                                                kz.kaznic.eppclient.command.DomainInfo.Hosts.SUB;
                                        case "none" ->
                                                kz.kaznic.eppclient.command.DomainInfo.Hosts.NONE;
                                        default -> throw rejected();
                                    })
                            .build();
            case ContactWire.CONTACT -> factory.contactInfo().id(identifier).build();
            case HostWire.HOST -> factory.hostInfo().name(identifier).build();
            default -> throw rejected();
        };
    }

    private static List<String> identifiers(
            Element object, String namespace, String name, String action) {
        List<String> result = new ArrayList<>();
        for (Node child = object.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (!(child instanceof Element element)) continue;
            if (is(element, namespace, name)) {
                result.add(element.getTextContent());
            } else if (!"info".equals(action) || !is(element, namespace, "authInfo")) {
                throw rejected();
            }
        }
        if (result.isEmpty()) throw rejected();
        return result;
    }

    private static Element onlyElement(Element parent) {
        Element result = null;
        for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element) {
                if (result != null) return null;
                result = element;
            }
        }
        return result;
    }

    private static boolean is(Element value, String namespace, String localName) {
        return namespace.equals(value.getNamespaceURI()) && localName.equals(value.getLocalName());
    }

    private static IllegalArgumentException rejected() {
        return new IllegalArgumentException(
                "Для типизированного ответа ожидается domain/contact/host check или info без extension");
    }
}
