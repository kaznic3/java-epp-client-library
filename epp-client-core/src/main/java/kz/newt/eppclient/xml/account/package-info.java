/**
 * Классы привязки расширения KazNIC Account 1.0: баланс регистратора, кредитный лимит и список
 * доменов, под которые зарезервированы средства. Схемы у расширения нет — только примеры в {@code
 * docs/references/kaznic/account_info.txt}.
 */
@jakarta.xml.bind.annotation.XmlSchema(
        namespace = kz.newt.eppclient.EppXml.ACCOUNT_EXTENSION_URI,
        elementFormDefault = jakarta.xml.bind.annotation.XmlNsForm.QUALIFIED)
package kz.newt.eppclient.xml.account;
