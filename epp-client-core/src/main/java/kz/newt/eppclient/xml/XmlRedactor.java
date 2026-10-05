package kz.newt.eppclient.xml;

import java.util.Set;
import org.w3c.dom.Document;
import org.w3c.dom.Node;

/** Removes credentials and object authInfo from diagnostic XML. */
public final class XmlRedactor {
    private static final Set<String> SECRET_ELEMENTS = Set.of("clPW", "pw", "password");

    private XmlRedactor() {}

    public static String redact(String xml) {
        try {
            Document document = SecureXml.parse(xml);
            redactNode(document.getDocumentElement());
            return SecureXml.serialize(document);
        } catch (RuntimeException exception) {
            return "[XML hidden: redaction failed]";
        }
    }

    private static void redactNode(Node node) {
        if (SECRET_ELEMENTS.contains(node.getLocalName())) node.setTextContent("***");
        for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
            redactNode(child);
        }
    }
}
