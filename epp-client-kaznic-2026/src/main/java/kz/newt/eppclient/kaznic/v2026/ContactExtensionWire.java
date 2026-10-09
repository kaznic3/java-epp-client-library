package kz.newt.eppclient.kaznic.v2026;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;

/** Handwritten JAXB model for the KazNIC contact-ext-1.0 residence details. */
public final class ContactExtensionWire {
    public static final String NAMESPACE = "urn:kaznic:params:xml:ns:contact-ext-1.0";

    private ContactExtensionWire() {}

    @XmlRootElement(name = "create", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactExtCreate", namespace = NAMESPACE)
    public static final class Create {
        @XmlElement(namespace = NAMESPACE)
        public Residence residenceDetails;
    }

    @XmlRootElement(name = "update", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactExtUpdate", namespace = NAMESPACE)
    public static final class Update {
        @XmlElement(namespace = NAMESPACE)
        public Residence residenceDetails;
    }

    @XmlRootElement(name = "infData", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactExtInfoData", namespace = NAMESPACE)
    public static final class InfoData {
        @XmlElement(namespace = NAMESPACE)
        public Residence residenceDetails;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "contactExtResidence",
            namespace = NAMESPACE,
            propOrder = {"externalIdType", "externalIdValue"})
    public static final class Residence {
        @XmlAttribute public String country;

        @XmlElement(namespace = NAMESPACE)
        public String externalIdType;

        @XmlElement(namespace = NAMESPACE)
        public String externalIdValue;
    }
}
