/**
 * XML encoding and decoding of EPP documents: the JAXB wire models, the {@link
 * kz.kaznic.eppclient.xml.EppCodec} strategy with its base {@link
 * kz.kaznic.eppclient.xml.AbstractEppCodec}, hardened parsing and redaction of secrets in
 * diagnostic XML.
 *
 * <p>The wire model declares explicit namespace prefixes for compatibility with the .KZ registry
 * XML dispatcher. An automatically assigned prefix such as {@code ns2} can cause result code 2400
 * without a detailed error description.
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
package kz.kaznic.eppclient.xml;
