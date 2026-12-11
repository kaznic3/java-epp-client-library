package kz.kaznic.eppclient.profile.v1;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;

/** Handwritten JAXB model for the registry contact-ext-1.0 residence details. */
public final class ContactExtensionWire {
    /** Registry contact-ext-1.0 namespace. */
    public static final String NAMESPACE = "urn:kaznic:params:xml:ns:contact-ext-1.0";

    private ContactExtensionWire() {}

    /** Extension of contact:create. */
    @XmlRootElement(name = "create", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactExtCreate", namespace = NAMESPACE)
    public static final class Create {
        /** Creates an empty payload for JAXB field binding. */
        public Create() {}

        /** Residence details of the new contact. */
        @XmlElement(namespace = NAMESPACE)
        public Residence residenceDetails;
    }

    /** Extension of contact:update. */
    @XmlRootElement(name = "update", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactExtUpdate", namespace = NAMESPACE)
    public static final class Update {
        /** Creates an empty payload for JAXB field binding. */
        public Update() {}

        /** Replacement residence details. */
        @XmlElement(namespace = NAMESPACE)
        public Residence residenceDetails;
    }

    /** Extension of contact:info responses. */
    @XmlRootElement(name = "infData", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactExtInfoData", namespace = NAMESPACE)
    public static final class InfoData {
        /** Creates an empty payload for JAXB field binding. */
        public InfoData() {}

        /** Residence details recorded for the contact. */
        @XmlElement(namespace = NAMESPACE)
        public Residence residenceDetails;
    }

    /** Residence country with the identity document type and value. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "contactExtResidence",
            namespace = NAMESPACE,
            propOrder = {"externalIdType", "externalIdValue"})
    public static final class Residence {
        /** Creates an empty value for JAXB field binding. */
        public Residence() {}

        /** ISO 3166-1 alpha-2 country of residence. */
        @XmlAttribute public String country;

        /** Identity document type: 1..20 Latin capitals, BIN or IIN for Kazakhstan residents. */
        @XmlElement(namespace = NAMESPACE)
        public String externalIdType;

        /** Identity document value; personal data, redacted in diagnostics. */
        @XmlElement(namespace = NAMESPACE)
        public String externalIdValue;
    }
}
