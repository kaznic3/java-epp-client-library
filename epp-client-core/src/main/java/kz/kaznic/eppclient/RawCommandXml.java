package kz.kaznic.eppclient;

import kz.kaznic.eppclient.command.EppCommand;
import kz.kaznic.eppclient.xml.EppObjectUris;
import kz.kaznic.eppclient.xml.EppWire;
import kz.kaznic.eppclient.xml.SecureXml;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Structural guards for raw XML and its optional typed response decoder. */
final class RawCommandXml {
    private RawCommandXml() {}

    static Element validate(String request) {
        if (request == null || request.isBlank())
            throw new IllegalArgumentException("EPP XML is required");
        if (request.getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                > EppClient.MAX_REQUEST_XML_BYTES)
            throw new IllegalArgumentException("EPP XML exceeds the frame limit");
        Element root = SecureXml.parse(request).getDocumentElement();
        if (!EppWire.EPP.equals(root.getNamespaceURI()) || !"epp".equals(root.getLocalName()))
            throw new IllegalArgumentException("Expected an EPP envelope");
        Element command = null;
        for (Node child = root.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element) {
                if (command != null
                        || !EppWire.EPP.equals(element.getNamespaceURI())
                        || !"command".equals(element.getLocalName()))
                    throw new IllegalArgumentException("Expected exactly one EPP command");
                command = element;
            } else if (child.getNodeType() == Node.TEXT_NODE && !child.getTextContent().isBlank()) {
                throw new IllegalArgumentException("Unexpected text in EPP envelope");
            }
        }
        if (command == null) throw new IllegalArgumentException("EPP command is missing");
        Element operation = null;
        for (Node child = command.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element) {
                if (EppWire.EPP.equals(element.getNamespaceURI())
                        && ("extension".equals(element.getLocalName())
                                || "clTRID".equals(element.getLocalName()))) continue;
                if (EppWire.EPP.equals(element.getNamespaceURI())
                        && "login".equals(element.getLocalName()))
                    throw new IllegalArgumentException(
                            "Login is managed by the application connection flow");
                if (operation != null)
                    throw new IllegalArgumentException(
                            "Expected exactly one EPP command operation");
                operation = element;
            } else if (child.getNodeType() == Node.TEXT_NODE && !child.getTextContent().isBlank()) {
                throw new IllegalArgumentException("Unexpected text in EPP command");
            }
        }
        if (operation == null)
            throw new IllegalArgumentException("Expected exactly one EPP command operation");
        return operation;
    }

    static void requireResponseType(Element operation, EppCommand<?> responseType) {
        String[] parts = responseType.operation().split(":", 2);
        if (parts.length != 2
                || !EppWire.EPP.equals(operation.getNamespaceURI())
                || !parts[1].equals(operation.getLocalName()))
            throw new IllegalArgumentException("XML operation does not match response type");
        String objectUri = EppObjectUris.forOperation(responseType.operation());
        if (objectUri != null) {
            Element object = null;
            for (Node child = operation.getFirstChild();
                    child != null;
                    child = child.getNextSibling()) {
                if (child instanceof Element element) {
                    if (object != null) throw new IllegalArgumentException("Multiple EPP objects");
                    object = element;
                }
            }
            if (object == null
                    || !objectUri.equals(object.getNamespaceURI())
                    || !parts[1].equals(object.getLocalName()))
                throw new IllegalArgumentException("XML object does not match response type");
        }
    }
}
