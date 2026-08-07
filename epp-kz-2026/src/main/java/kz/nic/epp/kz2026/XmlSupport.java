package kz.nic.epp.kz2026;

import kz.nic.epp.xml.XmlSecurity;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import javax.xml.transform.OutputKeys;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.StringWriter;
import java.util.Objects;

public final class XmlSupport {
    private XmlSupport() {
    }

    public static Document document() {
        try {
            return XmlSecurity.newDocumentBuilder().newDocument();
        } catch (Exception e) {
            throw new IllegalStateException("Unable to create XML document", e);
        }
    }

    public static Element element(Document document, String namespace, String qualifiedName) {
        return document.createElementNS(namespace, qualifiedName);
    }

    public static Element child(Element parent, String localName) {
        return child(parent, null, localName);
    }

    public static Element child(Element parent, String namespace, String localName) {
        Objects.requireNonNull(parent, "parent");
        Objects.requireNonNull(localName, "localName");
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element
                    && (namespace == null || namespace.equals(element.getNamespaceURI()))
                    && localName.equals(element.getLocalName())) {
                return element;
            }
        }
        return null;
    }

    public static String text(Element parent, String localName) {
        Element child = child(parent, localName);
        return child == null ? null : child.getTextContent();
    }

    public static String text(Element parent, String namespace, String localName) {
        Element child = child(parent, namespace, localName);
        return child == null ? null : child.getTextContent();
    }

    public static String serialize(Element element) {
        try {
            var transformer = XmlSecurity.newTransformerFactory().newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            StringWriter output = new StringWriter();
            transformer.transform(new DOMSource(element), new StreamResult(output));
            return output.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Unable to serialize XML", e);
        }
    }
}
