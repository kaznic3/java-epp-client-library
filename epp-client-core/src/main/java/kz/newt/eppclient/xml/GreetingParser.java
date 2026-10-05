package kz.newt.eppclient.xml;

import java.util.LinkedHashSet;
import java.util.Set;
import kz.newt.eppclient.EppClientException;
import kz.newt.eppclient.profile.EppGreeting;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

public final class GreetingParser {
    private GreetingParser() {}

    public static EppGreeting parse(String xml) throws EppClientException {
        try {
            Document document = SecureXml.parse(xml);
            Element root = document.getDocumentElement();
            if (!ContactWire.EPP.equals(root.getNamespaceURI())
                    || !"epp".equals(root.getLocalName())) {
                throw new EppClientException("Server did not send an EPP envelope");
            }
            Element greeting = child(root, "greeting");
            Element menu = child(greeting, "svcMenu");
            if (greeting == null || menu == null) {
                throw new EppClientException("Server did not send an EPP greeting");
            }
            Set<String> versions = values(menu, "version");
            Set<String> languages = values(menu, "lang");
            if (versions.isEmpty() || languages.isEmpty()) {
                throw new EppClientException("Greeting has no EPP versions or languages");
            }
            Element serverId = child(greeting, "svID");
            return new EppGreeting(
                    serverId == null ? "" : serverId.getTextContent().trim(),
                    versions,
                    languages,
                    values(menu, "objURI"),
                    values(child(menu, "svcExtension"), "extURI"));
        } catch (EppClientException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new EppClientException("Cannot parse EPP greeting", exception);
        }
    }

    private static Element child(Element parent, String localName) {
        if (parent == null) return null;
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && matches(element, localName)) return element;
        }
        return null;
    }

    private static Set<String> values(Element parent, String localName) {
        Set<String> values = new LinkedHashSet<>();
        if (parent == null) return Set.of();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && matches(element, localName)) {
                String value = element.getTextContent().trim();
                if (!value.isEmpty()) values.add(value);
            }
        }
        return Set.copyOf(values);
    }

    private static boolean matches(Element element, String localName) {
        return ContactWire.EPP.equals(element.getNamespaceURI())
                && localName.equals(element.getLocalName());
    }
}
