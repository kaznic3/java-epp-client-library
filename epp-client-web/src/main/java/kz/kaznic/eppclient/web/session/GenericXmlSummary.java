package kz.kaznic.eppclient.web.session;

import kz.kaznic.eppclient.xml.SecureXml;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/** Short fallback for successful EPP responses without a command-specific decoder. */
final class GenericXmlSummary {
    private static final int MAX_LINES = 60;
    private static final int MAX_VALUE_LENGTH = 400;
    private static final int MAX_DEPTH = 12;

    private GenericXmlSummary() {}

    /**
     * Flattens resData and extension into path lines. msgQ is left out: the decoded reply already
     * carries it and {@link ReplySummary} prints it for every response.
     */
    static String from(String responseXml) {
        if (responseXml == null || responseXml.isBlank()) return "";
        Element root = SecureXml.parse(responseXml).getDocumentElement();
        Element response = directChild(root, "response");
        if (response == null) return "";
        StringBuilder summary = new StringBuilder();
        int[] lines = {0};
        for (Node child = response.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (!(child instanceof Element element)) continue;
            String local = element.getLocalName();
            if ("resData".equals(local) || "extension".equals(local))
                append(element, element.getNodeName(), summary, lines, 0);
        }
        if (lines[0] == MAX_LINES) summary.append("… остальные поля есть в полном XML\n");
        return summary.toString().trim();
    }

    private static void append(
            Element element, String path, StringBuilder result, int[] lines, int depth) {
        if (lines[0] >= MAX_LINES || depth > MAX_DEPTH) return;
        String attributes = attributes(element);
        boolean hasElementChildren = false;
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element) {
                hasElementChildren = true;
                break;
            }
        }
        if (!attributes.isBlank() || !hasElementChildren) {
            String value = hasElementChildren ? "" : element.getTextContent().trim();
            if (value.length() > MAX_VALUE_LENGTH)
                value = value.substring(0, MAX_VALUE_LENGTH) + "…";
            if (!attributes.isBlank() || !value.isBlank()) {
                result.append(path);
                if (!attributes.isBlank()) result.append(" [").append(attributes).append(']');
                if (!value.isBlank()) result.append(": ").append(value);
                result.append('\n');
                lines[0]++;
            }
        }
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element nested)
                append(nested, path + '/' + nested.getNodeName(), result, lines, depth + 1);
        }
    }

    private static String attributes(Element element) {
        StringBuilder result = new StringBuilder();
        NamedNodeMap values = element.getAttributes();
        for (int index = 0; index < values.getLength(); index++) {
            Node attribute = values.item(index);
            String name = attribute.getNodeName();
            if (name.startsWith("xmlns") || name.equals("xsi:schemaLocation")) continue;
            if (!result.isEmpty()) result.append(", ");
            String value = attribute.getNodeValue();
            if (value.length() > MAX_VALUE_LENGTH)
                value = value.substring(0, MAX_VALUE_LENGTH) + "…";
            result.append(name).append('=').append(value);
        }
        return result.toString();
    }

    private static Element directChild(Element parent, String localName) {
        for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element && localName.equals(element.getLocalName()))
                return element;
        }
        return null;
    }
}
