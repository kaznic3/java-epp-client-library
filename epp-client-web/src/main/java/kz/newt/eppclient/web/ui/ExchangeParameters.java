package kz.newt.eppclient.web.ui;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import kz.newt.eppclient.xml.SecureXml;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Recognizes reusable parameters in request or response XML: domain and host names, contact
 * identifiers, ROIDs, expiration dates, poll message ID. Secret elements from {@link
 * kz.newt.eppclient.xml.XmlRedactor} are never offered. Labeled blocks such as "domain:info" plus a
 * document are handled per block. Order follows the document, so request and response chips can be
 * compared visually. Non-XML content yields no parameters.
 */
final class ExchangeParameters {
    private static final Set<String> SECRET_ELEMENTS =
            Set.of(
                    "clPW",
                    "pw",
                    "newPW",
                    "password",
                    "externalIdValue",
                    "signatureValue",
                    "signatureHash");

    private ExchangeParameters() {}

    static Map<String, String> from(String xml) {
        Map<String, String> found = new LinkedHashMap<>();
        if (xml == null || xml.isBlank()) return found;
        for (String block : xml.split("\n\n")) {
            int start = block.indexOf('<');
            if (start < 0) continue;
            try {
                collect(SecureXml.parse(block.substring(start)).getDocumentElement(), found);
            } catch (RuntimeException ignored) {
                // Non-XML content, including RDAP JSON and plain text, provides no reusable
                // parameters.
            }
        }
        return found;
    }

    private static void collect(Element element, Map<String, String> found) {
        String local = element.getLocalName();
        if (local != null && !SECRET_ELEMENTS.contains(local) && matches(local)) {
            String text = element.getTextContent().trim();
            if (isSimple(element) && !text.isEmpty())
                found.putIfAbsent(label(local, element), text);
        }
        NamedNodeMap attributes = element.getAttributes();
        for (int index = 0; index < attributes.getLength(); index++) {
            Node attribute = attributes.item(index);
            String attributeName = attribute.getNodeName();
            if (("msgID".equals(attributeName) || "id".equals(attributeName))
                    && !attribute.getNodeValue().isBlank()) {
                found.putIfAbsent(
                        "msgID".equals(attributeName) ? "poll:msgID" : "message id",
                        attribute.getNodeValue());
            }
        }
        NodeList children = element.getChildNodes();
        for (int index = 0; index < children.getLength(); index++) {
            Node child = children.item(index);
            if (child instanceof Element childElement) collect(childElement, found);
        }
    }

    /** Only leaf elements with plain text carry a single reusable value. */
    private static boolean isSimple(Element element) {
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element) return false;
        }
        return true;
    }

    private static boolean matches(String local) {
        return switch (local) {
            case "name", "id", "roid", "exDate" -> true;
            default -> false;
        };
    }

    private static String label(String local, Element element) {
        String prefix = element.getPrefix();
        return prefix == null || prefix.isBlank() ? local : prefix + ":" + local;
    }
}
