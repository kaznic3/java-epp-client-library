package kz.kaznic.eppclient.xml;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import kz.kaznic.eppclient.EppClientException;
import kz.kaznic.eppclient.EppExtendedError;
import kz.kaznic.eppclient.EppMessageQueue;
import kz.kaznic.eppclient.EppResult;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Shared response fields, timestamps, identifiers and redacted result diagnostics. */
final class EppResponseValues {
    private EppResponseValues() {}

    static List<EppResult> results(EppWire.Response response) throws EppClientException {
        if (response.result == null || response.result.isEmpty()) {
            throw new EppClientException("EPP response has no result code");
        }
        List<EppResult> results = new ArrayList<>();
        for (EppWire.Result value : response.result) {
            if (value.code < 1000 || value.code >= 3000)
                throw new EppClientException("Invalid EPP result code");
            results.add(new EppResult(value.code, value.msg, extendedErrors(value.unknown)));
        }
        if (results.size() > 1 && results.stream().anyMatch(EppResult::success))
            throw new EppClientException("A successful EPP response must have one result");
        return List.copyOf(results);
    }

    /**
     * Reads RFC 5730 {@code <value>} and {@code <extValue>} elements of one result. Both the
     * standard wrapper and the .KZ registry form with an element directly inside {@code extValue}
     * are supported. Sensitive values are redacted before the codec returns diagnostic text.
     */
    private static List<EppExtendedError> extendedErrors(List<Object> resultChildren) {
        List<EppExtendedError> errors = new ArrayList<>();
        for (Object child : resultChildren) {
            if (!(child instanceof Element element)
                    || !EppWire.EPP.equals(element.getNamespaceURI())) continue;
            if ("value".equals(element.getLocalName())) {
                errors.add(extendedError(firstElement(element, null), ""));
            } else if ("extValue".equals(element.getLocalName())) {
                Element wrapper = firstElement(element, "value");
                Element reason = firstElement(element, "reason");
                Element offending =
                        wrapper != null
                                ? firstElement(wrapper, null)
                                : firstElement(element, null, "reason");
                errors.add(extendedError(offending, reason == null ? "" : normalized(reason)));
            }
        }
        return errors;
    }

    private static EppExtendedError extendedError(Element offending, String reason) {
        if (offending == null) return new EppExtendedError("", "", reason);
        Element copy = (Element) offending.cloneNode(true);
        XmlRedactor.redactNode(copy);
        return new EppExtendedError(copy.getNodeName(), normalized(copy), reason);
    }

    /**
     * First child element; a non-null EPP local name selects it, excluded EPP names are skipped.
     */
    private static Element firstElement(
            Element parent, String eppName, String... excludedEppNames) {
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (!(node instanceof Element element)) continue;
            boolean epp = EppWire.EPP.equals(element.getNamespaceURI());
            if (eppName != null) {
                if (epp && eppName.equals(element.getLocalName())) return element;
            } else if (!epp || !List.of(excludedEppNames).contains(element.getLocalName())) {
                return element;
            }
        }
        return null;
    }

    private static String normalized(Node node) {
        return node.getTextContent().replaceAll("\\s+", " ").trim();
    }

    static <T> T value(EppWire.Extension container, Class<T> type) {
        return container == null
                ? null
                : container.values.stream()
                        .filter(type::isInstance)
                        .map(type::cast)
                        .findFirst()
                        .orElse(null);
    }

    static Instant instant(String value) throws EppClientException {
        if (value == null || value.isBlank()) return null;
        try {
            return Instant.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw new EppClientException("Invalid EPP timestamp " + value, exception);
        }
    }

    /** Timestamp that is informative only: a malformed value yields null instead of failing. */
    static Instant lenientInstant(String value) {
        try {
            return instant(value);
        } catch (EppClientException malformed) {
            return null;
        }
    }

    /** Queue state of any response; tolerant, since it must never make a reply undecodable. */
    static EppMessageQueue messageQueue(EppWire.Response response) {
        var queue = response.msgQ;
        if (queue == null) return null;
        return new EppMessageQueue(
                queue.count == null ? 0 : queue.count,
                queue.id,
                lenientInstant(queue.qDate),
                queue.msg);
    }

    static String text(String value) {
        return value == null ? "" : value;
    }

    static <T> T requiredData(EppWire.Response response, Class<T> type) throws EppClientException {
        T data = value(response.resData, type);
        if (data == null)
            throw new EppClientException("Successful response has no " + type.getSimpleName());
        return data;
    }

    static void verifyIdentifier(String expected, String actual, boolean ignoreCase)
            throws EppClientException {
        String value = requiredText(actual, "object identifier");
        if (!(ignoreCase ? expected.equalsIgnoreCase(value) : expected.equals(value)))
            throw new EppClientException(
                    "Response identifier " + value + " does not match request " + expected);
    }

    static String requiredText(String value, String name) throws EppClientException {
        if (value == null || value.isBlank())
            throw new EppClientException("Response missing " + name);
        return value.trim();
    }

    static Instant requiredInstant(String value, String name) throws EppClientException {
        return instant(requiredText(value, name));
    }

    static String pollObjectXml(String xml) {
        var document = SecureXml.parse(xml);
        var containers = document.getElementsByTagNameNS(EppWire.EPP, "resData");
        if (containers.getLength() == 0) return "";
        Element object = firstElement((Element) containers.item(0), null);
        if (object == null) return "";
        var copy = SecureXml.newDocument();
        copy.appendChild(copy.importNode(object, true));
        return XmlRedactor.redact(SecureXml.serializeCompact(copy));
    }
}
