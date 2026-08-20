package kz.newt.eppclient.protocol;

import java.io.StringReader;
import java.io.StringWriter;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Работа с XML через DOM — то немногое, что осталось за пределами JAXB.
 *
 * <p>Используется там, где документ нужен «как пришёл»: скрытие секретов в журнале, проверка кадра
 * экспертного режима, сырые и неизвестные ответы. Настройки безопасности берутся из {@link
 * EppSecureXml}, чтобы место их аудита было одно.
 */
public final class EppDomSupport {
    private EppDomSupport() {}

    public static Document parse(String xml) {
        try {
            var builder = EppSecureXml.newDocumentBuilder();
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

    public static Element first(Document document, String localName) {
        NodeList nodes = document.getElementsByTagNameNS("*", localName);
        return nodes.getLength() == 0 ? null : (Element) nodes.item(0);
    }

    public static Element child(Element parent, String localName) {
        if (parent == null) return null;
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && localName.equals(element.getLocalName())) {
                return element;
            }
        }
        return null;
    }

    public static Element firstElementChild(Element parent) {
        if (parent == null) return null;
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element) return element;
        }
        return null;
    }

    public static String innerXml(Element element) {
        StringBuilder result = new StringBuilder();
        try {
            // Один трансформер на все узлы: его создание дороже самой сериализации.
            Transformer transformer = serializer();
            for (Node node = element.getFirstChild(); node != null; node = node.getNextSibling()) {
                result.append(write(transformer, node));
            }
        } catch (Exception exception) {
            throw new IllegalArgumentException("Cannot serialize EPP XML", exception);
        }
        return result.toString();
    }

    public static String outerXml(Node node) {
        try {
            return write(serializer(), node);
        } catch (Exception exception) {
            throw new IllegalArgumentException("Cannot serialize EPP XML", exception);
        }
    }

    private static Transformer serializer() throws TransformerConfigurationException {
        Transformer transformer = EppSecureXml.newTransformer();
        transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
        return transformer;
    }

    private static String write(Transformer transformer, Node node) throws TransformerException {
        StringWriter writer = new StringWriter();
        transformer.transform(new DOMSource(node), new StreamResult(writer));
        return writer.toString();
    }
}
