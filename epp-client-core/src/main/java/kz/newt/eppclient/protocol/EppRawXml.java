package kz.newt.eppclient.protocol;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.EppExtendedError;
import kz.newt.eppclient.EppXml;
import kz.newt.eppclient.response.EppResponses;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Ветки, где ответ отдаётся оператору как есть: экспертный режим {@code RawEppCommand} и
 * неизвестные события очереди.
 *
 * <p>Слой JAXB читает документ через фильтр, который приводит алиасы пространств имён к
 * каноническому виду. Для этих двух случаев подмена недопустима — человек должен видеть ровно то,
 * что прислал сервер, — поэтому исходная строка разбирается заново обычным DOM.
 */
public final class EppRawXml {
    private EppRawXml() {}

    public static EppResponses.RawResponse rawResponse(String xml) {
        Document document = EppDomSupport.parse(xml);
        Element responseData = EppDomSupport.first(document, "resData");
        Element extension = EppDomSupport.first(document, "extension");
        return new EppResponses.RawResponse(
                responseData == null ? "" : EppDomSupport.innerXml(responseData),
                extension == null ? "" : EppDomSupport.innerXml(extension));
    }

    /**
     * Разбирает {@code extValue} по DOM — по одному списку на каждый {@code result} в порядке
     * документа.
     *
     * <p>RFC 5730 требует класть объясняющий элемент в обёртку {@code <value>}, а текст — в {@code
     * <reason>}. KazNIC кладёт элемент прямо в {@code extValue} и часто оставляет {@code reason}
     * пустым, поэтому JAXB такой элемент отбрасывает как неожиданный. Здесь берутся обе формы:
     * иначе теряется самое конкретное, что реестр сообщает об отказе.
     */
    public static List<List<EppExtendedError>> extendedErrors(String xml) {
        Document document = EppDomSupport.parse(xml);
        List<List<EppExtendedError>> perResult = new ArrayList<>();
        NodeList results = document.getElementsByTagNameNS(EppXml.EPP_URI, "result");
        for (int index = 0; index < results.getLength(); index++) {
            List<EppExtendedError> errors = new ArrayList<>();
            for (Node node = results.item(index).getFirstChild();
                    node != null;
                    node = node.getNextSibling()) {
                if (node instanceof Element child && "extValue".equals(child.getLocalName())) {
                    errors.add(extendedError(child));
                }
            }
            perResult.add(List.copyOf(errors));
        }
        return List.copyOf(perResult);
    }

    private static EppExtendedError extendedError(Element extValue) {
        Element reason = EppDomSupport.child(extValue, "reason");
        String text = reason == null ? "" : reason.getTextContent().trim();

        Element value = EppDomSupport.child(extValue, "value");
        if (value != null) return new EppExtendedError(EppDomSupport.innerXml(value), text);

        StringBuilder unwrapped = new StringBuilder();
        for (Node node = extValue.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element child && !"reason".equals(child.getLocalName())) {
                unwrapped.append(EppDomSupport.outerXml(child));
            }
        }
        return new EppExtendedError(unwrapped.toString(), text);
    }

    public static EppResponses.UnknownPollEvent unknownPollEvent(String xml) {
        Document document = EppDomSupport.parse(xml);
        Element responseData = EppDomSupport.first(document, "resData");
        Element unknown =
                responseData == null ? null : EppDomSupport.firstElementChild(responseData);
        return unknown == null
                ? null
                : new EppResponses.UnknownPollEvent(
                        unknown.getNamespaceURI(),
                        unknown.getLocalName(),
                        EppDomSupport.outerXml(unknown));
    }
}
