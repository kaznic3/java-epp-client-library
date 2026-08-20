package kz.newt.eppclient.protocol;

import java.io.StringReader;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.sax.SAXTransformerFactory;
import javax.xml.transform.sax.TransformerHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.XMLReader;

/**
 * Единственное место, где настраиваются фабрики XML. Библиотека разбирает данные, пришедшие из
 * сети, поэтому DOCTYPE и внешние сущности отключены везде, а не только в DOM-ветке.
 *
 * <p>Важное правило для слоя JAXB: {@code Unmarshaller.unmarshal(String|InputStream)} создаёт
 * собственный парсер с включённым DOCTYPE, поэтому читать разрешено только через {@code SAXSource}
 * поверх {@link #newXmlReader()}.
 *
 * <p>Фабрики создаются один раз: {@code newInstance()} — это поиск реализации через JAXP и стоит
 * десятки микросекунд, то есть больше самого разбора короткого кадра EPP. Настройки задаются в
 * статическом блоке и дальше не меняются, поэтому общий экземпляр безопасен; сами парсеры и
 * трансформеры состояние хранят, поэтому создаются на каждый вызов под {@code synchronized}.
 */
public final class EppSecureXml {
    private static final SAXParserFactory SAX_PARSERS = saxParserFactory();
    private static final DocumentBuilderFactory DOCUMENT_BUILDERS = documentBuilderFactory();
    private static final SAXTransformerFactory TRANSFORMERS = transformerFactory();

    private EppSecureXml() {}

    public static synchronized XMLReader newXmlReader()
            throws ParserConfigurationException, SAXException {
        SAXParser parser = SAX_PARSERS.newSAXParser();
        parser.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        parser.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        XMLReader reader = parser.getXMLReader();
        reader.setEntityResolver((publicId, systemId) -> new InputSource(new StringReader("")));
        return reader;
    }

    public static synchronized DocumentBuilder newDocumentBuilder()
            throws ParserConfigurationException {
        return DOCUMENT_BUILDERS.newDocumentBuilder();
    }

    public static synchronized Transformer newTransformer()
            throws TransformerConfigurationException {
        return TRANSFORMERS.newTransformer();
    }

    /** Приёмник SAX-событий, который пишет XML в поток: вывод JAXB проходит через него. */
    public static synchronized TransformerHandler newTransformerHandler()
            throws TransformerConfigurationException {
        return TRANSFORMERS.newTransformerHandler();
    }

    private static SAXParserFactory saxParserFactory() {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            return factory;
        } catch (ParserConfigurationException | SAXException exception) {
            throw new IllegalStateException("Cannot configure a secure SAX parser", exception);
        }
    }

    private static DocumentBuilderFactory documentBuilderFactory() {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            return factory;
        } catch (ParserConfigurationException exception) {
            throw new IllegalStateException("Cannot configure a secure DOM parser", exception);
        }
    }

    private static SAXTransformerFactory transformerFactory() {
        TransformerFactory factory = TransformerFactory.newInstance();
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
        if (!(factory instanceof SAXTransformerFactory saxFactory)) {
            throw new IllegalStateException(
                    "The XML transformer factory does not support SAX output");
        }
        return saxFactory;
    }
}
