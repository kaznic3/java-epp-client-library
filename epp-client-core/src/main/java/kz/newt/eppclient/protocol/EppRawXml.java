package kz.newt.eppclient.protocol;

import kz.newt.eppclient.response.EppResponses;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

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
