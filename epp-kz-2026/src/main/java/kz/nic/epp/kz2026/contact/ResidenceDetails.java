package kz.nic.epp.kz2026.contact;

import kz.nic.epp.kz2026.Kz2026Spec;
import kz.nic.epp.kz2026.XmlSupport;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.util.Objects;

public record ResidenceDetails(String country, String externalIdType, String externalIdValue) {
    public ResidenceDetails {
        country = require(country, "country");
        externalIdType = require(externalIdType, "externalIdType");
        externalIdValue = require(externalIdValue, "externalIdValue");
    }

    public String toXml() {
        Document document = XmlSupport.document();
        Element root = XmlSupport.element(document, Kz2026Spec.CONTACT_EXTENSION_NAMESPACE,
                "contact-ext:residenceDetails");
        root.setAttributeNS(Kz2026Spec.XMLNS_NAMESPACE, "xmlns:contact-ext",
                Kz2026Spec.CONTACT_EXTENSION_NAMESPACE);
        root.setAttribute("country", country);
        append(document, root, "contact-ext:externalIdType", externalIdType);
        append(document, root, "contact-ext:externalIdValue", externalIdValue);
        document.appendChild(root);
        return XmlSupport.serialize(root);
    }

    public static ResidenceDetails fromXml(Element element) {
        Objects.requireNonNull(element, "element");
        if (!Kz2026Spec.CONTACT_EXTENSION_NAMESPACE.equals(element.getNamespaceURI())
                || !"residenceDetails".equals(element.getLocalName())) {
            throw new IllegalArgumentException("Expected contact-ext:residenceDetails element");
        }
        return new ResidenceDetails(element.getAttribute("country"),
                XmlSupport.text(element, Kz2026Spec.CONTACT_EXTENSION_NAMESPACE, "externalIdType"),
                XmlSupport.text(element, Kz2026Spec.CONTACT_EXTENSION_NAMESPACE, "externalIdValue"));
    }

    private static void append(Document document, Element parent, String name, String value) {
        Element child = document.createElementNS(Kz2026Spec.CONTACT_EXTENSION_NAMESPACE, name);
        child.setTextContent(value);
        parent.appendChild(child);
    }

    private static String require(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
