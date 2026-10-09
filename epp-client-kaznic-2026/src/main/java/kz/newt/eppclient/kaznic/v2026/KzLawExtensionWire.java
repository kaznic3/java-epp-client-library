package kz.newt.eppclient.kaznic.v2026;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import jakarta.xml.bind.annotation.XmlValue;
import java.util.ArrayList;
import java.util.List;

/**
 * JAXB model of kz-law-ext 2.0.1. The 1.0 extension (registration-purpose only) has the same
 * create/update/infData shape without signatures, so the codec maps its namespace onto this model.
 *
 * <p>Deviations of the published 2.0.1 document handled here: the info prose mentions a {@code
 * kz-law-ext:info} request element that the schema does not define, so domain:info is sent without
 * it; {@code infDataType} omits registration-purpose although the example returns it, so it is
 * read; {@code updateType} makes digitalSignatures mandatory while the prose and the registry flow
 * allow a purpose-only update, so the list is sent only when signatures are present.
 */
public final class KzLawExtensionWire {
    public static final String NAMESPACE = "urn:kaznic:params:xml:ns:kz-law-ext-2.0";

    private KzLawExtensionWire() {}

    @XmlRootElement(name = "create", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "kzLawCreate", namespace = NAMESPACE)
    public static final class Create {
        @XmlElement(name = "registration-purpose", namespace = NAMESPACE)
        public String registrationPurpose;
    }

    @XmlRootElement(name = "update", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "kzLawUpdate",
            namespace = NAMESPACE,
            propOrder = {"registrationPurpose", "digitalSignatures"})
    public static final class Update {
        @XmlElement(name = "registration-purpose", namespace = NAMESPACE)
        public String registrationPurpose;

        @XmlElement(namespace = NAMESPACE)
        public DigitalSignatures digitalSignatures;
    }

    @XmlRootElement(name = "infData", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "kzLawInfoData",
            namespace = NAMESPACE,
            propOrder = {"registrationPurpose", "digitalSignatures"})
    public static final class InfoData {
        @XmlElement(name = "registration-purpose", namespace = NAMESPACE)
        public String registrationPurpose;

        @XmlElement(namespace = NAMESPACE)
        public DigitalSignatures digitalSignatures;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "kzLawDigitalSignatures", namespace = NAMESPACE)
    public static final class DigitalSignatures {
        @XmlElement(name = "digitalSignature", namespace = NAMESPACE)
        public List<DigitalSignature> values = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "kzLawDigitalSignature",
            namespace = NAMESPACE,
            propOrder = {"signatureValue", "signatureHash"})
    public static final class DigitalSignature {
        @XmlAttribute public String actionType;

        @XmlElement(namespace = NAMESPACE)
        public SignatureValue signatureValue;

        @XmlElement(namespace = NAMESPACE)
        public SignatureHash signatureHash;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "kzLawSignatureValue", namespace = NAMESPACE)
    public static final class SignatureValue {
        @XmlAttribute public String docSpecAlg;

        @XmlAttribute public String signerRole;

        @XmlValue public String value;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "kzLawSignatureHash", namespace = NAMESPACE)
    public static final class SignatureHash {
        @XmlAttribute public String docSpecAlg;

        @XmlAttribute public String signerRole;

        @XmlValue public String value;
    }
}
