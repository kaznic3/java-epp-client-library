/** Stable extension prefixes for compatibility with the registry's XML dispatcher. */
@jakarta.xml.bind.annotation.XmlSchema(
        xmlns = {
            @jakarta.xml.bind.annotation.XmlNs(
                    prefix = "contact-ext",
                    namespaceURI = ContactExtensionWire.NAMESPACE),
            @jakarta.xml.bind.annotation.XmlNs(
                    prefix = "kz-law-ext",
                    namespaceURI = KzLawExtensionWire.NAMESPACE)
        })
package kz.newt.eppclient.kaznic.v2026;
