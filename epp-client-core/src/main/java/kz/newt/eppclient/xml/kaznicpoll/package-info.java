/**
 * Элементы очереди сообщений KazNIC, которых нет в RFC 5731: {@code domain:chgData} и {@code
 * domain:delData}. Реестр присылает их в стандартном пространстве {@code domain-1.0}, поэтому пакет
 * объявляет то же пространство имён, что и сгенерированный из RFC пакет {@code
 * kz.newt.eppclient.xml.domain} — так схемы RFC остаются точной копией текста RFC, а отклонение
 * реестра описано отдельно.
 */
@jakarta.xml.bind.annotation.XmlSchema(
        namespace = kz.newt.eppclient.EppXml.DOMAIN_URI,
        elementFormDefault = jakarta.xml.bind.annotation.XmlNsForm.QUALIFIED)
package kz.newt.eppclient.xml.kaznicpoll;
