/**
 * JAXB namespace prefixes used in the standard EPP/contact/domain wire model. The KazNIC registry
 * dispatches by prefix: an automatic {@code ns2} gets a silent 2400, so every object namespace is
 * pinned.
 */
@jakarta.xml.bind.annotation.XmlSchema(
        xmlns = {
            @jakarta.xml.bind.annotation.XmlNs(prefix = "", namespaceURI = EppWire.EPP),
            @jakarta.xml.bind.annotation.XmlNs(
                    prefix = "contact",
                    namespaceURI = ContactWire.CONTACT),
            @jakarta.xml.bind.annotation.XmlNs(prefix = "domain", namespaceURI = DomainWire.DOMAIN),
            @jakarta.xml.bind.annotation.XmlNs(prefix = "host", namespaceURI = HostWire.HOST),
            @jakarta.xml.bind.annotation.XmlNs(
                    prefix = "secDNS",
                    namespaceURI = SecDnsWire.NAMESPACE),
            @jakarta.xml.bind.annotation.XmlNs(prefix = "rgp", namespaceURI = RgpWire.NAMESPACE)
        })
package kz.newt.eppclient.xml;
