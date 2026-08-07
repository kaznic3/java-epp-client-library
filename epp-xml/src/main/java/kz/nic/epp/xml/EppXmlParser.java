package kz.nic.epp.xml;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilder;
import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class EppXmlParser {
    public static final String EPP_NAMESPACE = "urn:ietf:params:xml:ns:epp-1.0";

    public EppMessage parse(String xml) throws EppXmlException {
        if (xml == null || xml.isBlank()) {
            throw new EppXmlException("XML input is empty");
        }
        return parse(new InputSource(new StringReader(xml)), xml);
    }

    public EppMessage parse(byte[] xml) throws EppXmlException {
        if (xml == null || xml.length == 0) {
            throw new EppXmlException("XML input is empty");
        }
        return parse(new InputSource(new ByteArrayInputStream(xml)),
                new String(xml, StandardCharsets.UTF_8));
    }

    private EppMessage parse(InputSource source, String rawXml) throws EppXmlException {
        try {
            DocumentBuilder builder = XmlSecurity.newDocumentBuilder();
            builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler());
            return parseDocument(rawXml, builder.parse(source));
        } catch (Exception e) {
            if (e instanceof EppXmlException xmlException) {
                throw xmlException;
            }
            throw new EppXmlException("Unable to parse EPP XML", e);
        }
    }

    private EppMessage parseDocument(String rawXml, Document document) throws EppXmlException {
        Element root = document.getDocumentElement();
        if (root == null || !EPP_NAMESPACE.equals(root.getNamespaceURI())
                || !"epp".equals(root.getLocalName())) {
            throw new EppXmlException("EPP document must have an <epp> root element");
        }

        Element greetingElement = child(root, "greeting");
        Element responseElement = child(root, "response");
        if (greetingElement != null && responseElement != null) {
            throw new EppXmlException("EPP document cannot contain both greeting and response");
        }
        if (greetingElement != null) {
            return new EppMessage(rawXml, document, EppMessageKind.GREETING,
                    parseGreeting(greetingElement), null);
        }

        if (responseElement != null) {
            return new EppMessage(rawXml, document, EppMessageKind.RESPONSE,
                    null, parseResponse(responseElement));
        }

        return new EppMessage(rawXml, document, EppMessageKind.UNKNOWN, null, null);
    }

    private EppGreeting parseGreeting(Element greeting) {
        Element menu = child(greeting, "svcMenu");
        List<String> versions = menu == null ? List.of() : childrenText(menu, "version");
        List<String> languages = menu == null ? List.of() : childrenText(menu, "lang");
        List<String> objectUris = menu == null ? List.of() : childrenText(menu, "objURI");
        Element serviceExtension = menu == null ? null : child(menu, "svcExtension");
        List<String> extensionUris = serviceExtension == null
                ? List.of() : childrenText(serviceExtension, "extURI");
        return new EppGreeting(text(greeting, "svID"), text(greeting, "svDate"),
                versions, languages, objectUris, extensionUris);
    }

    private EppResponse parseResponse(Element response) throws EppXmlException {
        Element resultElement = child(response, "result");
        if (resultElement == null) {
            throw new EppXmlException("EPP response must contain a result element");
        }
        int code = parseResultCode(resultElement.getAttribute("code"));
        String message = directText(resultElement, "msg");

        MessageQueue queue = null;
        Element queueElement = child(response, "msgQ");
        if (queueElement != null) {
            queue = new MessageQueue(parseQueueCount(queueElement.getAttribute("count")),
                    blankToNull(queueElement.getAttribute("id")),
                    directText(queueElement, "qDate"), directText(queueElement, "msg"));
        }

        List<Element> responseData = elements(child(response, "resData"));
        List<Element> extensions = elements(child(response, "extension"));
        Element transaction = child(response, "trID");
        TransactionId transactionId = transaction == null ? null
                : new TransactionId(text(transaction, "clTRID"), text(transaction, "svTRID"));
        return new EppResponse(new EppResult(code, message), queue, responseData, extensions, transactionId);
    }


    private static List<Element> elements(Element parent) {
        if (parent == null) {
            return List.of();
        }
        List<Element> result = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element) {
                result.add(element);
            }
        }
        return result;
    }

    private static List<String> childrenText(Element parent, String localName) {
        List<String> result = new ArrayList<>();
        for (Element element : elements(parent)) {
            if (EPP_NAMESPACE.equals(element.getNamespaceURI())
                    && localName.equals(element.getLocalName())) {
                result.add(element.getTextContent().trim());
            }
        }
        return List.copyOf(result);
    }

    private static String text(Element parent, String localName) {
        String value = directText(parent, localName);
        return value.isBlank() ? null : value;
    }

    private static String directText(Element parent, String localName) {
        Element element = child(parent, localName);
        return element == null ? "" : element.getTextContent().trim();
    }

    private static Element child(Element parent, String localName) {
        if (parent == null) {
            return null;
        }
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element
                    && EPP_NAMESPACE.equals(element.getNamespaceURI())
                    && localName.equals(element.getLocalName())) {
                return element;
            }
        }
        return null;
    }

    private static int parseResultCode(String value) throws EppXmlException {
        if (value == null || !value.matches("[1-5][0-9]{3}")) {
            throw new EppXmlException("EPP result code must be a four-digit value from 1000 to 5999");
        }
        return Integer.parseInt(value);
    }

    private static int parseQueueCount(String value) throws EppXmlException {
        if (value == null || !value.matches("[0-9]+")) {
            throw new EppXmlException("EPP msgQ count must be a non-negative integer");
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new EppXmlException("EPP msgQ count is too large", e);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
