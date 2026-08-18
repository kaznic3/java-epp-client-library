package kz.newt.eppclient.protocol;

import static kz.newt.eppclient.EppXml.EPP_URI;

import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

/** Secure DOM creation, namespace-aware navigation and scalar conversion for EPP XML. */
public final class EppDomSupport {
    private EppDomSupport() {}

    public static Document parse(String xml) {
        try {
            var builder = newDocumentBuilderFactory().newDocumentBuilder();
            builder.setErrorHandler(
                    new DefaultHandler() {
                        @Override
                        public void warning(SAXParseException exception) throws SAXParseException {
                            throw exception;
                        }

                        @Override
                        public void error(SAXParseException exception) throws SAXParseException {
                            throw exception;
                        }

                        @Override
                        public void fatalError(SAXParseException exception)
                                throws SAXParseException {
                            throw exception;
                        }
                    });
            return builder.parse(new InputSource(new StringReader(xml)));
        } catch (Exception exception) {
            throw new IllegalArgumentException("Cannot read EPP XML", exception);
        }
    }

    private static DocumentBuilderFactory newDocumentBuilderFactory() throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        return factory;
    }

    public static Element requiredFirst(Document document, String localName, String message) {
        Element result = first(document, localName);
        if (result == null) throw new IllegalArgumentException(message);
        return result;
    }

    public static Element requireEppRoot(Document document) {
        Element root = document.getDocumentElement();
        if (root == null
                || !"epp".equals(root.getLocalName())
                || !EPP_URI.equals(root.getNamespaceURI())) {
            throw new IllegalArgumentException(
                    "The XML document does not have an EPP 1.0 root element");
        }
        return root;
    }

    public static Element first(Document document, String localName) {
        NodeList nodes = document.getElementsByTagNameNS("*", localName);
        return nodes.getLength() == 0 ? null : (Element) nodes.item(0);
    }

    public static Element firstInNamespace(Document document, String namespace, String localName) {
        NodeList nodes = document.getElementsByTagNameNS(namespace, localName);
        return nodes.getLength() == 0 ? null : (Element) nodes.item(0);
    }

    public static Element firstWithNamespaceFragment(
            Document document, String localName, String fragment) {
        NodeList nodes = document.getElementsByTagNameNS("*", localName);
        for (int index = 0; index < nodes.getLength(); index++) {
            Element element = (Element) nodes.item(index);
            if (element.getNamespaceURI() != null && element.getNamespaceURI().contains(fragment))
                return element;
        }
        return null;
    }

    public static Element child(Element parent, String localName) {
        if (parent == null) return null;
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && localName.equals(element.getLocalName()))
                return element;
        }
        return null;
    }

    public static Element childSame(Element parent, String localName) {
        return parent == null ? null : child(parent, parent.getNamespaceURI(), localName);
    }

    public static Element child(Element parent, String namespace, String localName) {
        if (parent == null) return null;
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element
                    && localName.equals(element.getLocalName())
                    && namespace.equals(element.getNamespaceURI())) return element;
        }
        return null;
    }

    public static List<Element> children(Element parent, String localName) {
        if (parent == null) return List.of();
        List<Element> result = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && localName.equals(element.getLocalName()))
                result.add(element);
        }
        return result;
    }

    public static List<Element> childrenSame(Element parent, String localName) {
        return parent == null ? List.of() : children(parent, parent.getNamespaceURI(), localName);
    }

    public static List<Element> children(Element parent, String namespace, String localName) {
        if (parent == null) return List.of();
        List<Element> result = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element
                    && localName.equals(element.getLocalName())
                    && namespace.equals(element.getNamespaceURI())) result.add(element);
        }
        return result;
    }

    public static Element firstElementChild(Element parent) {
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element) return element;
        }
        return null;
    }

    public static String text(Element parent, String localName) {
        Element element = child(parent, localName);
        return element == null ? "" : element.getTextContent().trim();
    }

    public static String textSame(Element parent, String localName) {
        Element element = childSame(parent, localName);
        return element == null ? "" : element.getTextContent().trim();
    }

    public static String firstText(Document document, String localName) {
        Element element = first(document, localName);
        return element == null ? "" : element.getTextContent().trim();
    }

    public static String firstTextInNamespace(
            Document document, String namespace, String localName) {
        Element element = firstInNamespace(document, namespace, localName);
        return element == null ? "" : element.getTextContent().trim();
    }

    public static List<String> texts(Element parent, String localName) {
        List<String> result = new ArrayList<>();
        if (parent == null) return result;
        NodeList nodes = parent.getElementsByTagNameNS("*", localName);
        for (int i = 0; i < nodes.getLength(); i++)
            result.add(nodes.item(i).getTextContent().trim());
        return result;
    }

    public static List<String> textsSame(Element parent, String localName) {
        List<String> result = new ArrayList<>();
        if (parent == null) return result;
        NodeList nodes = parent.getElementsByTagNameNS(parent.getNamespaceURI(), localName);
        for (int i = 0; i < nodes.getLength(); i++)
            result.add(nodes.item(i).getTextContent().trim());
        return result;
    }

    public static List<String> texts(Document document, String localName) {
        List<String> result = new ArrayList<>();
        NodeList nodes = document.getElementsByTagNameNS("*", localName);
        for (int i = 0; i < nodes.getLength(); i++)
            result.add(nodes.item(i).getTextContent().trim());
        return result;
    }

    public static List<String> textsInNamespace(
            Document document, String namespace, String localName) {
        List<String> result = new ArrayList<>();
        NodeList nodes = document.getElementsByTagNameNS(namespace, localName);
        for (int i = 0; i < nodes.getLength(); i++)
            result.add(nodes.item(i).getTextContent().trim());
        return result;
    }

    public static List<String> attributes(Document document, String localName, String attribute) {
        List<String> result = new ArrayList<>();
        NodeList nodes = document.getElementsByTagNameNS("*", localName);
        for (int i = 0; i < nodes.getLength(); i++)
            result.add(((Element) nodes.item(i)).getAttribute(attribute));
        return result;
    }

    public static List<String> attributesInNamespace(
            Document document, String namespace, String localName, String attribute) {
        List<String> result = new ArrayList<>();
        NodeList nodes = document.getElementsByTagNameNS(namespace, localName);
        for (int i = 0; i < nodes.getLength(); i++)
            result.add(((Element) nodes.item(i)).getAttribute(attribute));
        return result;
    }

    public static String attribute(Element element, String name) {
        return element == null ? "" : element.getAttribute(name);
    }

    public static int integer(String value, String name) {
        try {
            return Integer.parseInt(value);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Invalid " + name + ": " + value, exception);
        }
    }

    public static long longValue(String value, String name) {
        try {
            return Long.parseLong(value);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Invalid " + name + ": " + value, exception);
        }
    }

    public static BigDecimal decimal(String value) {
        return value == null || value.isBlank() ? null : new BigDecimal(value);
    }

    public static boolean booleanValue(String value) {
        return "1".equals(value) || "true".equalsIgnoreCase(value);
    }

    public static Instant instant(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Instant.parse(value);
        } catch (RuntimeException ignored) {
            return OffsetDateTime.parse(value).toInstant();
        }
    }

    public static LocalDate date(String value) {
        return value == null || value.isBlank() ? null : LocalDate.parse(value.substring(0, 10));
    }

    public static String innerXml(Element element) {
        StringBuilder result = new StringBuilder();
        for (Node node = element.getFirstChild(); node != null; node = node.getNextSibling())
            result.append(outerXml(node));
        return result.toString();
    }

    public static String outerXml(Node node) {
        try {
            TransformerFactory factory = TransformerFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            var transformer = factory.newTransformer();
            transformer.setOutputProperty(
                    OutputKeys.OMIT_XML_DECLARATION, node instanceof Document ? "no" : "yes");
            StringWriter output = new StringWriter();
            transformer.transform(new DOMSource(node), new StreamResult(output));
            return output.toString();
        } catch (Exception exception) {
            throw new IllegalArgumentException("Cannot serialize EPP XML", exception);
        }
    }
}
