package kz.newt.eppclient.protocol;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBElement;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Marshaller;
import jakarta.xml.bind.Unmarshaller;
import java.io.StringReader;
import java.io.StringWriter;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.sax.SAXResult;
import javax.xml.transform.sax.TransformerHandler;
import javax.xml.transform.stream.StreamResult;
import kz.newt.eppclient.EppNamespaces;
import org.xml.sax.InputSource;
import org.xml.sax.XMLReader;

/**
 * Единая точка входа в JAXB: держит {@link JAXBContext} и проводит чтение и запись через {@link
 * EppNamespaceFilter} и защищённый парсер {@link EppSecureXml}.
 *
 * <p>Контекст строится один раз: его создание — самая дорогая операция JAXB.
 */
public final class EppXmlBinding {
    private static final String DECLARATION = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n";

    private static final JAXBContext CONTEXT = context();

    /** Владелец пустых элементов для свойств anyType: документ создаётся один раз. */
    private static final org.w3c.dom.Document EMPTY_ELEMENTS = emptyDocument();

    private EppXmlBinding() {}

    /** Маршаллинг дерева команды с подстановкой согласованных URI расширений. */
    public static String write(Object tree, EppNamespaces namespaces) {
        try {
            StringWriter buffer = new StringWriter();
            TransformerHandler serializer = EppSecureXml.newTransformerHandler();
            serializer.getTransformer().setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            serializer.getTransformer().setOutputProperty(OutputKeys.INDENT, "no");
            serializer.setResult(new StreamResult(buffer));

            EppNamespaceFilter filter = EppNamespaceFilter.forWriting(namespaces);
            filter.setContentHandler(serializer);

            Marshaller marshaller = CONTEXT.createMarshaller();
            marshaller.setProperty(Marshaller.JAXB_FRAGMENT, true);
            marshaller.marshal(tree, new SAXResult(filter));

            return DECLARATION + buffer;
        } catch (Exception exception) {
            throw new IllegalArgumentException("Cannot write EPP XML", exception);
        }
    }

    /**
     * Разбор ответа сервера. Читается только через SAXSource поверх защищённого парсера: обычный
     * {@code unmarshal(String)} поднял бы собственный парсер с включённым DOCTYPE.
     */
    public static <T> T read(String xml, Class<T> type, EppNamespaces namespaces) {
        try {
            EppNamespaceFilter filter = EppNamespaceFilter.forReading(namespaces);
            XMLReader reader = EppSecureXml.newXmlReader();
            filter.setParent(reader);

            Unmarshaller unmarshaller = CONTEXT.createUnmarshaller();
            // Сервер отклоняется от RFC в мелочах: разбор не должен падать на первом же отличии.
            unmarshaller.setEventHandler(event -> true);
            Object result =
                    unmarshaller.unmarshal(
                            new javax.xml.transform.sax.SAXSource(
                                    filter, new InputSource(new StringReader(xml))));
            return type.cast(unwrap(result));
        } catch (Exception exception) {
            throw new IllegalArgumentException("Cannot read EPP XML", exception);
        }
    }

    /**
     * Снимает обёртку {@link JAXBElement}, которую JAXB ставит над элементами без своего класса.
     */
    public static Object unwrap(Object value) {
        return value instanceof JAXBElement<?> element ? element.getValue() : value;
    }

    /**
     * Пустое значение для свойств типа {@code anyType} — {@code <logout/>}, маркеры в {@code
     * contact:disclose}, {@code domain:null}. JAXB сериализует такие свойства как DOM-узел и падает
     * на произвольном Object, поэтому нужен именно пустой элемент.
     */
    public static synchronized org.w3c.dom.Element emptyElement() {
        return EMPTY_ELEMENTS.createElementNS(null, "empty");
    }

    private static org.w3c.dom.Document emptyDocument() {
        try {
            return EppSecureXml.newDocumentBuilder().newDocument();
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot create an XML document", exception);
        }
    }

    private static JAXBContext context() {
        try {
            return JAXBContext.newInstance(
                    kz.newt.eppclient.xml.epp.ObjectFactory.class,
                    kz.newt.eppclient.xml.eppcom.ObjectFactory.class,
                    kz.newt.eppclient.xml.contact.ObjectFactory.class,
                    kz.newt.eppclient.xml.domain.ObjectFactory.class,
                    kz.newt.eppclient.xml.host.ObjectFactory.class,
                    kz.newt.eppclient.xml.secdns.ObjectFactory.class,
                    kz.newt.eppclient.xml.rgp.ObjectFactory.class,
                    kz.newt.eppclient.xml.contactext.ContactExtCreate.class,
                    kz.newt.eppclient.xml.contactext.ContactExtUpdate.class,
                    kz.newt.eppclient.xml.contactext.ContactExtInfData.class,
                    kz.newt.eppclient.xml.kzlaw20.KzLawCreate.class,
                    kz.newt.eppclient.xml.kzlaw20.KzLawUpdate.class,
                    kz.newt.eppclient.xml.kzlaw20.KzLawInfData.class,
                    kz.newt.eppclient.xml.srvloc.SrvLocCreate.class,
                    kz.newt.eppclient.xml.srvloc.SrvLocUpdate.class,
                    kz.newt.eppclient.xml.srvloc.SrvLocInfData.class,
                    kz.newt.eppclient.xml.account.AccountInfo.class,
                    kz.newt.eppclient.xml.account.AccountInfData.class,
                    kz.newt.eppclient.xml.kaznicpoll.DomainChgData.class,
                    kz.newt.eppclient.xml.kaznicpoll.DomainDelData.class);
        } catch (JAXBException exception) {
            throw new IllegalStateException("Cannot build the EPP JAXB context", exception);
        }
    }
}
