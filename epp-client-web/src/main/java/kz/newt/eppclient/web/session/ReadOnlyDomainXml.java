package kz.newt.eppclient.web.session;

import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.command.EppCommandFactory;
import kz.newt.eppclient.xml.DomainWire;
import kz.newt.eppclient.xml.EppWire;
import kz.newt.eppclient.xml.SecureXml;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Selects a typed response decoder for read-only domain XML requests. */
final class ReadOnlyDomainXml {
    private ReadOnlyDomainXml() {}

    static EppCommand<?> responseType(EppCommandFactory factory, String xml) {
        if (xml == null || xml.isBlank()) throw new IllegalArgumentException("Введите XML-запрос");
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
        if (operation == null
                || !EppWire.EPP.equals(operation.getNamespaceURI())
                || !("check".equals(operation.getLocalName())
                        || "info".equals(operation.getLocalName()))) throw rejected();
        Element object = onlyElement(operation);
        if (object == null || !is(object, DomainWire.DOMAIN, operation.getLocalName()))
            throw rejected();
        if ("check".equals(operation.getLocalName())) {
            var builder = factory.domainCheck();
            int count = 0;
            for (Node child = object.getFirstChild();
                    child != null;
                    child = child.getNextSibling()) {
                if (child instanceof Element element && is(element, DomainWire.DOMAIN, "name")) {
                    builder.name(element.getTextContent());
                    count++;
                }
            }
            if (count == 0) throw rejected();
            return builder.build();
        }
        for (Node child = object.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element && is(element, DomainWire.DOMAIN, "name"))
                return factory.domainInfo().name(element.getTextContent()).build();
        }
        throw rejected();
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
                "Для типизированного ответа ожидается domain:check или domain:info без extension");
    }
}
