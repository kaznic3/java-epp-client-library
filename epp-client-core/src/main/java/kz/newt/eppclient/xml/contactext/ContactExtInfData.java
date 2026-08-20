package kz.newt.eppclient.xml.contactext;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

/** {@code contact-ext:infData}. */
@XmlRootElement(name = "infData")
@XmlAccessorType(XmlAccessType.FIELD)
public class ContactExtInfData {
    @XmlElement(name = "residenceDetails", required = true)
    public ResidenceDetails residenceDetails;
}
