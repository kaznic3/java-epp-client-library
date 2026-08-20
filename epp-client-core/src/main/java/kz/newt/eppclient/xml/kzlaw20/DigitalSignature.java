package kz.newt.eppclient.xml.kzlaw20;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;

/**
 * Одна подпись: в запросе передаётся {@code signatureValue} с телом CMS, в ответе сервер возвращает
 * только {@code signatureHash}.
 */
@XmlAccessorType(XmlAccessType.FIELD)
public class DigitalSignature {
    @XmlAttribute(name = "actionType")
    public String actionType;

    @XmlElement(name = "signatureValue")
    public SignatureData signatureValue;

    @XmlElement(name = "signatureHash")
    public SignatureData signatureHash;

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class SignatureData {
        @XmlAttribute(name = "docSpecAlg")
        public String documentSpecification;

        @XmlAttribute(name = "signerRole")
        public String signerRole;

        @jakarta.xml.bind.annotation.XmlValue public String value;

        public static SignatureData of(String documentSpecification, String role, String value) {
            SignatureData result = new SignatureData();
            result.documentSpecification = documentSpecification;
            result.signerRole = role;
            result.value = value;
            return result;
        }

        /** Тело подписи не должно попадать в журналы. */
        @Override
        public String toString() {
            return "SignatureData[docSpecAlg="
                    + documentSpecification
                    + ", signerRole="
                    + signerRole
                    + ", value=***]";
        }
    }
}
