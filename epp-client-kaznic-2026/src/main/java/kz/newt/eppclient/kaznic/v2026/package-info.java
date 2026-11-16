/**
 * KazNIC profile for the registry documentation release of 01.06.2026 (label {@code v1}, exact ID
 * {@code kaznic:2026}): contact-ext-1.0, kz-law-ext 2.0.1 (with 1.0 fallback), srvloc-1.0,
 * account-1.0 and the registry poll notices, plus the contact rules of appendix 1.
 *
 * <p>Stable extension prefixes keep compatibility with the registry's XML dispatcher.
 */
@jakarta.xml.bind.annotation.XmlSchema(
        xmlns = {
            @jakarta.xml.bind.annotation.XmlNs(
                    prefix = "contact-ext",
                    namespaceURI = ContactExtensionWire.NAMESPACE),
            @jakarta.xml.bind.annotation.XmlNs(
                    prefix = "kz-law-ext",
                    namespaceURI = KzLawExtensionWire.NAMESPACE),
            @jakarta.xml.bind.annotation.XmlNs(
                    prefix = "srvloc",
                    namespaceURI = ServerLocationWire.NAMESPACE),
            @jakarta.xml.bind.annotation.XmlNs(
                    prefix = "account",
                    namespaceURI = AccountWire.REQUEST_NAMESPACE),
            @jakarta.xml.bind.annotation.XmlNs(
                    prefix = "account-data",
                    namespaceURI = AccountWire.NAMESPACE)
        })
package kz.newt.eppclient.kaznic.v2026;
