/**
 * Классы привязки расширения KazNIC Contact Extension 1.0. Написаны руками: XSD из {@code
 * docs/references/kaznic/contact-ext-1.0.txt} невалидна ({@code <attribute>} внутри {@code
 * <sequence>}), поэтому xjc её не принимает.
 */
@jakarta.xml.bind.annotation.XmlSchema(
        namespace = kz.newt.eppclient.EppXml.CONTACT_EXTENSION_URI,
        elementFormDefault = jakarta.xml.bind.annotation.XmlNsForm.QUALIFIED)
package kz.newt.eppclient.xml.contactext;
