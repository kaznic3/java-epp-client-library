package kz.kaznic.eppclient.web.session;

import kz.kaznic.eppclient.EppClient;
import kz.kaznic.eppclient.xml.ContactWire;
import kz.kaznic.eppclient.xml.DomainWire;
import kz.kaznic.eppclient.xml.EppWire;
import kz.kaznic.eppclient.xml.HostWire;
import kz.kaznic.eppclient.xml.SecureXml;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Classifies an XML draft before the UI asks for confirmation. */
public final class ManualXmlInspector {
    public record Inspection(String action, boolean readOnlyObject) {}

    private ManualXmlInspector() {}

    public static Inspection inspect(String xml) {
        if (xml == null || xml.isBlank())
            throw new IllegalArgumentException("Требуется XML-запрос");
        // Coarse pre-parse guard: a UTF-8 request is never shorter in bytes than in chars.
        if (xml.length() > EppClient.MAX_REQUEST_XML_BYTES)
            throw new IllegalArgumentException("Размер XML-запроса превышает допустимый предел");
        Element root;
        try {
            root = SecureXml.parse(xml).getDocumentElement();
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException(
                    "XML отклонён до отправки: некорректный документ, DOCTYPE или внешние сущности",
                    exception);
        }
        if (!is(root, EppWire.EPP, "epp")) throw invalid();
        Element command = null;
        for (Node node = root.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element) {
                if (command != null || !is(element, EppWire.EPP, "command")) throw invalid();
                command = element;
            }
        }
        if (command == null) throw invalid();
        Element operation = null;
        boolean extension = false;
        for (Node node = command.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (!(node instanceof Element element)) continue;
            if (is(element, EppWire.EPP, "clTRID")) continue;
            if (is(element, EppWire.EPP, "extension")) {
                extension = true;
                continue;
            }
            if (operation != null) throw invalid();
            operation = element;
        }
        if (operation == null || !EppWire.EPP.equals(operation.getNamespaceURI())) throw invalid();
        if ("login".equals(operation.getLocalName()))
            throw new IllegalArgumentException(
                    "Команда login выполняется при подключении; смена пароля доступна в разделе «Сеанс»");
        Element object = null;
        for (Node node = operation.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element) {
                object = element;
                break;
            }
        }
        String group =
                object == null
                        ? "epp"
                        : switch (object.getNamespaceURI() == null
                                ? ""
                                : object.getNamespaceURI()) {
                            case EppWire.EPP -> "epp";
                            case DomainWire.DOMAIN -> "domain";
                            case ContactWire.CONTACT -> "contact";
                            case HostWire.HOST -> "host";
                            default ->
                                    object.getPrefix() == null ? "extension" : object.getPrefix();
                        };
        String action = group + ':' + operation.getLocalName();
        boolean readOnlyObject =
                !extension
                        && EppWire.EPP.equals(operation.getNamespaceURI())
                        && ("check".equals(operation.getLocalName())
                                || "info".equals(operation.getLocalName()))
                        && object != null
                        && operation.getLocalName().equals(object.getLocalName())
                        && (DomainWire.DOMAIN.equals(object.getNamespaceURI())
                                || ContactWire.CONTACT.equals(object.getNamespaceURI())
                                || HostWire.HOST.equals(object.getNamespaceURI()));
        return new Inspection(action, readOnlyObject);
    }

    private static boolean is(Element value, String namespace, String localName) {
        return namespace.equals(value.getNamespaceURI()) && localName.equals(value.getLocalName());
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException(
                "Ожидается один XML-элемент epp/command с одной операцией");
    }
}
