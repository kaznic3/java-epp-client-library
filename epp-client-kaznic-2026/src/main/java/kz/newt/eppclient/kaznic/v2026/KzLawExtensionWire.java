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
    /** kz-law-ext 2.0 namespace; 1.0 documents are rewritten to it by the codec. */
    public static final String NAMESPACE = "urn:kaznic:params:xml:ns:kz-law-ext-2.0";

    private KzLawExtensionWire() {}

    /** Extension of domain:create carrying the registration purpose. */
    @XmlRootElement(name = "create", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "kzLawCreate", namespace = NAMESPACE)
    public static final class Create {
        /** Creates an empty payload for JAXB field binding. */
        public Create() {}

        /** Registration purpose code. */
        @XmlElement(name = "registration-purpose", namespace = NAMESPACE)
        public String registrationPurpose;
    }

    /** Extension of domain:update with a new purpose and registrant signatures. */
    @XmlRootElement(name = "update", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "kzLawUpdate",
            namespace = NAMESPACE,
            propOrder = {"registrationPurpose", "digitalSignatures"})
    public static final class Update {
        /** Creates an empty payload for JAXB field binding. */
        public Update() {}

        /** Replacement registration purpose; null omits the element. */
        @XmlElement(name = "registration-purpose", namespace = NAMESPACE)
        public String registrationPurpose;

        /** Detached signatures; null omits the element for a purpose-only update. */
        @XmlElement(namespace = NAMESPACE)
        public DigitalSignatures digitalSignatures;
    }

    /** Extension of domain:info responses. */
    @XmlRootElement(name = "infData", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "kzLawInfoData",
            namespace = NAMESPACE,
            propOrder = {"registrationPurpose", "digitalSignatures"})
    public static final class InfoData {
        /** Creates an empty payload for JAXB field binding. */
        public InfoData() {}

        /** Registration purpose recorded for the domain. */
        @XmlElement(name = "registration-purpose", namespace = NAMESPACE)
        public String registrationPurpose;

        /** Signature hashes recorded for the domain. */
        @XmlElement(namespace = NAMESPACE)
        public DigitalSignatures digitalSignatures;
    }

    /** List of digital signature entries. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "kzLawDigitalSignatures", namespace = NAMESPACE)
    public static final class DigitalSignatures {
        /** Creates an empty list for JAXB field binding. */
        public DigitalSignatures() {}

        /** Mutable signature entries in XML order. */
        @XmlElement(name = "digitalSignature", namespace = NAMESPACE)
        public List<DigitalSignature> values = new ArrayList<>();
    }

    /** One signature: the CMS value when sent, or its hash when returned by the registry. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "kzLawDigitalSignature",
            namespace = NAMESPACE,
            propOrder = {"signatureValue", "signatureHash"})
    public static final class DigitalSignature {
        /** Creates an empty entry for JAXB field binding. */
        public DigitalSignature() {}

        /** Signed action type. */
        @XmlAttribute public String actionType;

        /** Base64 CMS signature sent by the client; sensitive data, redacted in diagnostics. */
        @XmlElement(namespace = NAMESPACE)
        public SignatureValue signatureValue;

        /** SHA-256 of the stored signature returned by the registry. */
        @XmlElement(namespace = NAMESPACE)
        public SignatureHash signatureHash;
    }

    /** Detached CMS signature with its document algorithm and signer role. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "kzLawSignatureValue", namespace = NAMESPACE)
    public static final class SignatureValue {
        /** Creates an empty value for JAXB field binding. */
        public SignatureValue() {}

        /** Algorithm used to build the signed document. */
        @XmlAttribute public String docSpecAlg;

        /** Role of the signer, such as the registrant. */
        @XmlAttribute public String signerRole;

        /** Base64-encoded CMS signature. */
        @XmlValue public String value;
    }

    /** Hash of a stored signature with its document algorithm and signer role. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "kzLawSignatureHash", namespace = NAMESPACE)
    public static final class SignatureHash {
        /** Creates an empty value for JAXB field binding. */
        public SignatureHash() {}

        /** Algorithm used to build the signed document. */
        @XmlAttribute public String docSpecAlg;

        /** Role of the signer. */
        @XmlAttribute public String signerRole;

        /** Hexadecimal SHA-256 of the signature. */
        @XmlValue public String value;
    }
}
