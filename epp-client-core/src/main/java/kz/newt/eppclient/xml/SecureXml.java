package kz.newt.eppclient.xml;

import java.io.StringReader;
import java.io.StringWriter;
import java.util.Map;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

/** Hardened DOM utilities used for namespace negotiation and redaction. */
public final class SecureXml {
    private SecureXml() {}

    public static Document parse(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature(
                    "http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(
                    new DefaultHandler() {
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
            throw new IllegalArgumentException("Unsafe or invalid XML", exception);
        }
    }

    public static Document newDocument() {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            return factory.newDocumentBuilder().newDocument();
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot create XML document", exception);
        }
    }

    public static String serialize(Document document) {
        return serialize(document, true);
    }

    public static String serializeCompact(Document document) {
        return serialize(document, false);
    }

    private static String serialize(Document document, boolean formatted) {
        try {
            TransformerFactory factory = TransformerFactory.newInstance();
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            var transformer = factory.newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            transformer.setOutputProperty(OutputKeys.INDENT, formatted ? "yes" : "no");
            StringWriter output = new StringWriter();
            transformer.transform(new DOMSource(document), new StreamResult(output));
            return output.toString();
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot serialize XML", exception);
        }
    }

    public static String rewriteNamespaces(String xml, Map<String, String> replacements) {
        if (replacements.isEmpty()) return xml;
        Document document = parse(xml);
        rewriteNamespaces(document, replacements);
        return serialize(document, false);
    }

    static void rewriteNamespaces(Document document, Map<String, String> replacements) {
        if (!replacements.isEmpty()) rewrite(document, document.getDocumentElement(), replacements);
    }

    private static void rewrite(Document document, Node node, Map<String, String> replacements) {
        String namespace = node.getNamespaceURI();
        if (namespace != null && replacements.containsKey(namespace)) {
            node = document.renameNode(node, replacements.get(namespace), node.getNodeName());
        }
        NamedNodeMap attributes = node.getAttributes();
        if (attributes != null) {
            for (int i = 0; i < attributes.getLength(); i++) {
                Node attribute = attributes.item(i);
                String attributeNamespace = attribute.getNamespaceURI();
                if (attributeNamespace != null && replacements.containsKey(attributeNamespace)) {
                    document.renameNode(
                            attribute,
                            replacements.get(attributeNamespace),
                            attribute.getNodeName());
                }
            }
        }
        for (Node child = node.getFirstChild(); child != null; ) {
            Node next = child.getNextSibling();
            rewrite(document, child, replacements);
            child = next;
        }
    }
}
