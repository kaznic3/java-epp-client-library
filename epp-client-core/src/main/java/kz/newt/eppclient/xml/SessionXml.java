package kz.newt.eppclient.xml;

import java.util.List;
import java.util.UUID;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/** Safe DOM builder for the three fixed session messages. */
public final class SessionXml {
    private SessionXml() {}

    public static String hello() {
        Document document = envelope();
        document.getDocumentElement()
                .appendChild(document.createElementNS(ContactWire.EPP, "hello"));
        return SecureXml.serialize(document);
    }

    public static String login(
            String clientId, String password, List<String> objectUris, List<String> extensionUris) {
        return login(clientId, password, objectUris, extensionUris, "en");
    }

    public static String login(
            String clientId,
            String password,
            List<String> objectUris,
            List<String> extensionUris,
            String language) {
        Document document = envelope();
        Element command = child(document, document.getDocumentElement(), "command");
        Element login = child(document, command, "login");
        text(document, login, "clID", clientId);
        text(document, login, "pw", password);
        Element options = child(document, login, "options");
        text(document, options, "version", "1.0");
        text(document, options, "lang", language);
        Element services = child(document, login, "svcs");
        for (String uri : objectUris) text(document, services, "objURI", uri);
        if (!extensionUris.isEmpty()) {
            Element extensions = child(document, services, "svcExtension");
            for (String uri : extensionUris) text(document, extensions, "extURI", uri);
        }
        text(document, command, "clTRID", "login-" + UUID.randomUUID());
        return SecureXml.serialize(document);
    }

    public static String logout() {
        Document document = envelope();
        Element command = child(document, document.getDocumentElement(), "command");
        child(document, command, "logout");
        text(document, command, "clTRID", "logout-" + UUID.randomUUID());
        return SecureXml.serialize(document);
    }

    private static Document envelope() {
        Document document = SecureXml.newDocument();
        document.appendChild(document.createElementNS(ContactWire.EPP, "epp"));
        return document;
    }

    private static Element child(Document document, Element parent, String name) {
        Element element = document.createElementNS(ContactWire.EPP, name);
        parent.appendChild(element);
        return element;
    }

    private static void text(Document document, Element parent, String name, String value) {
        Element element = child(document, parent, name);
        element.setTextContent(value);
    }
}
