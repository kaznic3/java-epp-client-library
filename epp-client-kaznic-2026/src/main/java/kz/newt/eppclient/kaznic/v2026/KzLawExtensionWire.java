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
 * Read-only JAXB model of {@code kz-law-ext:infData} from kz-law-ext 2.0.1. The schema of that
 * document has no {@code info} request element, although its prose mentions one, so the client
 * sends a plain domain:info and only reads what the server returns. {@code registration-purpose} is
 * taken from the response example; the formal {@code infDataType} omits it.
 */
public final class KzLawExtensionWire {
    public static final String NAMESPACE = "urn:kaznic:params:xml:ns:kz-law-ext-2.0";

    private KzLawExtensionWire() {}

    @XmlRootElement(name = "infData", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "kzLawInfoData", namespace = NAMESPACE)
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
    @XmlType(name = "kzLawDigitalSignature", namespace = NAMESPACE)
    public static final class DigitalSignature {
        @XmlAttribute public String actionType;

        @XmlElement(namespace = NAMESPACE)
        public SignatureHash signatureHash;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "kzLawSignatureHash", namespace = NAMESPACE)
    public static final class SignatureHash {
        @XmlAttribute public String docSpecAlg;

        @XmlAttribute public String signerRole;

        @XmlValue public String value;
    }
}
