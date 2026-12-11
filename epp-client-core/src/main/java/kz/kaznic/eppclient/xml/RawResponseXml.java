package kz.kaznic.eppclient.xml;

import java.util.ArrayList;
import java.util.List;
import kz.kaznic.eppclient.EppMessageQueue;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Best-effort reading of a response that the typed codec rejected. It never throws: it only helps
 * to decide whether the session survived and which poll message can still be acknowledged.
 */
public final class RawResponseXml {
    private RawResponseXml() {}

    /**
     * Result codes of an EPP response in wire order.
     *
     * @param xml response XML as received
     * @return codes that could be read; empty when the XML is not a parseable EPP response
     */
    public static List<Integer> resultCodes(String xml) {
        Element response = response(xml);
        if (response == null) return List.of();
        List<Integer> codes = new ArrayList<>();
        for (Element result : children(response, "result")) {
            try {
                codes.add(Integer.parseInt(result.getAttribute("code").trim()));
            } catch (NumberFormatException ignored) {
                // A garbled code says nothing about the session; skip it.
            }
        }
        return List.copyOf(codes);
    }

    /**
     * Message queue state of an EPP response, read without the strict checks of the poll decoder,
     * so that a message whose payload cannot be decoded can still be acknowledged by its ID.
     *
     * @param xml response XML as received
     * @return queue state, or null when the response has no readable {@code <msgQ>}
     */
    public static EppMessageQueue messageQueue(String xml) {
        Element response = response(xml);
        if (response == null) return null;
        List<Element> queues = children(response, "msgQ");
        if (queues.isEmpty()) return null;
        Element queue = queues.getFirst();
        int count;
        try {
            count = Integer.parseInt(queue.getAttribute("count").trim());
        } catch (NumberFormatException missing) {
            count = 0;
        }
        return new EppMessageQueue(
                count,
                queue.getAttribute("id"),
                EppResponseValues.lenientInstant(childText(queue, "qDate")),
                childText(queue, "msg"));
    }

    private static Element response(String xml) {
        if (xml == null || xml.isBlank()) return null;
        try {
            Element root = SecureXml.parse(xml).getDocumentElement();
            if (!EppWire.EPP.equals(root.getNamespaceURI())) return null;
            List<Element> responses = children(root, "response");
            return responses.isEmpty() ? null : responses.getFirst();
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    private static List<Element> children(Element parent, String eppName) {
        List<Element> result = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element
                    && EppWire.EPP.equals(element.getNamespaceURI())
                    && eppName.equals(element.getLocalName())) result.add(element);
        }
        return result;
    }

    private static String childText(Element parent, String eppName) {
        List<Element> values = children(parent, eppName);
        return values.isEmpty() ? null : values.getFirst().getTextContent();
    }
}
