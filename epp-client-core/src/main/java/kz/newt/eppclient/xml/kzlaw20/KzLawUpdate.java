package kz.newt.eppclient.xml.kzlaw20;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

/** {@code kz-law-ext:update}. */
@XmlRootElement(name = "update")
@XmlAccessorType(XmlAccessType.FIELD)
public class KzLawUpdate {
    @XmlElement(name = "registration-purpose")
    public String registrationPurpose;

    @XmlElement(name = "digitalSignatures")
    public DigitalSignatures digitalSignatures;
}
