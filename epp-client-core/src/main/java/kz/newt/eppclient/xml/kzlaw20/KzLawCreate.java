package kz.newt.eppclient.xml.kzlaw20;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

/** {@code kz-law-ext:create}. */
@XmlRootElement(name = "create")
@XmlAccessorType(XmlAccessType.FIELD)
public class KzLawCreate {
    @XmlElement(name = "registration-purpose")
    public String registrationPurpose;

    @XmlElement(name = "digitalSignatures")
    public DigitalSignatures digitalSignatures;
}
