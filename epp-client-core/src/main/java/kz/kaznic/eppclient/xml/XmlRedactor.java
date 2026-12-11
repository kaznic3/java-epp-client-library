package kz.kaznic.eppclient.xml;

import java.util.Set;
import org.w3c.dom.Document;
import org.w3c.dom.Node;

/** Removes credentials, identity identifiers and signatures from diagnostic XML. */
public final class XmlRedactor {
    private static final Set<String> SECRET_ELEMENTS =
            Set.of(
                    "clPW",
                    "pw",
                    "newPW",
                    "password",
                    "externalIdValue",
                    "signatureValue",
                    "signatureHash");

    private XmlRedactor() {}

    /**
     * Replaces passwords, identity values and signatures with ***.
     *
     * @param xml document text
     * @return formatted redacted XML, or a placeholder when the input cannot be parsed
     */
    public static String redact(String xml) {
        try {
            Document document = SecureXml.parse(xml);
            redactNode(document.getDocumentElement());
            return SecureXml.serialize(document);
        } catch (RuntimeException exception) {
            return "[XML hidden: redaction failed]";
        }
    }

    /** Masks secrets inside an already parsed subtree, for example a copied extValue element. */
    static void redactNode(Node node) {
        // Text, comment and CDATA nodes have no local name; Set.of rejects null values.
        String localName = node.getLocalName();
        if (localName != null && SECRET_ELEMENTS.contains(localName)) {
            node.setTextContent("***");
            return;
        }
        for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
            redactNode(child);
        }
    }
}
